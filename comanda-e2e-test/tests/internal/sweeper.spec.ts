import { test, expect } from '@playwright/test';
import { isTestEntity, extractItems, prefixLikeFilter, matchesTestPrefix } from '../utils/sweeperHelpers';
import { SWEEP_TARGETS } from '../audit/sweepTargets';

test.describe('Residual Data Sweeper Helpers Unit Tests', () => {
    test('isTestEntity accurately detects QA_, E2E_, and UK_ prefixed entities', () => {
        expect(isTestEntity({ codi: 'QA_E2E_ENT' })).toBe(true);
        expect(isTestEntity({ nom: 'E2E_TEMP_APP' })).toBe(true);
        expect(isTestEntity({ name: 'QA_123' })).toBe(true);
        expect(isTestEntity({ code: 'E2E_TEST' })).toBe(true);
        expect(isTestEntity({ codi: 'UK_12345678' })).toBe(true);

        // Nested association entities (e.g. EntornApp)
        expect(isTestEntity({ entornAppDescription: 'QA_ENT_APP_DESC' })).toBe(true);
        expect(isTestEntity({ app: { codi: 'QA_APP_123' }, entorn: { codi: 'DEV' } })).toBe(true);
        expect(isTestEntity({ app: { codi: 'PRO_APP' }, entorn: { codi: 'QA_ENT_456' } })).toBe(true);
        expect(isTestEntity({ app: { codi: 'PRO_APP' }, entorn: { codi: 'PRO_ENT' } })).toBe(false);

        // Production / standard records
        expect(isTestEntity({ codi: 'DEV' })).toBe(false);
        expect(isTestEntity({ codi: 'PRO' })).toBe(false);
        expect(isTestEntity({ nom: 'Aplicacio Comanda' })).toBe(false);
        expect(isTestEntity(null)).toBe(false);
        expect(isTestEntity(undefined)).toBe(false);
        expect(isTestEntity({})).toBe(false);
    });

    test('extractItems supports plain arrays, Spring Page content, items, and HAL embedded', () => {
        // Plain array
        expect(extractItems([{ id: 1 }])).toEqual([{ id: 1 }]);

        // Spring Page content
        expect(extractItems({ content: [{ id: 2 }], totalElements: 1 })).toEqual([{ id: 2 }]);

        // items array
        expect(extractItems({ items: [{ id: 3 }] })).toEqual([{ id: 3 }]);

        // HAL embedded
        expect(extractItems({ _embedded: { entorns: [{ id: 4 }, { id: 5 }] } })).toEqual([
            { id: 4 },
            { id: 5 },
        ]);

        // Empty / unknown
        expect(extractItems(null)).toEqual([]);
        expect(extractItems({})).toEqual([]);
    });

    test('prefixLikeFilter builds a DB-side springFilter over every prefix and field', () => {
        expect(prefixLikeFilter(['valor'])).toBe("valor ~ 'QA_*' or valor ~ 'E2E_*' or valor ~ 'UK_*'");
        expect(prefixLikeFilter(['codi', 'nom'])).toBe(
            "codi ~ 'QA_*' or codi ~ 'E2E_*' or codi ~ 'UK_*' or nom ~ 'QA_*' or nom ~ 'E2E_*' or nom ~ 'UK_*'"
        );
    });

    test('matchesTestPrefix checks each field independently and is the case-sensitive gate', () => {
        expect(matchesTestPrefix({ valor: 'QA_DV_1' }, ['valor'])).toBe('QA_DV_1');
        expect(matchesTestPrefix({ codi: 'PRO_IND', nom: 'E2E_NAME' }, ['codi', 'nom'])).toBe('E2E_NAME');
        // DB LIKE is case-insensitive and `_` is a wildcard: over-matches must be rejected client-side
        expect(matchesTestPrefix({ valor: 'qa_lower' }, ['valor'])).toBeUndefined();
        expect(matchesTestPrefix({ valor: 'QAX_wild' }, ['valor'])).toBeUndefined();
        // Relationship fields are not inspected
        expect(matchesTestPrefix({ valor: 'PRO', dimensio: { nom: 'QA_DIM' } }, ['valor'])).toBeUndefined();
        expect(matchesTestPrefix(null, ['valor'])).toBeUndefined();
    });

    test('SWEEP_TARGETS config is coherent', () => {
        const names = SWEEP_TARGETS.map((t) => t.name);
        expect(new Set(names).size).toBe(names.length);
        for (const target of SWEEP_TARGETS) {
            if (target.sweep) {
                expect(target.sweep.filter.trim().length, `${target.name} sweep filter`).toBeGreaterThan(0);
                expect(target.sweep.matchFields.length, `${target.name} matchFields`).toBeGreaterThan(0);
            }
        }
        const byName = Object.fromEntries(SWEEP_TARGETS.map((t) => [t.name, t]));
        expect(byName.AlarmaConfig.purge).toBe('report-only');
        expect(byName.DimensioValor.purge).toBe('report-only');
        expect(byName.DimensioValor.sweep?.matchFields).toEqual(['valor']);
        expect(byName.Indicadors.sweep?.matchFields).toEqual(['codi', 'nom']);
    });
});
