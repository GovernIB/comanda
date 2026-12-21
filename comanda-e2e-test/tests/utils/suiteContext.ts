/**
 * COMANDA E2E Test Suite - Typed Suite Context & Branded Types
 *
 * Enforces hermetic test isolation by guaranteeing that tests can ONLY
 * reference entities created explicitly within the test execution lifecycle.
 *
 * Prevents fallbacks to unverified pre-existing database records (e.g. `|| 1`).
 */

declare const __brand: unique symbol;

/**
 * Branded Type representing an entity ID created explicitly during test execution.
 * The TypeScript compiler rejects raw numeric or string literals (like `1` or `|| 1`)
 * when passed to routes or functions requiring `CreatedEntityId`.
 */
export type CreatedEntityId = (string | number) & { readonly [__brand]: 'CreatedEntityId' };

/**
 * Casts a freshly created ID from an API response into a validated CreatedEntityId.
 */
export function asCreatedEntityId(id: string | number): CreatedEntityId {
    if (id === undefined || id === null || id === '') {
        throw new Error('[LIFECYCLE ERROR] Cannot cast empty/null value to CreatedEntityId.');
    }
    return id as CreatedEntityId;
}

/**
 * Generates a unique, collision-resistant test code with a mandatory `QA_` prefix
 * and a random/timestamp alphanumeric suffix, strictly respecting `maxLength`
 * (default 16 chars to satisfy JPA `@Size(max = 16)` constraints).
 *
 * Generated once per suite module load so all sequential tests in `test.describe.serial`
 * share the exact same unique identifier without colliding with prior or concurrent runs.
 *
 * Example: `generateTestCode('QA_ENT', 16)` -> `'QA_ENT_K9X4M2A'` (14 chars)
 */
export function generateTestCode(prefix: string = 'QA_E2E', maxLength: number = 16): string {
    const clean = prefix.trim().replace(/^_+/, '').replace(/_+$/, '');
    const normalizedPrefix =
        clean.startsWith('QA_') || clean.startsWith('E2E_') || clean.startsWith('UK_')
            ? clean
            : `QA_${clean}`;
    const timePart = Date.now().toString(36).slice(-4).toUpperCase();
    const randPart = Math.random().toString(36).substring(2, 5).toUpperCase().padEnd(3, '0');
    const suffix = `${timePart}${randPart}`; // 7 alphanumeric chars
    const availablePrefixLen = Math.max(3, maxLength - suffix.length - 1);
    const trimmedPrefix = normalizedPrefix.slice(0, availablePrefixLen);
    return `${trimmedPrefix}_${suffix}`.slice(0, maxLength);
}

/**
 * Manages suite-level entity lifecycle with compile-time and runtime safety.
 */
export class ResourceSuiteContext {
    private _createdId?: CreatedEntityId;
    private readonly resourceName: string;
    private _auxiliaryEntities: AuxiliaryEntity[] = [];

    constructor(resourceName: string) {
        this.resourceName = resourceName;
        this._auxiliaryEntities = [];
    }

    /**
     * Stores the ID of an entity created in an earlier test step.
     */
    setCreatedId(id: string | number): void {
        this._createdId = asCreatedEntityId(id);
    }

    /**
     * Retrieves the created entity ID.
     * Guaranteed to return `CreatedEntityId` (never undefined) for TypeScript.
     * Throws an informative Lifecycle Error if called before creation succeeds.
     */
    getCreatedId(): CreatedEntityId {
        if (this._createdId === undefined) {
            throw new Error(
                `[LIFECYCLE PREREQUISITE ERROR] [${this.resourceName}] Required entity was not created in prior step ` +
                `(createdId is undefined). Downstream tests cannot proceed without referencing uncreated/foreign data.`
            );
        }
        return this._createdId;
    }

    /**
     * Checks if a created ID is currently active in the context.
     */
    hasCreatedId(): boolean {
        return this._createdId !== undefined;
    }

    /**
     * Clears the context once the entity has been destroyed (e.g. in GEN-ESBO).
     */
    clear(): void {
        this._createdId = undefined;
    }

    /**
     * Registers an auxiliary entity created during tests for automated cleanup in afterAll.
     * Returns the validated CreatedEntityId.
     */
    trackAuxiliary(endpoint: string, id: string | number, code?: string): CreatedEntityId {
        const brandedId = asCreatedEntityId(id);
        const cleanEndpoint = endpoint.replace(/\/+$/, '');
        this._auxiliaryEntities.push({
            endpoint: cleanEndpoint,
            id: brandedId,
            code,
        });
        return brandedId;
    }

    /**
     * Removes an auxiliary entity from tracking when deleted explicitly during a test.
     * If endpoint is specified, matches both endpoint and id.
     */
    untrackAuxiliary(id: string | number, endpoint?: string): void {
        const stringId = String(id);
        const cleanEndpoint = endpoint ? endpoint.replace(/\/+$/, '') : undefined;
        this._auxiliaryEntities = this._auxiliaryEntities.filter((e) => {
            if (cleanEndpoint) {
                return !(String(e.id) === stringId && e.endpoint === cleanEndpoint);
            }
            return String(e.id) !== stringId;
        });
    }

    /**
     * Returns a copy of tracked auxiliary entities.
     */
    getAuxiliaryEntities(): readonly AuxiliaryEntity[] {
        return [...this._auxiliaryEntities];
    }

    /**
     * Clears all auxiliary tracking records.
     */
    clearAuxiliary(): void {
        this._auxiliaryEntities = [];
    }

    /**
     * Automatically cleans up all tracked auxiliary entities in reverse dependency order (LIFO).
     */
    async cleanupAuxiliaries(
        requestContext: { get: (url: string) => Promise<any>; delete: (url: string) => Promise<any> },
        audit?: { cleanupPurged?: (info: any) => void; cleanupCheck?: (target: string) => void; cleanupAlert?: (msg: string) => void }
    ): Promise<void> {
        while (this._auxiliaryEntities.length > 0) {
            const aux = this._auxiliaryEntities.pop()!;
            const itemUrl = `${aux.endpoint}/${aux.id}`;
            audit?.cleanupCheck?.(`auxiliary ${aux.endpoint} ID=${aux.id}`);
            try {
                const checkRes = await requestContext.get(itemUrl);
                if (checkRes.ok()) {
                    const delRes = await requestContext.delete(itemUrl);
                    if (delRes.ok() || delRes.status() === 204 || delRes.status() === 404) {
                        audit?.cleanupPurged?.({
                            id: aux.id,
                            code: aux.code,
                            endpoint: aux.endpoint,
                        });
                    } else {
                        audit?.cleanupAlert?.(
                            `Failed to purge leftover auxiliary ${aux.endpoint} ID=${aux.id} (HTTP ${delRes.status()})`
                        );
                    }
                }
            } catch (err: any) {
                audit?.cleanupAlert?.(`Error during auxiliary cleanup of ${itemUrl}: ${err?.message || err}`);
            }
        }
    }
}

export interface AuxiliaryEntity {
    endpoint: string;
    id: CreatedEntityId;
    code?: string;
}

export function createSuiteContext(resourceName: string): ResourceSuiteContext {
    return new ResourceSuiteContext(resourceName);
}
