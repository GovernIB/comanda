import { Browser, APIRequestContext, PlaywrightWorkerArgs } from '@playwright/test';
export type PlaywrightInstance = PlaywrightWorkerArgs['playwright'];
import path from 'path';
import fs from 'fs';
import { getCredentials, hasCredentials, UserCredentials } from './credentials';
import { performAdaptiveLogin } from './login';

export const AUTH_DIR = path.resolve(__dirname, '..', '..', '.auth');

/**
 * Returns the effective auth directory path, allowing dynamic override via E2E_AUTH_DIR.
 */
export function getAuthDir(): string {
    return process.env.E2E_AUTH_DIR || AUTH_DIR;
}

export const ROLES = ['COM_ADMIN', 'COM_CONSULTA', 'COM_USER'] as const;
export type Role = typeof ROLES[number];

/**
 * Returns the file path for the stored browser context session (cookies & localStorage) for a role.
 */
export function getRoleStorageStatePath(role: Role): string {
    return path.join(getAuthDir(), `${role}.json`);
}

/**
 * Returns the file path for the cached live Bearer token for a role.
 */
export function getRoleTokenPath(role: Role): string {
    return path.join(getAuthDir(), `${role}-token.txt`);
}

/**
 * Resolves and normalizes the application baseURL.
 * Ensures that it ends with a trailing slash so that relative URLs resolve relative to the context path.
 */
export function resolveBaseURL(customBaseURL?: string): string {
    const raw = customBaseURL || process.env.E2E_BASE_URL || 'http://localhost:8080/comandaback/';
    return raw.endsWith('/') ? raw : `${raw}/`;
}

/**
 * Ensures that the storage state JSON file contains the expected localStorage entries
 * ('comanda_userRole' and 'i18nextLng') for the application's origin.
 */
export function ensureLocalStorageInStorageState(
    storageStatePath: string,
    role: Role,
    baseURL: string
): void {
    try {
        if (!fs.existsSync(storageStatePath)) return;
        const content = fs.readFileSync(storageStatePath, 'utf-8');
        const state = JSON.parse(content);
        const urlObj = new URL(baseURL);
        const originUrl = urlObj.origin;

        if (!Array.isArray(state.origins)) {
            state.origins = [];
        }

        let originEntry = state.origins.find((o: any) => o.origin === originUrl);
        if (!originEntry) {
            originEntry = { origin: originUrl, localStorage: [] };
            state.origins.push(originEntry);
        }

        if (!Array.isArray(originEntry.localStorage)) {
            originEntry.localStorage = [];
        }

        const setOrUpdate = (name: string, value: string) => {
            const item = originEntry.localStorage.find((i: any) => i.name === name);
            if (item) {
                item.value = value;
            } else {
                originEntry.localStorage.push({ name, value });
            }
        };

        setOrUpdate('comanda_userRole', role);
        setOrUpdate('i18nextLng', 'ca');

        fs.writeFileSync(storageStatePath, JSON.stringify(state, null, 2), 'utf-8');
    } catch (e) {
        console.warn(`[Auth] Failed to ensure localStorage in storageState for ${role}:`, e);
    }
}

/**
 * Parses and decodes the JSON payload from a JWT token string.
 * Supports standard Base64 and Base64URL encodings.
 */
export function parseJwtPayload(token: string): Record<string, any> | null {
    if (!token || typeof token !== 'string') return null;
    const parts = token.split('.');
    if (parts.length < 2) return null;

    try {
        const base64Url = parts[1];
        let json: string;
        try {
            json = Buffer.from(base64Url, 'base64url').toString('utf-8');
        } catch {
            const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
            json = Buffer.from(base64, 'base64').toString('utf-8');
        }
        return JSON.parse(json);
    } catch {
        return null;
    }
}

/**
 * Validates whether a JWT token exists and has sufficient remaining lifetime (in seconds).
 * Default threshold is 60 seconds (requirement specifies > 30-60 seconds).
 */
export function isTokenValid(token: string | null | undefined, minRemainingSeconds: number = 60): boolean {
    if (!token) return false;
    const payload = parseJwtPayload(token);
    if (!payload || typeof payload.exp !== 'number') return false;

    const expMs = payload.exp * 1000;
    const remainingSeconds = (expMs - Date.now()) / 1000;
    return remainingSeconds > minRemainingSeconds;
}

