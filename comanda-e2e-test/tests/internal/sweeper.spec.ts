import { test, expect } from '@playwright/test';
import { isTestEntity, extractItems } from '../utils/sweeperHelpers';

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
});
