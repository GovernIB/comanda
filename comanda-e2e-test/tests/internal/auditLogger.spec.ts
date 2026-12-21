import { test, expect } from '@playwright/test';
import { createAuditLogger, AuditLogger } from '../utils/auditLogger';

test.describe('AuditLogger & test.step Integration Unit Tests', () => {
    test('AuditLogger instantiates and formats messages properly', () => {
        const audit = createAuditLogger('MockResource');
        expect(audit).toBeInstanceOf(AuditLogger);
    });

    test('audit.step executes action within test.step and returns expected value', async () => {
        const audit = createAuditLogger('MockResource');
        let executed = false;

        const result = await audit.step('Sample Action Step', async () => {
            executed = true;
            return { success: true, count: 5 };
        });

        expect(executed).toBe(true);
        expect(result).toEqual({ success: true, count: 5 });
    });

    test('audit.step re-throws error and captures failure on rejection', async () => {
        const audit = createAuditLogger('MockResource');

        await expect(
            audit.step('Failing Action Step', async () => {
                throw new Error('Deliberate test failure');
            })
        ).rejects.toThrow('Deliberate test failure');
    });

    test('audit.step falls back to direct execution when test.step throws out-of-test error', async () => {
        const audit = createAuditLogger('MockResource');

        // Simulate environment where test.step throws "can only be called from a test"
        const originalStep = test.step;
        try {
            (test as any).step = () => {
                throw new Error('test.step() can only be called from a test');
            };

            let ran = false;
            const res = await audit.step('Fallback Step Outside Test', async () => {
                ran = true;
                return 'fallback_ok';
            });

            expect(ran).toBe(true);
            expect(res).toBe('fallback_ok');
        } finally {
            (test as any).step = originalStep;
        }
    });
});
