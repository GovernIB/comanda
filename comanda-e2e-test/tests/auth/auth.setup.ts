import { test as setup } from '@playwright/test';
import { ROLES, ensureAuthenticatedRole } from './session';
import { hasCredentials } from './credentials';

export { AUTH_DIR, ROLES, Role } from './session';

for (const role of ROLES) {
    setup(`Authenticate as ${role}`, async ({ browser, baseURL }) => {
        if (!hasCredentials(role)) {
            if (role === 'COM_ADMIN') {
                throw new Error(
                    `[Auth Setup] Missing mandatory credentials for COM_ADMIN.\n` +
                    `Set E2E_ADMIN_USER/E2E_ADMIN_PASS in your .env file or environment.`
                );
            }
            console.log(`[Auth Setup] ℹ Skipping ${role}: no credentials configured.`);
            return;
        }

        console.log(`[Auth Setup] Ensuring authentication and valid session for role: ${role}`);
        const { storageStatePath, token } = await ensureAuthenticatedRole(browser, role, { baseURL });
        console.log(`[Auth Setup] ✓ Session ready for ${role} at: ${storageStatePath} (token: ${token ? 'acquired' : 'none'})`);
    });
}
