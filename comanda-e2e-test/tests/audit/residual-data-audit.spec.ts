import type { APIRequestContext } from '@playwright/test';
import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { isTestEntity, extractItems, matchesTestPrefix } from '../utils/sweeperHelpers';
import { SWEEP_TARGETS, type SweepTarget } from './sweepTargets';

const audit = createAuditLogger('GlobalCleanupAudit');

// Unpaged collection reads (targets without a `sweep` query) can be large/slow on shared environments,
// so the audit uses its own per-request timeout (default 2 min) instead of the 20s action timeout.
const scanTimeout = Number(process.env.E2E_AUDIT_SCAN_TIMEOUT) || 120_000;
const TEST_TIMEOUT_BUFFER_MS = 60_000;

test.describe('Global Residual Test Data Audit & Sweeper', () => {
    test('Scan all maintenance resources for stranded test records (QA_*, E2E_*, UK_*)', async ({
        adminRequest,
    }) => {
        // Worst case: every endpoint consumes one full scan timeout (a timeout skips the fallback GETs).
        test.setTimeout(SWEEP_TARGETS.length * scanTimeout + TEST_TIMEOUT_BUFFER_MS);

        // Default behavior:
        // - isPurgeEnabled = false (purge only when E2E_PURGE_LEFTOVERS === 'true', e.g. `npm run test:cleanup-purge`)
        // - isStrictAudit = true (opt out with E2E_STRICT_AUDIT=false): fail the test when stranded records remain
        //   or any resource could not be scanned. Strict mode never deletes, so failed runs stay inspectable in DB.
        const isPurgeEnabled = process.env.E2E_PURGE_LEFTOVERS === 'true';
        const isStrictAudit = process.env.E2E_STRICT_AUDIT !== 'false';
        audit.start('Residual Test Data Global Scan', 'COM_ADMIN');

        const strandedRecords: Array<{
            resource: string;
            endpoint: string;
            id: string | number;
            identifier: string;
            purged: boolean;
        }> = [];

        const skippedResources: Array<{ resource: string; endpoint: string; reason: string }> = [];
        const reportOnlySkips: Array<{ resource: string; endpoint: string; count: number }> = [];

        for (const res of SWEEP_TARGETS) {
            try {
                const scan = await fetchSweepCandidates(adminRequest, res);
                if (!scan.ok) {
                    skippedResources.push({ resource: res.name, endpoint: res.endpoint, reason: scan.reason });
                    audit.failure(`Could not scan endpoint ${res.endpoint}: ${scan.reason}`);
                    continue;
                }

                const testItems = scan.items
                    .map((item) => ({ item, match: res.sweep ? matchesTestPrefix(item, res.sweep.matchFields) : undefined }))
                    .filter(({ item, match }) => (res.sweep ? match !== undefined : isTestEntity(item)));

                if (testItems.length === 0) {
                    audit.success(`Resource '${res.name}' is clean (0 stranded test records).`);
                } else {
                    const isReportOnly = res.purge === 'report-only';
                    for (const { item, match } of testItems) {
                        const id = item.id ?? item.codi;
                        const identifier = match ?? (item.codi || item.nom || item.titol || String(id));
                        audit.cleanupLeftover({
                            id,
                            code: identifier,
                            endpoint: res.endpoint,
                        });

                        let purged = false;
                        if (isPurgeEnabled && !isReportOnly) {
                            audit.tentative(
                                `Attempting automated purge of stranded record '${identifier}' (ID: ${id}) via DELETE ${res.endpoint}/${id}`
                            );
                            const delRes = await adminRequest.delete(`${res.endpoint}/${id}`);
                            if (delRes.ok() || delRes.status() === 404) {
                                purged = true;
                                audit.cleanupPurged({
                                    id,
                                    code: identifier,
                                    endpoint: res.endpoint,
                                });
                            } else {
                                audit.cleanupAlert(
                                    `Failed to delete stranded record '${identifier}' at ${res.endpoint}/${id} (HTTP ${delRes.status()}). Manual cleanup or FK order adjustment may be required.`
                                );
                            }
                        }

                        strandedRecords.push({
                            resource: res.name,
                            endpoint: res.endpoint,
                            id,
                            identifier,
                            purged,
                        });
                    }

                    if (isPurgeEnabled && isReportOnly) {
                        reportOnlySkips.push({ resource: res.name, endpoint: res.endpoint, count: testItems.length });
                        audit.cleanupAlert(
                            `Resource '${res.name}' has ${testItems.length} stranded test record(s) but will NOT be swept because it is marked as report-only (this may be due to permission constraints). Manual action is required.`
                        );
                    }
                }
            } catch (err: any) {
                skippedResources.push({
                    resource: res.name,
                    endpoint: res.endpoint,
                    reason: String(err?.message ?? err).split('\n')[0],
                });
                audit.failure(`Scan error on endpoint ${res.endpoint}`, err);
            }
        }

        if (strandedRecords.length > 0) {
            const purgedCount = strandedRecords.filter((r) => r.purged).length;
            const remaining = strandedRecords.filter((r) => !r.purged);
            console.warn(
                `\n[AUDIT:GLOBAL_SCAN:WARNING] Detected ${strandedRecords.length} orphaned test record(s) (${purgedCount} purged, ${remaining.length} left intact in DB):`
            );
            for (const rec of remaining) {
                console.warn(
                    `  - [${rec.resource}] endpoint=${rec.endpoint} id=${rec.id} code=${rec.identifier}`
                );
            }
            if (!isPurgeEnabled) {
                console.warn(
                    '  -> Records were preserved for debugging. Run `npm run test:cleanup-purge` when ready to purge orphaned test data.\n'
                );
            }
        } else if (skippedResources.length === 0) {
            console.log(
                '\n[AUDIT:GLOBAL_SCAN:SUMMARY] ✓ All scanned resources are 100% clean of stranded test data.\n'
            );
        }

        if (reportOnlySkips.length > 0) {
            console.warn(
                `\n[AUDIT:GLOBAL_SCAN:REPORT_ONLY] ${reportOnlySkips.length} resource(s) with stranded test records were NOT swept because they are marked as report-only (this may be due to permission constraints; manual action is required):`
            );
            for (const skip of reportOnlySkips) {
                console.warn(`  - [${skip.resource}] endpoint=${skip.endpoint} stranded=${skip.count}`);
            }
            console.warn('');
        }

        if (skippedResources.length > 0) {
            console.warn(
                `\n[AUDIT:GLOBAL_SCAN:INCOMPLETE] ${skippedResources.length} resource(s) could NOT be scanned (their cleanliness is unknown):`
            );
            for (const skipped of skippedResources) {
                console.warn(`  - [${skipped.resource}] endpoint=${skipped.endpoint} reason=${skipped.reason}`);
            }
            console.warn('');
        }

        if (isStrictAudit) {
            // Soft assertions so both problems are reported in one run (a hard expect would hide the second).
            const unpurged = strandedRecords.filter((r) => !r.purged);
            expect.soft(
                unpurged,
                `Detected ${unpurged.length} unpurged stranded test record(s).`
            ).toHaveLength(0);
            expect.soft(
                skippedResources,
                `${skippedResources.length} resource(s) could not be scanned: ${skippedResources
                    .map((r) => r.endpoint)
                    .join(', ')}`
            ).toHaveLength(0);
        }
    });
});

