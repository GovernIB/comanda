import { prefixLikeFilter } from '../utils/sweeperHelpers';

/**
 * Optional per-resource sweep query (option B). When a target defines no `sweep`, the audit falls back to
 * option A: an unpaged collection read filtered client-side with `isTestEntity`.
 */
export interface SweepQuery {
    /**
     * springFilter sent as `?filter=` and evaluated in the database. Reference only the resource's own
     * columns (no relationship paths) so the query stays a cheap single-table scan.
     */
    filter: string;
    /** Top-level fields checked client-side (independently) to confirm a test prefix and label the record. */
    matchFields: readonly string[];
}

/**
 * - `delete` (default): `npm run test:cleanup-purge` issues `DELETE {endpoint}/{id}`.
 * - `report-only`: stranded records are reported but never deleted, even in purge mode (typically because
 *   the resource grants no REST DELETE permission); manual cleanup is required.
 */
export type SweepPurgePolicy = 'delete' | 'report-only';

export interface SweepTarget {
    name: string;
    endpoint: string;
    sweep?: SweepQuery;
    purge?: SweepPurgePolicy;
}

/**
 * Known maintenance resource endpoints ordered with child/dependent entities FIRST
 * so explicit `npm run test:cleanup-purge` runs avoid FK constraint violations.
 */
export const SWEEP_TARGETS: ReadonlyArray<SweepTarget> = [
    // 1. Child / dependent association entities
    { name: 'EntornApp', endpoint: 'api/entornApps' },
    // AlarmaConfig grants no DELETE permission (AlarmaConfig.java accessConstraints); its only deletion path is
    // the `delete_alarmaConfig` action, which soft-deletes (esborrat=true) and finalizes related alarms.
    { name: 'AlarmaConfig', endpoint: 'api/alarmaConfigs', purge: 'report-only' },
    // DimensioValor rows come from statistics ingestion and grant READ only (DimensioValor.java accessConstraints).
    // Filter on the row's own `valor` column instead of an unpaged read of a potentially very large table.
    {
        name: 'DimensioValor',
        endpoint: 'api/dimensioValors',
        sweep: { filter: prefixLikeFilter(['valor']), matchFields: ['valor'] },
        purge: 'report-only',
    },

    // 2. Core entities
    { name: 'Entorn', endpoint: 'api/entorns' },
    { name: 'App', endpoint: 'api/apps' },
    { name: 'Dimensions', endpoint: 'api/dimensions' },
    { name: 'Entitats', endpoint: 'api/entitats' },
    // Indicador grows with statistics ingestion; filter DB-side on its own `codi`/`nom` columns.
    {
        name: 'Indicadors',
        endpoint: 'api/indicadors',
        sweep: { filter: prefixLikeFilter(['codi', 'nom']), matchFields: ['codi', 'nom'] },
    },
    { name: 'EstadisticaWidget', endpoint: 'api/estadisticaWidgets' },
    { name: 'Plantilla', endpoint: 'api/plantilla' },
    { name: 'Paletes', endpoint: 'api/paleta' },
    { name: 'Avisos', endpoint: 'api/avisos' },
    { name: 'Parametres', endpoint: 'api/parametres' },
    { name: 'Dashboards', endpoint: 'api/dashboards' },
];
