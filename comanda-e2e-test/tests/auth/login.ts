import { Page, expect } from '@playwright/test';
import { UserCredentials } from './credentials';

/**
 * Performs adaptive login depending on the Identity Provider displayed:
 * - Keycloak (Local / Docker / direct test realm): single-step form (#username / #password / #kc-login)
 * - Soffid SAML (dev.caib.es / staging corporate SSO): two-step form (#j_username -> #loginpassbutton -> #j_password)
 *
 * If already authenticated, this will detect that the IdP form is not shown and return safely.
 */
export async function performAdaptiveLogin(page: Page, creds: UserCredentials): Promise<void> {
    // Wait for either login form to appear, or check if already logged in / redirected
    const loginSelector = '#j_username, #username';
    const loginElement = await page.waitForSelector(loginSelector, { timeout: 15_000 }).catch(() => null);

    if (!loginElement) {
        console.log('[Auth] No IdP login form detected, verifying if already authenticated...');
        return;
    }

    const isSoffid = (await page.locator('#j_username').count()) > 0;

    if (isSoffid) {
        console.log('[Auth] Detected Soffid SAML login form.');
        const userField = page.locator('#j_username');
        if (await userField.isEditable().catch(() => false)) {
            await userField.fill(creds.usuari);
            await page.locator('#loginpassbutton').click();
        }

        const passField = page.locator('#j_password');
        await expect(passField).toBeVisible({ timeout: 10_000 });
        await passField.fill(creds.password);
        await page.locator('#loginpassbutton').click();
    } else {
        console.log('[Auth] Detected Keycloak login form.');
        await page.locator('#username').fill(creds.usuari);
        await page.locator('#password').fill(creds.password);
        await page.locator('#kc-login').click();
    }
}