/**
 * Determines whether the `Authorization: Bearer <token>` header should be sent
 * in APIRequestContext calls.
 *
 * Architectural Source of Truth:
 * - On JBoss (`WebSecurityConfig.java:112-118, 169`), `isOauth2ResourceServerActive()` is `false`
 *   and `/comandaback/authToken` exposes `keycloakPrincipal.getKeycloakSecurityContext().getIdTokenString()`,
 *   which is an OpenID Connect ID Token (`payload.typ === "ID"`), NOT an OAuth2 Access Token (`"Bearer"`).
 * - Accordingly, `ContainerAuthProvider.tsx:149` sets `bearerTokenActive: false`, and
 *   `ResourceApiProvider.tsx:1327` does NOT send `Authorization: Bearer <token>`; it authenticates
 *   all `/api/*` calls exclusively via the JBoss `JSESSIONID` session cookie (`credentials: 'include'`).
 * - If `Authorization: Bearer <idToken>` is sent to JBoss, `KeycloakAuthenticatorValve`'s
 *   `BearerTokenRequestAuthenticator` intercepts the header before checking `JSESSIONID`,
 *   rejects `typ: "ID"` (expecting `typ: "Bearer"`), and immediately returns HTTP 401.
 * - Conversely, in direct OAuth2 Resource Server mode (`KeycloakAuthProvider.tsx:249`), the token
 *   is an Access Token (`typ === "Bearer"`) and `Authorization: Bearer` is required.
 */
export function shouldSendBearerHeader(token: string | null | undefined): boolean {
    if (!token) return false;
    const forcedMode = process.env.E2E_AUTH_MODE?.toLowerCase();
    if (forcedMode === 'cookie') return false;
    if (forcedMode === 'bearer') return true;

    const payload = parseJwtPayload(token);
    if (!payload) return false;

    if (typeof payload.typ === 'string' && payload.typ.toUpperCase() === 'ID') {
        return false;
    }

    return true;
}

/**
 * Builds the HTTP headers for an authenticated Playwright APIRequestContext.
 * Always includes `Accept` and `X-App-Role`, and conditionally includes `Authorization: Bearer`
 * only when the token is a Bearer Access Token (omitting it for JBoss OIDC ID Tokens so JBoss
 * authenticates via the `JSESSIONID` cookie in `storageState`).
 */
export function buildAuthenticatedHeaders(
    role: Role,
    token?: string | null
): Record<string, string> {
    const headers: Record<string, string> = {
        Accept: 'application/json, text/plain, */*',
        'X-App-Role': role,
    };
    if (shouldSendBearerHeader(token)) {
        headers.Authorization = `Bearer ${token}`;
    }
    return headers;
}

/**
 * Extracts Bearer token from backend GET /authToken response body.
 * The endpoint produces `window.__AUTH_TOKEN__ = 'eyJhbGci...'` when logged in, or empty string `""` when not.
 */
export function extractTokenFromAuthResponse(responseText: string | null | undefined): string | null {
    if (!responseText) return null;
    const match = responseText.match(/window\.__AUTH_TOKEN__\s*=\s*['"]([^'"]+)['"]/);
    return match ? match[1] : null;
}

/**
 * Validates an active session against the backend /authToken endpoint.
 * Relative path 'authToken' is resolved against baseURL.
 */
export async function validateSessionWithAuthToken(
    requestContext: APIRequestContext,
    endpoint: string = 'authToken',
    minRemainingSeconds: number = 60
): Promise<{ valid: boolean; token: string | null }> {
    try {
        const res = await requestContext.get(endpoint, { timeout: 10_000 });
        if (!res.ok()) {
            return { valid: false, token: null };
        }
        // If request was redirected to IdP/login, the final URL will not match authToken
        if (!res.url().includes('authToken')) {
            return { valid: false, token: null };
        }
        const text = await res.text();
        const token = extractTokenFromAuthResponse(text);
        if (!token) {
            return { valid: false, token: null };
        }
        if (!isTokenValid(token, minRemainingSeconds)) {
            return { valid: false, token: null };
        }
        return { valid: true, token };
    } catch {
        return { valid: false, token: null };
    }
}

/**
 * In-flight promise lock per role to prevent concurrent redundant login flows within the same worker.
 */
const activeAuthLocks = new Map<Role, Promise<{ storageStatePath: string; token: string }>>();

/**
 * Tracks tokens whose server-side HTTP session (`JSESSIONID`) has already been verified
 * against `/authToken` within the current worker process for a specific baseURL.
 * For JBoss container-authenticated sessions (`typ: "ID"`), this ensures we validate the
 * server-side `JSESSIONID` at least once per worker run instead of blindly trusting a
 * stale `.auth/COM_*.json` file from an earlier run whose HTTP session may have timed out.
 */
