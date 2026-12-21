import { test, expect } from '@playwright/test';
import {
    createSuiteContext,
    asCreatedEntityId,
    generateTestCode,
    ResourceSuiteContext,
} from '../utils/suiteContext';

test.describe('ResourceSuiteContext Unit Tests', () => {
    test('asCreatedEntityId casts valid ids and rejects null/undefined/empty', () => {
        expect(asCreatedEntityId(123)).toBe(123);
        expect(asCreatedEntityId('abc')).toBe('abc');

        expect(() => asCreatedEntityId(null as any)).toThrow(
            /Cannot cast empty\/null value to CreatedEntityId/
        );
        expect(() => asCreatedEntityId(undefined as any)).toThrow(
            /Cannot cast empty\/null value to CreatedEntityId/
        );
        expect(() => asCreatedEntityId('')).toThrow(
            /Cannot cast empty\/null value to CreatedEntityId/
        );
    });

    test('Primary entity tracking: setCreatedId, getCreatedId, hasCreatedId, clear', () => {
        const ctx = createSuiteContext('Entorn');
        expect(ctx.hasCreatedId()).toBe(false);
        expect(() => ctx.getCreatedId()).toThrow(
            /Required entity was not created in prior step/
        );

        ctx.setCreatedId(42);
        expect(ctx.hasCreatedId()).toBe(true);
        expect(ctx.getCreatedId()).toBe(42);

        ctx.clear();
        expect(ctx.hasCreatedId()).toBe(false);
        expect(() => ctx.getCreatedId()).toThrow(
            /Required entity was not created in prior step/
        );
    });

    test('Auxiliary entity tracking: trackAuxiliary, untrackAuxiliary, clearAuxiliary', () => {
        const ctx = createSuiteContext('Entorn');
        expect(ctx.getAuxiliaryEntities()).toHaveLength(0);

        ctx.trackAuxiliary('api/entorns', 1, 'QA_PARENT');
        ctx.trackAuxiliary('api/entornApps/', 2); // Verify trailing slash normalization

        const auxiliaries = ctx.getAuxiliaryEntities();
        expect(auxiliaries).toHaveLength(2);
        expect(auxiliaries[0]).toEqual({
            endpoint: 'api/entorns',
            id: 1,
            code: 'QA_PARENT',
        });
        expect(auxiliaries[1]).toEqual({
            endpoint: 'api/entornApps',
            id: 2,
            code: undefined,
        });

        // Untrack by ID
        ctx.untrackAuxiliary(1);
        expect(ctx.getAuxiliaryEntities()).toHaveLength(1);
        expect(ctx.getAuxiliaryEntities()[0].id).toBe(2);

        // Clear all
        ctx.clearAuxiliary();
        expect(ctx.getAuxiliaryEntities()).toHaveLength(0);
    });

    test('untrackAuxiliary with endpoint only removes matching entity when same ID exists across endpoints', () => {
        const ctx = createSuiteContext('Entorn');
        ctx.trackAuxiliary('api/entorns', 10, 'ENT_10');
        ctx.trackAuxiliary('api/apps', 10, 'APP_10');
        ctx.trackAuxiliary('api/entornApps', 10, 'REL_10');

        expect(ctx.getAuxiliaryEntities()).toHaveLength(3);

        // Untrack only the app with id 10
        ctx.untrackAuxiliary(10, 'api/apps');

        const remaining = ctx.getAuxiliaryEntities();
        expect(remaining).toHaveLength(2);
        expect(remaining.map((e) => e.endpoint)).toEqual(['api/entorns', 'api/entornApps']);
    });

    test('cleanupAuxiliaries purges tracked entities in reverse dependency order (LIFO)', async () => {
        const ctx = createSuiteContext('TestResource');

        ctx.trackAuxiliary('api/parents', 10, 'PARENT');
        ctx.trackAuxiliary('api/children', 20, 'CHILD');

        const deletedUrls: string[] = [];
        const checkedUrls: string[] = [];

        const mockRequestContext = {
            get: async (url: string) => {
                checkedUrls.push(url);
                return { ok: () => true, status: () => 200 };
            },
            delete: async (url: string) => {
                deletedUrls.push(url);
                return { ok: () => true, status: () => 204 };
            },
        };

        const purgedLogs: any[] = [];
        const mockAudit = {
            cleanupPurged: (info: any) => purgedLogs.push(info),
        };

        await ctx.cleanupAuxiliaries(mockRequestContext, mockAudit);

        // LIFO verification: child (20) must be cleaned up before parent (10)
        expect(deletedUrls).toEqual(['api/children/20', 'api/parents/10']);
        expect(checkedUrls).toEqual(['api/children/20', 'api/parents/10']);
        expect(purgedLogs).toHaveLength(2);
        expect(purgedLogs[0].code).toBe('CHILD');
        expect(purgedLogs[1].code).toBe('PARENT');
        expect(ctx.getAuxiliaryEntities()).toHaveLength(0);
    });

    test('generateTestCode produces unique QA_-prefixed codes within maxLength', () => {
        const code1 = generateTestCode('QA_ENT', 16);
        const code2 = generateTestCode('ENT', 16);

        expect(code1.startsWith('QA_ENT_')).toBe(true);
        expect(code1.length).toBeLessThanOrEqual(16);
        expect(code2.startsWith('QA_ENT_')).toBe(true);
        expect(code2.length).toBeLessThanOrEqual(16);
        expect(code1).not.toBe(code2);
    });
});
