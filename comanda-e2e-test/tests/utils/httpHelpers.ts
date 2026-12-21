/**
 * Safe HTTP JSON body reader for Playwright APIResponse objects.
 * Centralizes try/catch handling so spec files never need inline `.catch(() => null)`.
 */
export async function readJsonBody<T = any>(
    response: { json: () => Promise<any> }
): Promise<T | null> {
    try {
        return (await response.json()) as T;
    } catch {
        return null;
    }
}
