import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { isTestEntity, extractItems } from '../utils/sweeperHelpers';

const audit = createAuditLogger('GlobalCleanupAudit');

/**
 * Known maintenance resource endpoints ordered with child/dependent entities FIRST
 * so explicit `npm run test:cleanup-purge` runs avoid FK constraint violations.
 */
const BASE_RESOURCE_ENDPOINTS: ReadonlyArray<{ name: string; endpoint: string }> = [
    // 1. Child / dependent association entities
    { name: 'EntornApp', endpoint: 'api/entornApps' },
    { name: 'AlarmaConfig', endpoint: 'api/alarmaConfigs' },
    { name: 'DimensioValor', endpoint: 'api/dimensioValors' },

    // 2. Core entities
    { name: 'Entorn', endpoint: 'api/entorns' },
    { name: 'App', endpoint: 'api/apps' },
    { name: 'Dimensions', endpoint: 'api/dimensions' },
    { name: 'Entitats', endpoint: 'api/entitats' },
    { name: 'Indicadors', endpoint: 'api/indicadors' },
    { name: 'EstadisticaWidget', endpoint: 'api/estadisticaWidgets' },
    { name: 'Plantilla', endpoint: 'api/plantilla' },
    { name: 'Paletes', endpoint: 'api/paleta' },
    { name: 'Avisos', endpoint: 'api/avisos' },
    { name: 'Parametres', endpoint: 'api/parametres' },
    { name: 'Dashboards', endpoint: 'api/dashboards' },
];

// Unpaged collection reads can be large/slow on shared environments, so the audit uses its own
// per-request timeout (default 2 min) instead of the 20s action timeout.
const scanTimeout = Number(process.env.E2E_AUDIT_SCAN_TIMEOUT) || 120_000;
const TEST_TIMEOUT_BUFFER_MS = 60_000;

test.describe('Global Residual Test Data Audit & Sweeper', () => {
    test('Scan all maintenance resources for stranded test records (QA_*, E2E_*, UK_*)', async ({
        adminRequest,
    }) => {
        // Worst case: every endpoint consumes one full scan timeout (a timeout skips the fallback GETs).
        test.setTimeout(BASE_RESOURCE_ENDPOINTS.length * scanTimeout + TEST_TIMEOUT_BUFFER_MS);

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

        for (const res of BASE_RESOURCE_ENDPOINTS) {
            try {
                audit.tentative(`Scanning endpoint for leftover test records: ${res.endpoint} (unpaged)`);
                let response = await adminRequest.get(`${res.endpoint}?page=UNPAGED`, { timeout: scanTimeout });
                if (!response.ok()) {
                    response = await adminRequest.get(`${res.endpoint}?size=1000`, { timeout: scanTimeout });
                    if (!response.ok()) {
                        response = await adminRequest.get(res.endpoint, { timeout: scanTimeout });
                    }
                }

                if (!response.ok()) {
                    const reason = `HTTP ${response.status()} on all read attempts`;
                    skippedResources.push({ resource: res.name, endpoint: res.endpoint, reason });
                    audit.failure(`Could not scan endpoint ${res.endpoint}: ${reason}`);
                    continue;
                }

                const json = await response.json().catch(() => null);
                const items = extractItems(json);
                const testItems = items.filter(isTestEntity);

                if (testItems.length === 0) {
                    audit.success(`Resource '${res.name}' is clean (0 stranded test records).`);
                } else {
                    for (const item of testItems) {
                        const id = item.id ?? item.codi;
                        const identifier = item.codi || item.nom || item.titol || String(id);
                        audit.cleanupLeftover({
                            id,
                            code: identifier,
                            endpoint: res.endpoint,
                        });

                        let purged = false;
                        if (isPurgeEnabled) {
                            audit.tentative(
                                `Attempting automated purge of stranded record '${identifier}' (ID: ${id}) via DELETE ${res.endpoint}/${id}`
                            );
                            let delRes = await adminRequest.delete(`${res.endpoint}/${id}`);
                            if (!delRes.ok() && (res.name === 'AlarmaConfig' || res.endpoint === 'api/alarmaConfigs')) {
                                delRes = await adminRequest.post(`api/alarmaConfigs/${id}/artifacts/action/delete_alarmaConfig`);
                            }
                            if (delRes.ok() || delRes.status() === 204 || delRes.status() === 404) {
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
