/**
 * Patterns used by E2E test runs for test entities.
 * Includes QA_ (standard test prefix), E2E_ (integration prefix), and UK_ (unique key collision tests).
 */
export const TEST_CODE_PREFIXES = ['QA_', 'E2E_', 'UK_'];

/**
 * Checks if an entity is a generated test entity by inspecting code, name, description,
 * and associated parent reference fields (e.g. app, entorn).
 */
export function isTestEntity(item: any): boolean {
    if (!item || typeof item !== 'object') return false;
    const directCode = String(
        item.codi || item.nom || item.name || item.code || item.entornAppDescription || ''
    );
    if (TEST_CODE_PREFIXES.some((prefix) => directCode.startsWith(prefix))) {
        return true;
    }

    // Inspect nested entity references (e.g. EntornApp -> item.app, item.entorn)
    const appCode = String(
        item.app?.codi || item.app?.nom || item.app?.code || item.app?.name || ''
    );
    if (TEST_CODE_PREFIXES.some((prefix) => appCode.startsWith(prefix))) {
        return true;
    }

    const entornCode = String(
        item.entorn?.codi || item.entorn?.nom || item.entorn?.code || item.entorn?.name || ''
    );
    if (TEST_CODE_PREFIXES.some((prefix) => entornCode.startsWith(prefix))) {
        return true;
    }

    return false;
}

/**
 * Normalizes different backend response formats into a flat array of items.
 * Supports plain arrays, Spring Page content ({ content: [...] }), items, and HAL embedded ({ _embedded: { ... } }).
 */
export function extractItems(body: any): any[] {
    if (Array.isArray(body)) return body;
    if (body && Array.isArray(body.items)) return body.items;
    if (body && Array.isArray(body.content)) return body.content;
    if (body && body._embedded) {
        for (const key of Object.keys(body._embedded)) {
            if (Array.isArray(body._embedded[key])) return body._embedded[key];
        }
    }
    return [];
}
