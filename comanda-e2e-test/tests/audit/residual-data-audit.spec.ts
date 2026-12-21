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

test.describe('Global Residual Test Data Audit & Sweeper', () => {
    test('Scan all maintenance resources for stranded test records (QA_*, E2E_*, UK_*)', async ({
        adminRequest,
    }) => {
        // Default behavior:
        // - isPurgeEnabled = false (purge only when E2E_PURGE_LEFTOVERS === 'true', e.g. `npm run test:cleanup-purge`)
        // - isStrictAudit = false (warn without failing or deleting by default so failed runs stay inspectable in DB;
        //   set E2E_STRICT_AUDIT=true in CI if stranded records should fail the build)
        const isPurgeEnabled = process.env.E2E_PURGE_LEFTOVERS === 'true';
        const isStrictAudit = process.env.E2E_STRICT_AUDIT === 'true';
        audit.start('Residual Test Data Global Scan', 'COM_ADMIN');

        const strandedRecords: Array<{
            resource: string;
            endpoint: string;
            id: string | number;
            identifier: string;
            purged: boolean;
        }> = [];

        for (const res of BASE_RESOURCE_ENDPOINTS) {
            try {
                audit.tentative(`Scanning endpoint for leftover test records: ${res.endpoint} (unpaged)`);
                let response = await adminRequest.get(`${res.endpoint}?page=UNPAGED`);
                if (!response.ok()) {
                    response = await adminRequest.get(`${res.endpoint}?size=1000`);
                    if (!response.ok()) {
                        response = await adminRequest.get(res.endpoint);
                    }
                }

                if (!response.ok()) {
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
        } else {
            console.log(
                '\n[AUDIT:GLOBAL_SCAN:SUMMARY] ✓ All scanned resources are 100% clean of stranded test data.\n'
            );
        }

        if (isStrictAudit) {
            const unpurged = strandedRecords.filter((r) => !r.purged);
            expect(
                unpurged,
                `Detected ${unpurged.length} unpurged stranded test record(s).`
            ).toHaveLength(0);
        }
    });
});