const verifiedSessionTokens = new Map<string, string>();

/**
 * Clears cached in-memory verified session tokens (primarily for test isolation).
 */
export function clearVerifiedSessionTokens(): void {
    verifiedSessionTokens.clear();
}

/**
 * Ensures an authenticated session exists for the given role.
 * 1. Checks if session storage file exists.
 * 2. If present, calls GET /authToken to validate active session and JWT life.
 * 3. If valid, reuses existing session and guarantees localStorage entries.
 * 4. If missing, empty, or expired, performs on-demand login via performAdaptiveLogin,
 *    injects localStorage ('comanda_userRole', 'i18nextLng'), queries /authToken for token,
 *    and saves the storage state file.
 */
export async function ensureAuthenticatedRole(
    browser: Browser,
    role: Role,
    options?: { baseURL?: string; minRemainingSeconds?: number }
): Promise<{ storageStatePath: string; token: string }> {
    const existingLock = activeAuthLocks.get(role);
    if (existingLock) {
        return existingLock;
    }

    const authPromise = (async () => {
        const resolvedBaseURL = resolveBaseURL(options?.baseURL);
        const sessionFile = getRoleStorageStatePath(role);
        const tokenFile = getRoleTokenPath(role);
        const minRemainingSeconds = options?.minRemainingSeconds ?? 60;

        const cacheKey = `${role}:${resolvedBaseURL}`;

        // 1. Check if session file exists on disk
        if (fs.existsSync(sessionFile)) {
            // Fast path: if token file exists and token is valid locally, reuse without network calls
            // ONLY if it's a stateless Bearer token OR its server-side JSESSIONID was already verified in this process
            if (fs.existsSync(tokenFile)) {
                try {
                    const cachedToken = fs.readFileSync(tokenFile, 'utf-8').trim();
                    const isCookieBasedSession = !shouldSendBearerHeader(cachedToken);
                    const canSkipNetworkCheck =
                        !isCookieBasedSession || verifiedSessionTokens.get(cacheKey) === cachedToken;

                    if (canSkipNetworkCheck && isTokenValid(cachedToken, minRemainingSeconds)) {
                        // Validate that session file is well-formed JSON before fast path return
                        JSON.parse(fs.readFileSync(sessionFile, 'utf-8'));
                        ensureLocalStorageInStorageState(sessionFile, role, resolvedBaseURL);
                        return { storageStatePath: sessionFile, token: cachedToken };
                    }
                } catch {
                    // Fall through to network validation on read or JSON parse error
                }
            }

            try {
                // Validate session via /authToken using storageState cookies
                const tempContext = await browser.newContext({
                    baseURL: resolvedBaseURL,
                    storageState: sessionFile,
                });
                try {
                    const validation = await validateSessionWithAuthToken(
                        tempContext.request,
                        'authToken',
                        minRemainingSeconds
                    );
                    if (validation.valid && validation.token) {
                        // Ensure localStorage entries exist in the reused storage state file
                        ensureLocalStorageInStorageState(sessionFile, role, resolvedBaseURL);
                        // Persist verified token file
                        fs.mkdirSync(getAuthDir(), { recursive: true });
                        fs.writeFileSync(tokenFile, validation.token, 'utf-8');
                        verifiedSessionTokens.set(cacheKey, validation.token);
                        return { storageStatePath: sessionFile, token: validation.token };
                    }
                } finally {
                    await tempContext.close().catch(() => {});
                }
            } catch (err) {
                console.warn(`[Auth] Existing session for ${role} failed validation, re-authenticating.`, err);
            }

            // Existing session was invalid or expired; remove stale session artifacts
            verifiedSessionTokens.delete(role);
            try {
                fs.unlinkSync(sessionFile);
            } catch {}
            try {
                fs.unlinkSync(tokenFile);
            } catch {}
        }

        // 2. Perform on-demand login
        return await loginAndSaveSession(browser, role, { baseURL: resolvedBaseURL });
    })();

    activeAuthLocks.set(role, authPromise);
    try {
        return await authPromise;
    } finally {
        activeAuthLocks.delete(role);
    }
}

/**
 * Performs interactive login and saves storage state and token.
 */