type SweepScanResult = { ok: true; items: any[] } | { ok: false; reason: string };

/**
 * Option B (`target.sweep` defined): a single DB-filtered request. It deliberately does NOT fall back to an
 * unpaged read when rejected, so a broken filter surfaces as an incomplete scan instead of silently paying
 * the full-table cost.
 * Option A (default): unpaged read, then `size=1000`, then the bare endpoint.
 * The backend only runs the query when paging info is present, hence `page=UNPAGED` on filtered reads too.
 */
async function fetchSweepCandidates(
    adminRequest: APIRequestContext,
    target: SweepTarget
): Promise<SweepScanResult> {
    let response;
    if (target.sweep) {
        audit.tentative(`Scanning endpoint for leftover test records: ${target.endpoint} (filter: ${target.sweep.filter})`);
        response = await adminRequest.get(target.endpoint, {
            params: { filter: target.sweep.filter, page: 'UNPAGED' },
            timeout: scanTimeout,
        });
        if (!response.ok()) {
            return { ok: false, reason: `HTTP ${response.status()} on filtered sweep query` };
        }
    } else {
        audit.tentative(`Scanning endpoint for leftover test records: ${target.endpoint} (unpaged)`);
        response = await adminRequest.get(`${target.endpoint}?page=UNPAGED`, { timeout: scanTimeout });
        if (!response.ok()) {
            response = await adminRequest.get(`${target.endpoint}?size=1000`, { timeout: scanTimeout });
            if (!response.ok()) {
                response = await adminRequest.get(target.endpoint, { timeout: scanTimeout });
            }
        }
        if (!response.ok()) {
            return { ok: false, reason: `HTTP ${response.status()} on all read attempts` };
        }
    }
    const json = await response.json().catch(() => null);
    return { ok: true, items: extractItems(json) };
}
