/**
 * COMANDA E2E Test Suite - Structured Audit Logger
 *
 * Provides standardized, auditable log formatting for all E2E resource tests,
 * tracking tentative actions, register lifecycle, role verifications, reuse, and cleanup.
 */

import { test } from '@playwright/test';

export type AuditScope = 'COM_USER' | 'COM_CONSULTA' | 'COM_ADMIN' | 'ACL';

export type AuditActionType =
    | 'START'
    | 'TENTATIVE'
    | 'SUCCESS'
    | 'FAILURE'
    | 'VERIFY_ROLE'
    | 'REUSE'
    | 'CLEANUP:CHECK'
    | 'CLEANUP:LEFTOVER'
    | 'CLEANUP:PURGED'
    | 'CLEANUP:ALERT'
    | 'GLOBAL_SCAN';

export class AuditLogger {
    private readonly resourceName: string;

    constructor(resourceName: string) {
        this.resourceName = resourceName;
    }

    private format(type: AuditActionType, message: string, details?: any): string {
        const timestamp = new Date().toISOString();
        const base = `[${timestamp}] [AUDIT:${type}] [${this.resourceName}] ${message}`;
        if (details !== undefined) {
            const detailStr = typeof details === 'object' ? JSON.stringify(details) : String(details);
            return `${base} | Details: ${detailStr}`;
        }
        return base;
    }

    start(testName: string, role?: string): void {
        const roleInfo = role ? ` (Role: ${role})` : '';
        console.log(this.format('START', `Test starting: ${testName}${roleInfo}`));
    }

    tentative(action: string, details?: any): void {
        console.log(this.format('TENTATIVE', action, details));
    }

    success(action: string, details?: any): void {
        console.log(this.format('SUCCESS', action, details));
    }

    failure(action: string, error?: any): void {
        const errMsg = error?.message || error || 'Unknown error';
        console.error(this.format('FAILURE', `Failed: ${action} - Error: ${errMsg}`, error));
    }

    /**
     * Executes an action wrapped within native Playwright test.step() for visual reporting
     * while emitting structured audit traces (tentative, success, failure).
     * Automatically falls back to direct execution if invoked outside an active test (e.g. in hooks).
     */
    async step<T>(title: string, action: () => T | Promise<T>): Promise<T> {
        this.tentative(title);
        const execute = async () => {
            try {
                const result = await action();
                this.success(title);
                return result;
            } catch (err: any) {
                this.failure(title, err);
                throw err;
            }
        };

        if (typeof test?.step === 'function') {
            try {
                return await test.step(`[${this.resourceName}] ${title}`, execute);
            } catch (err: any) {
                if (
                    err?.message?.includes('can only be called from a test') ||
                    err?.message?.includes('test.step')
                ) {
                    return await execute();
                }
                throw err;
            }
        } else {
            return await execute();
        }
    }

    /**
     * Executes a role-scoped verification block, emitting a Playwright test annotation
     * and wrapping nested expect() calls inside `[ROLE:<scope>:<tag>] <summary>` test.step
     * so test reporters and traces can inspect per-(pillar, scope) assertion counts.
     */
    async verifyRole<T>(
        scope: AuditScope,
        tag: string,
        summary: string,
        action: () => T | Promise<T>
    ): Promise<T> {
        console.log(
            this.format('VERIFY_ROLE', `[${scope}] [${tag}] ${summary}`)
        );

        try {
            if (typeof test?.info === 'function') {
                const info = test.info();
                info.annotations.push({
                    type: 'e2e-role-verify',
                    description: JSON.stringify({
                        scope,
                        tag,
                        resource: this.resourceName,
                        summary,
                    }),
                });
            }
        } catch {
            // Outside an active Playwright test invocation
        }

        const execute = async () => {
            try {
                const result = await action();
                this.success(`[${scope}:${tag}] ${summary}`);
                return result;
            } catch (err: any) {
                this.failure(`[${scope}:${tag}] ${summary}`, err);
                throw err;
            }
        };

        if (typeof test?.step === 'function') {
            try {
                return await test.step(`[ROLE:${scope}:${tag}] ${summary}`, execute);
            } catch (err: any) {
                if (
                    err?.message?.includes('can only be called from a test') ||
                    err?.message?.includes('test.step')
                ) {
                    return await execute();
                }
                throw err;
            }
        }
        return await execute();
    }

    reuse(entityId: string | number, code: string, targetTest: string): void {
        console.log(
            this.format(
                'REUSE',
                `Reusing entity (ID: ${entityId}, Code: '${code}') for downstream test '${targetTest}'`
            )
        );
    }

    cleanupCheck(target: string): void {
        console.log(this.format('CLEANUP:CHECK', `Checking residual state for '${target}'`));
    }

    cleanupLeftover(details: { id: string | number; code?: string; endpoint?: string }): void {
        console.warn(
            this.format(
                'CLEANUP:LEFTOVER',
                `Stranded test entity detected requiring cleanup`,
                details
            )
        );
    }

    cleanupPurged(details: { id: string | number; code?: string; endpoint?: string }): void {
        console.log(
            this.format(
                'CLEANUP:PURGED',
                `Successfully purged stranded test entity via REST API`,
                details
            )
        );
    }

    cleanupAlert(message: string, error?: any): void {
        console.error(
            this.format(
                'CLEANUP:ALERT',
                `CRITICAL: Cleanup failed! Manual intervention required: ${message}`,
                error
            )
        );
    }
}

export function createAuditLogger(resourceName: string): AuditLogger {
    return new AuditLogger(resourceName);
}