async function loginAndSaveSession(
    browser: Browser,
    role: Role,
    options?: { baseURL?: string }
): Promise<{ storageStatePath: string; token: string }> {
    if (!hasCredentials(role)) {
        throw new Error(
            `[Auth] Missing credentials for role "${role}".\n` +
            `Please configure E2E_${role.replace(/^COM_/, '')}_USER and E2E_${role.replace(/^COM_/, '')}_PASS in your .env file or environment.`
        );
    }

    const resolvedBaseURL = resolveBaseURL(options?.baseURL);
    const creds = getCredentials(role);
    const sessionFile = getRoleStorageStatePath(role);
    const tokenFile = getRoleTokenPath(role);

    console.log(`[Auth] Performing on-demand adaptive login for role: ${role}`);
    const context = await browser.newContext({
        baseURL: resolvedBaseURL,
    });
    const page = await context.newPage();

    try {
        // 1. Navigate to application baseURL (e.g. /comandaback/)
        try {
            await page.goto('.');
        } catch (gotoErr: any) {
            throw new Error(
                `[Auth] Failed to reach application at baseURL (${resolvedBaseURL}): ${gotoErr?.message || gotoErr}.\n` +
                `Ensure that the COMANDA server is running or configure E2E_BASE_URL properly in .env.`
            );
        }

        // 2. Perform login (adaptive Keycloak or Soffid)
        await performAdaptiveLogin(page, creds);

        // 3. Wait for redirect back into the application
        await page.waitForURL((url) => !url.href.includes('/protocol/') && !url.href.includes('login'), {
            timeout: 25_000,
        });
        await page.waitForLoadState('domcontentloaded').catch(() => {});

        // 4. Inject preferred localStorage settings so React starts with desired role and language
        await page.evaluate((targetRole) => {
            window.localStorage.setItem('comanda_userRole', targetRole);
            window.localStorage.setItem('i18nextLng', 'ca');
        }, role);

        // 5. Query /authToken endpoint to obtain the live token
        let token: string | null = null;
        try {
            const tokenRes = await context.request.get('authToken', { timeout: 10_000 });
            if (tokenRes.ok()) {
                const tokenBody = await tokenRes.text();
                token = extractTokenFromAuthResponse(tokenBody);
            }
        } catch (e) {
            console.warn(`[Auth] Notice: Could not retrieve /authToken after login for ${role}:`, e);
        }

        // Fallback: evaluate window if token was exposed in window context
        if (!token) {
            token = await page.evaluate(() => {
                return (
                    (window as any).__AUTH_TOKEN__ ||
                    (window as any).keycloak?.token ||
                    sessionStorage.getItem('token') ||
                    localStorage.getItem('token') ||
                    null
                );
            });
        }

        if (!token || !isTokenValid(token, 0)) {
            throw new Error(
                `[Auth] Login completed for role "${role}", but /authToken did not yield a valid JWT token.\n` +
                `Response may have been empty or token expired. Please verify user credentials and server health.`
            );
        }

        // 6. Ensure .auth directory exists and save session state
        fs.mkdirSync(getAuthDir(), { recursive: true });
        await context.storageState({ path: sessionFile });
        ensureLocalStorageInStorageState(sessionFile, role, resolvedBaseURL);
        console.log(`[Auth] ✓ Saved session storage state for ${role} to: ${sessionFile}`);

        fs.writeFileSync(tokenFile, token, 'utf-8');
        const cacheKey = `${role}:${resolvedBaseURL}`;
        verifiedSessionTokens.set(cacheKey, token);
        console.log(`[Auth] ✓ Saved auth token for ${role} to: ${tokenFile}`);

        return { storageStatePath: sessionFile, token };
    } finally {
        await context.close().catch(() => {});
    }
}

/**
 * Retrieves a live auth token for a given role.
 * Validates existing token or performs on-demand authentication.
 */
export async function getAuthTokenForRole(
    browser: Browser,
    role: Role,
    options?: { baseURL?: string; minRemainingSeconds?: number }
): Promise<string> {
    const { token } = await ensureAuthenticatedRole(browser, role, options);
    return token;
}

/**
 * Creates an authenticated Playwright APIRequestContext for hybrid testing.
 * Includes session cookies (from storageState), `X-App-Role`, and conditionally `Authorization: Bearer`
 * only when the token is an OAuth2 Access Token (omitting it for JBoss OIDC ID Tokens).
 */
export async function createAuthenticatedRequestContext(
    playwright: PlaywrightInstance,
    browser: Browser,
    role: Role,
    options?: { baseURL?: string }
): Promise<APIRequestContext> {
    const resolvedBaseURL = resolveBaseURL(options?.baseURL);
    const { storageStatePath, token } = await ensureAuthenticatedRole(browser, role, {
        baseURL: resolvedBaseURL,
    });
    return await playwright.request.newContext({
        baseURL: resolvedBaseURL,
        storageState: storageStatePath,
        extraHTTPHeaders: buildAuthenticatedHeaders(role, token),
    });
}
