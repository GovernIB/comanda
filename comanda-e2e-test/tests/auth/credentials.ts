export interface UserCredentials {
    usuari: string;
    password: string;
}

/**
 * Normalizes role names to candidate environment variable prefixes.
 * e.g., 'COM_ADMIN' -> ['ADMIN', 'COM_ADMIN']
 */
function getEnvRoleKeys(role: string): string[] {
    const upper = role.toUpperCase();
    const short = upper.replace(/^COM_/, '');
    return Array.from(new Set([short, upper]));
}

/**
 * Retrieves credentials for a given role directly from environment variables (loaded via .env).
 */
export function getCredentials(role: string): UserCredentials {
    const keys = getEnvRoleKeys(role);

    for (const key of keys) {
        const usuari = process.env[`E2E_${key}_USER`];
        const password = process.env[`E2E_${key}_PASS`];
        if (usuari && password) {
            return { usuari, password };
        }
    }

    const primaryKey = keys[0];
    throw new Error(
        `[Auth] Missing credentials for role "${role}".\n` +
        `Please set E2E_${primaryKey}_USER and E2E_${primaryKey}_PASS in your .env file or environment.\n` +
        `See .env.example for a template.`
    );
}

/**
 * Checks whether credentials are configured for a given role in environment variables.
 */
export function hasCredentials(role: string): boolean {
    const keys = getEnvRoleKeys(role);
    return keys.some(
        (key) => Boolean(process.env[`E2E_${key}_USER`]) && Boolean(process.env[`E2E_${key}_PASS`])
    );
}
