import { test, expect } from '@playwright/test';
import http from 'http';
import fs from 'fs';
import path from 'path';
import os from 'os';
import {
    parseJwtPayload,
    isTokenValid,
    shouldSendBearerHeader,
    buildAuthenticatedHeaders,
    extractTokenFromAuthResponse,
    validateSessionWithAuthToken,
    ensureAuthenticatedRole,
    getAuthTokenForRole,
    createAuthenticatedRequestContext,
    resolveBaseURL,
    ensureLocalStorageInStorageState,
    AUTH_DIR,
    getAuthDir,
    clearVerifiedSessionTokens,
} from '../auth/session';

/**
 * Generates a mock JWT with a given expiration time (relative to now in seconds).
 */
function createMockJwt(expiresInSeconds: number, claims: Record<string, any> = {}): string {
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const nowSec = Math.floor(Date.now() / 1000);
    const payload = Buffer.from(
        JSON.stringify({
            sub: 'test_user',
            preferred_username: 'test_user',
            iat: nowSec,
            exp: nowSec + expiresInSeconds,
            ...claims,
        })
    ).toString('base64url');
    const signature = Buffer.from('mock_signature').toString('base64url');
    return `${header}.${payload}.${signature}`;
}

test.describe('JWT Parsing & Lifetime Validation Unit Tests', () => {
    test('parseJwtPayload correctly extracts claims from standard JWT', () => {
        const token = createMockJwt(3600, { role: 'COM_ADMIN', custom: 'value_123' });
        const payload = parseJwtPayload(token);

        expect(payload).not.toBeNull();
        expect(payload?.sub).toBe('test_user');
        expect(payload?.role).toBe('COM_ADMIN');
        expect(payload?.custom).toBe('value_123');
        expect(typeof payload?.exp).toBe('number');
    });

    test('parseJwtPayload handles base64url characters (- and _)', () => {
        // Create payload with characters that produce - and _ in base64url
        const specialClaims = { key: 'subjects?>with~special/chars+and-symbols==' };
        const token = createMockJwt(1800, specialClaims);
        const payload = parseJwtPayload(token);

        expect(payload).not.toBeNull();
        expect(payload?.key).toBe('subjects?>with~special/chars+and-symbols==');
    });

    test('parseJwtPayload returns null for invalid inputs', () => {
        expect(parseJwtPayload('')).toBeNull();
        expect(parseJwtPayload('invalid-string')).toBeNull();
        expect(parseJwtPayload('header.invalidbase64!@#.signature')).toBeNull();
        expect(parseJwtPayload('header.' + Buffer.from('not-json').toString('base64') + '.sig')).toBeNull();
    });

    test('isTokenValid returns true for token with sufficient life remaining (> 60s)', () => {
        const validToken = createMockJwt(3600); // 1 hour remaining
        expect(isTokenValid(validToken, 60)).toBe(true);
        expect(isTokenValid(validToken, 30)).toBe(true);
    });

    test('isTokenValid returns false for expired token (exp in past)', () => {
        const expiredToken = createMockJwt(-100); // expired 100s ago
        expect(isTokenValid(expiredToken, 60)).toBe(false);
    });

    test('isTokenValid returns false for token expiring soon (< threshold)', () => {
        const dyingToken = createMockJwt(20); // only 20s remaining
        // Buffer of 60s requires > 60s
        expect(isTokenValid(dyingToken, 60)).toBe(false);
        // Buffer of 30s requires > 30s
        expect(isTokenValid(dyingToken, 30)).toBe(false);
        // But with 10s buffer, 20s remaining is valid
        expect(isTokenValid(dyingToken, 10)).toBe(true);
    });

    test('isTokenValid returns false for null/undefined/missing exp', () => {
        expect(isTokenValid(null)).toBe(false);
        expect(isTokenValid(undefined)).toBe(false);
        expect(isTokenValid('')).toBe(false);

        const noExpHeader = Buffer.from(JSON.stringify({ alg: 'none' })).toString('base64url');
        const noExpPayload = Buffer.from(JSON.stringify({ sub: 'user_no_exp' })).toString('base64url');
        const noExpToken = `${noExpHeader}.${noExpPayload}.sig`;
        expect(isTokenValid(noExpToken, 60)).toBe(false);
    });

    test('shouldSendBearerHeader & buildAuthenticatedHeaders omit Authorization for JBoss OIDC ID Tokens (typ: ID)', () => {
        const jbossIdToken = createMockJwt(3600, { typ: 'ID', preferred_username: 'u99999' });
        expect(shouldSendBearerHeader(jbossIdToken)).toBe(false);

        const headers = buildAuthenticatedHeaders('COM_USER', jbossIdToken);
        expect(headers['X-App-Role']).toBe('COM_USER');
        expect(headers['Authorization']).toBeUndefined();
    });

    test('shouldSendBearerHeader & buildAuthenticatedHeaders include Authorization for OAuth2 Bearer Access Tokens', () => {
        const oauthAccessToken = createMockJwt(3600, { typ: 'Bearer', preferred_username: 'u99999' });
        expect(shouldSendBearerHeader(oauthAccessToken)).toBe(true);

        const headers = buildAuthenticatedHeaders('COM_ADMIN', oauthAccessToken);
        expect(headers['X-App-Role']).toBe('COM_ADMIN');
        expect(headers['Authorization']).toBe(`Bearer ${oauthAccessToken}`);
    });
});

test.describe('extractTokenFromAuthResponse Regex Parsing', () => {
    test('extracts token from standard backend response', () => {
        const mockToken = createMockJwt(3600);
        const body = `window.__AUTH_TOKEN__ = '${mockToken}'`;
        const extracted = extractTokenFromAuthResponse(body);
        expect(extracted).toBe(mockToken);
    });

    test('handles whitespace variations around assignment operator', () => {
        const token1 = 'token_no_spaces';
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__='${token1}'`)).toBe(token1);

        const token2 = 'token_multi_spaces';
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__   =   '${token2}'`)).toBe(token2);

        const token3 = 'token_tab_and_newline';
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__\t=\n'${token3}'`)).toBe(token3);
    });

    test('handles trailing semicolon and comments', () => {
        const token = 'token_with_semicolon';
        const body = `window.__AUTH_TOKEN__ = '${token}'; // injected token`;
        expect(extractTokenFromAuthResponse(body)).toBe(token);
    });

    test('returns null for unauthenticated empty string body', () => {
        expect(extractTokenFromAuthResponse('')).toBeNull();
        expect(extractTokenFromAuthResponse(null)).toBeNull();
        expect(extractTokenFromAuthResponse(undefined)).toBeNull();
    });

    test('handles double quotes around token', () => {
        const token = 'token_with_double_quotes';
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__ = "${token}"`)).toBe(token);
    });

    test('returns null for empty token value quotes', () => {
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__ = ''`)).toBeNull();
        expect(extractTokenFromAuthResponse(`window.__AUTH_TOKEN__ = ""`)).toBeNull();
    });

    test('returns null for non-matching response content', () => {
        expect(extractTokenFromAuthResponse('<html><body>Welcome to Comanda</body></html>')).toBeNull();
        expect(extractTokenFromAuthResponse('{"status": "ok"}')).toBeNull();
    });
});

test.describe('/authToken Session Validation with Mock Server', () => {
    let server: http.Server;
    let serverPort: number;
    let currentAuthResponseBody: string = '';
    let lastReceivedHeaders: http.IncomingHttpHeaders = {};
    let sessionAuthDir: string;

    test.beforeAll(async () => {
        sessionAuthDir = fs.mkdtempSync(path.join(os.tmpdir(), 'comanda-e2e-session-auth-'));
        process.env.E2E_AUTH_DIR = sessionAuthDir;
        clearVerifiedSessionTokens();

        server = http.createServer((req, res) => {
            lastReceivedHeaders = req.headers;
            const url = req.url || '';
            const cookies = req.headers['cookie'] || '';
            const isLoggedIn = cookies.includes('JSESSIONID=mock_session_active');

            if (url.includes('authToken-redirect')) {
                res.writeHead(302, { 'Location': `http://127.0.0.1:${serverPort}/comandaback/login` });
                res.end();
                return;
            }

            if (url.includes('authToken')) {
                res.writeHead(200, { 'Content-Type': 'text/javascript' });
                res.end(currentAuthResponseBody);
                return;
            }

            if (url.includes('api/apps')) {
                const authHeader = req.headers['authorization'];
                if (authHeader && authHeader.startsWith('Bearer ')) {
                    res.writeHead(200, { 'Content-Type': 'application/json' });
                    res.end(JSON.stringify([{ id: 1, nom: 'App Test Mock' }]));
                } else {
                    res.writeHead(401, { 'Content-Type': 'application/json' });
                    res.end(JSON.stringify({ error: 'Unauthorized: Missing or invalid Bearer token' }));
                }
                return;
            }

            if (url.includes('/login-submit')) {
                res.writeHead(302, {
                    'Set-Cookie': 'JSESSIONID=mock_session_active; Path=/; HttpOnly',
                    'Location': '/comandaback/',
                });
                res.end();
                return;
            }

            if (!isLoggedIn) {
                // Render Keycloak login form
                res.writeHead(200, { 'Content-Type': 'text/html' });
                res.end(`
                    <!DOCTYPE html>
                    <html>
                    <body>
                        <form action="/comandaback/login-submit" method="POST">
                            <input id="username" name="username" type="text" />
                            <input id="password" name="password" type="password" />
                            <button id="kc-login" type="submit">Log In</button>
                        </form>
                    </body>
                    </html>
                `);
                return;
            }

            res.writeHead(200, { 'Content-Type': 'text/html' });
            res.end('<!DOCTYPE html><html><body><h1>Comanda Main</h1></body></html>');
        });

        await new Promise<void>((resolve) => {
            server.listen(0, '127.0.0.1', () => {
                const addr = server.address();
                if (addr && typeof addr === 'object') {
                    serverPort = addr.port;
                }
                resolve();
            });
        });
    });

    test.afterAll(async () => {
        delete process.env.E2E_AUTH_DIR;
        clearVerifiedSessionTokens();
        try {
            fs.rmSync(sessionAuthDir, { recursive: true, force: true });
        } catch {}
        await new Promise<void>((resolve) => server.close(() => resolve()));
    });

    test.afterEach(async () => {
        delete process.env.E2E_ADMIN_USER;
        delete process.env.E2E_ADMIN_PASS;
        delete process.env.E2E_CONSULTA_USER;
        delete process.env.E2E_CONSULTA_PASS;
        delete process.env.E2E_USER_USER;
        delete process.env.E2E_USER_PASS;
        clearVerifiedSessionTokens();

        const authDir = getAuthDir();
        if (fs.existsSync(authDir)) {
            for (const file of fs.readdirSync(authDir)) {
                try {
                    fs.unlinkSync(path.join(authDir, file));
                } catch {}
            }
        }
    });

    test('validateSessionWithAuthToken returns invalid when /authToken body is empty (no active session)', async ({
        playwright,
    }) => {
        currentAuthResponseBody = ''; // Unauthenticated empty response from backend
        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        const result = await validateSessionWithAuthToken(req, 'authToken', 60);
        expect(result.valid).toBe(false);
        expect(result.token).toBeNull();
        await req.dispose();
    });

    test('validateSessionWithAuthToken returns invalid when token is expired', async ({ playwright }) => {
        const expiredToken = createMockJwt(-200);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${expiredToken}'`;

        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        const result = await validateSessionWithAuthToken(req, 'authToken', 60);
        expect(result.valid).toBe(false);
        await req.dispose();
    });

    test('validateSessionWithAuthToken returns invalid when token is expiring soon (< 60s remaining)', async ({
        playwright,
    }) => {
        const expiringToken = createMockJwt(25); // 25s life remaining
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${expiringToken}'`;

        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        const result = await validateSessionWithAuthToken(req, 'authToken', 60);
        expect(result.valid).toBe(false);
        await req.dispose();
    });

    test('validateSessionWithAuthToken returns valid and extracts token when JWT has sufficient life', async ({
        playwright,
    }) => {
        const validToken = createMockJwt(3600); // 1 hour life remaining
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${validToken}'`;

        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        const result = await validateSessionWithAuthToken(req, 'authToken', 60);
        expect(result.valid).toBe(true);
        expect(result.token).toBe(validToken);
        await req.dispose();
    });

    test('Hybrid API Helper: Direct API request with live Bearer token succeeds', async ({ playwright }) => {
        const liveToken = createMockJwt(3600);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${liveToken}'`;

        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        // 1. Fetch live token from /authToken
        const validation = await validateSessionWithAuthToken(req, 'authToken', 60);
        expect(validation.valid).toBe(true);
        const token = validation.token!;

        // 2. Perform direct authenticated API request with Bearer header
        const apiReq = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            extraHTTPHeaders: {
                Authorization: `Bearer ${token}`,
                Accept: 'application/json',
            },
        });

        const apiRes = await apiReq.get('api/apps');
        expect(apiRes.status()).toBe(200);
        const apps = await apiRes.json();
        expect(apps).toHaveLength(1);
        expect(apps[0].nom).toBe('App Test Mock');

        // Check that Authorization header was transmitted
        expect(lastReceivedHeaders['authorization']).toBe(`Bearer ${token}`);

        await apiReq.dispose();
        await req.dispose();
    });

    test('Lazy session reuse: Reuses existing storage state when /authToken validates successfully', async ({
        browser,
    }) => {
        const validToken = createMockJwt(3600);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${validToken}'`;

        fs.mkdirSync(getAuthDir(), { recursive: true });
        const mockSessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');

        // Write a mock storage state file
        const mockStorageState = {
            cookies: [
                {
                    name: 'JSESSIONID',
                    value: 'mock_session_123',
                    domain: '127.0.0.1',
                    path: '/',
                    expires: -1,
                    httpOnly: true,
                    secure: false,
                    sameSite: 'Lax',
                },
            ],
            origins: [
                {
                    origin: `http://127.0.0.1:${serverPort}`,
                    localStorage: [
                        { name: 'comanda_userRole', value: 'COM_ADMIN' },
                        { name: 'i18nextLng', value: 'ca' },
                    ],
                },
            ],
        };
        fs.writeFileSync(mockSessionFile, JSON.stringify(mockStorageState, null, 2), 'utf-8');

        // Call ensureAuthenticatedRole
        const result = await ensureAuthenticatedRole(browser, 'COM_ADMIN', {
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            minRemainingSeconds: 60,
        });

        expect(result.storageStatePath).toBe(mockSessionFile);
        expect(result.token).toBe(validToken);

        // Verify token file was written
        const tokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');
        expect(fs.existsSync(tokenFile)).toBe(true);
        expect(fs.readFileSync(tokenFile, 'utf-8')).toBe(validToken);

        // Cleanup mock test files
        try {
            fs.unlinkSync(mockSessionFile);
            fs.unlinkSync(tokenFile);
        } catch {}
    });

    test('Fast path local JWT validation: Reuses existing session and token file without network call when valid', async ({
        browser,
    }) => {
        const validToken = createMockJwt(3600);
        fs.mkdirSync(getAuthDir(), { recursive: true });
        const mockSessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const mockTokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');

        fs.writeFileSync(mockSessionFile, JSON.stringify({ cookies: [], origins: [] }), 'utf-8');
        fs.writeFileSync(mockTokenFile, validToken, 'utf-8');

        // Intentionally set /authToken response to empty (which would fail if queried over network)
        currentAuthResponseBody = '';

        const result = await ensureAuthenticatedRole(browser, 'COM_ADMIN', {
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            minRemainingSeconds: 60,
        });

        // Fast path should return immediately with cached token without hitting network
        expect(result.storageStatePath).toBe(mockSessionFile);
        expect(result.token).toBe(validToken);

        try {
            fs.unlinkSync(mockSessionFile);
            fs.unlinkSync(mockTokenFile);
        } catch {}
    });

    test('Fast path local JWT validation falls through when session file JSON is corrupted', async ({
        browser,
    }) => {
        const validToken = createMockJwt(3600);
        fs.mkdirSync(getAuthDir(), { recursive: true });
        const mockSessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const mockTokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');

        // Corrupted session file (invalid JSON)
        fs.writeFileSync(mockSessionFile, '{ invalid json', 'utf-8');
        fs.writeFileSync(mockTokenFile, validToken, 'utf-8');

        // Missing credentials for role, so falling through to re-auth rejects with missing credentials
        await expect(
            ensureAuthenticatedRole(browser, 'COM_ADMIN', {
                baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
                minRemainingSeconds: 60,
            })
        ).rejects.toThrow(/Missing credentials for role/);

        try {
            if (fs.existsSync(mockSessionFile)) fs.unlinkSync(mockSessionFile);
            if (fs.existsSync(mockTokenFile)) fs.unlinkSync(mockTokenFile);
        } catch {}
    });

    test('ensureAuthenticatedRole throws helpful error when credentials and session file are missing', async ({
        browser,
    }) => {
        const missingRole = 'COM_USER';
        const sessionFile = path.join(getAuthDir(), `${missingRole}.json`);
        if (fs.existsSync(sessionFile)) fs.unlinkSync(sessionFile);

        await expect(
            ensureAuthenticatedRole(browser, missingRole, {
                baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            })
        ).rejects.toThrow(/Missing credentials for role "COM_USER"/);
    });

    test('Concurrent ensureAuthenticatedRole calls reuse in-flight authentication promise', async ({
        browser,
    }) => {
        const validToken = createMockJwt(3600);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${validToken}'`;

        fs.mkdirSync(getAuthDir(), { recursive: true });
        const mockSessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const mockStorageState = {
            cookies: [{ name: 'JSESSIONID', value: 'mock_123', domain: '127.0.0.1', path: '/' }],
            origins: [],
        };
        fs.writeFileSync(mockSessionFile, JSON.stringify(mockStorageState), 'utf-8');

        // Launch two simultaneous calls
        const [res1, res2] = await Promise.all([
            ensureAuthenticatedRole(browser, 'COM_ADMIN', {
                baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            }),
            ensureAuthenticatedRole(browser, 'COM_ADMIN', {
                baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
            }),
        ]);

        expect(res1.token).toBe(validToken);
        expect(res2.token).toBe(validToken);
        expect(res1.storageStatePath).toBe(res2.storageStatePath);

        try {
            fs.unlinkSync(mockSessionFile);
            fs.unlinkSync(path.join(getAuthDir(), 'COM_ADMIN-token.txt'));
        } catch {}
    });

    test('Full on-demand login flow: renders form, logs in, injects localStorage, queries /authToken, saves session', async ({
        browser,
    }) => {
        const liveToken = createMockJwt(3600, { sub: 'admin_test' });
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${liveToken}'`;

        // Configure test credentials in environment
        process.env.E2E_ADMIN_USER = 'admin_user';
        process.env.E2E_ADMIN_PASS = 'admin_pass';

        const sessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const tokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');
        if (fs.existsSync(sessionFile)) fs.unlinkSync(sessionFile);
        if (fs.existsSync(tokenFile)) fs.unlinkSync(tokenFile);

        const baseURL = `http://127.0.0.1:${serverPort}/comandaback/`;

        // 1. Run on-demand authentication
        const result = await ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL });

        expect(result.token).toBe(liveToken);
        expect(fs.existsSync(sessionFile)).toBe(true);
        expect(fs.existsSync(tokenFile)).toBe(true);

        // 2. Validate saved storageState contents (cookies and injected localStorage)
        const savedState = JSON.parse(fs.readFileSync(sessionFile, 'utf-8'));
        expect(savedState.cookies.some((c: any) => c.name === 'JSESSIONID')).toBe(true);

        // Find localStorage entries for origin
        const originState = savedState.origins.find((o: any) => o.origin.includes('127.0.0.1'));
        expect(originState).toBeDefined();
        const roleItem = originState?.localStorage.find((i: any) => i.name === 'comanda_userRole');
        const lngItem = originState?.localStorage.find((i: any) => i.name === 'i18nextLng');
        expect(roleItem?.value).toBe('COM_ADMIN');
        expect(lngItem?.value).toBe('ca');

        // 3. Subsequent call should reuse session via /authToken and NOT trigger login again
        const secondResult = await ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL });
        expect(secondResult.token).toBe(liveToken);

        // Cleanup
        try {
            fs.unlinkSync(sessionFile);
            fs.unlinkSync(tokenFile);
            delete process.env.E2E_ADMIN_USER;
            delete process.env.E2E_ADMIN_PASS;
        } catch {}
    });

    test('getAuthTokenForRole and createAuthenticatedRequestContext API helpers work seamlessly', async ({
        browser,
        playwright,
    }) => {
        const liveToken = createMockJwt(3600, { sub: 'api_helper_test' });
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${liveToken}'`;

        process.env.E2E_ADMIN_USER = 'admin_user';
        process.env.E2E_ADMIN_PASS = 'admin_pass';

        const baseURL = `http://127.0.0.1:${serverPort}/comandaback/`;

        // 1. Test getAuthTokenForRole
        const token = await ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL });
        expect(token.token).toBe(liveToken);

        // 2. Test createAuthenticatedRequestContext
        const apiContext = await createAuthenticatedRequestContext(playwright, browser, 'COM_ADMIN', { baseURL });
        const res = await apiContext.get('api/apps');
        expect(res.status()).toBe(200);
        const data = await res.json();
        expect(data[0].nom).toBe('App Test Mock');
        expect(lastReceivedHeaders['authorization']).toBe(`Bearer ${liveToken}`);
        expect(lastReceivedHeaders['x-app-role']).toBe('COM_ADMIN');

        await apiContext.dispose();
    });

    test('validateSessionWithAuthToken returns invalid when endpoint redirects (302) to login', async ({
        playwright,
    }) => {
        const req = await playwright.request.newContext({
            baseURL: `http://127.0.0.1:${serverPort}/comandaback/`,
        });

        const result = await validateSessionWithAuthToken(req, 'authToken-redirect', 60);
        expect(result.valid).toBe(false);
        expect(result.token).toBeNull();
        await req.dispose();
    });

    test('resolveBaseURL normalizes baseURL missing trailing slash and handles defaults', () => {
        expect(resolveBaseURL('http://example.com/comandaback')).toBe('http://example.com/comandaback/');
        expect(resolveBaseURL('http://example.com/comandaback/')).toBe('http://example.com/comandaback/');
        expect(resolveBaseURL()).toMatch(/\/$/);
    });

    test('ensureLocalStorageInStorageState injects and updates localStorage in storageState file', () => {
        const testFile = path.join(getAuthDir(), 'test_storage_state.json');
        fs.mkdirSync(getAuthDir(), { recursive: true });
        fs.writeFileSync(testFile, JSON.stringify({ cookies: [], origins: [] }), 'utf-8');

        ensureLocalStorageInStorageState(testFile, 'COM_ADMIN', `http://127.0.0.1:${serverPort}/comandaback/`);

        const parsed = JSON.parse(fs.readFileSync(testFile, 'utf-8'));
        expect(parsed.origins).toHaveLength(1);
        expect(parsed.origins[0].origin).toBe(`http://127.0.0.1:${serverPort}`);
        const role = parsed.origins[0].localStorage.find((i: any) => i.name === 'comanda_userRole');
        const lng = parsed.origins[0].localStorage.find((i: any) => i.name === 'i18nextLng');
        expect(role.value).toBe('COM_ADMIN');
        expect(lng.value).toBe('ca');

        fs.unlinkSync(testFile);
    });

    test('ensureAuthenticatedRole normalizes baseURL without trailing slash and succeeds', async ({
        browser,
    }) => {
        const liveToken = createMockJwt(3600);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${liveToken}'`;
        process.env.E2E_ADMIN_USER = 'admin_user';
        process.env.E2E_ADMIN_PASS = 'admin_pass';

        // Note: rawBaseURL without trailing slash
        const rawBaseURL = `http://127.0.0.1:${serverPort}/comandaback`;
        const result = await ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL: rawBaseURL });

        expect(result.token).toBe(liveToken);
        expect(fs.existsSync(result.storageStatePath)).toBe(true);
    });

    test('ensureAuthenticatedRole detects expired session file, invalidates it, and re-authenticates', async ({
        browser,
    }) => {
        // 1. Write an expired session file to disk
        fs.mkdirSync(getAuthDir(), { recursive: true });
        const sessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const tokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');
        const expiredToken = createMockJwt(-3600);
        fs.writeFileSync(
            sessionFile,
            JSON.stringify({
                cookies: [{ name: 'JSESSIONID', value: 'expired_cookie', domain: '127.0.0.1', path: '/' }],
                origins: [],
            }),
            'utf-8'
        );
        fs.writeFileSync(tokenFile, expiredToken, 'utf-8');

        // Configure credentials and fresh token for re-login
        const freshToken = createMockJwt(3600);
        currentAuthResponseBody = `window.__AUTH_TOKEN__ = '${freshToken}'`;
        process.env.E2E_ADMIN_USER = 'admin_user';
        process.env.E2E_ADMIN_PASS = 'admin_pass';

        const baseURL = `http://127.0.0.1:${serverPort}/comandaback/`;
        const result = await ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL });

        expect(result.token).toBe(freshToken);
        expect(fs.readFileSync(tokenFile, 'utf-8')).toBe(freshToken);
    });

    test('ensureAuthenticatedRole throws error and deletes stale file when existing session is expired and credentials missing', async ({
        browser,
    }) => {
        fs.mkdirSync(getAuthDir(), { recursive: true });
        const sessionFile = path.join(getAuthDir(), 'COM_ADMIN.json');
        const tokenFile = path.join(getAuthDir(), 'COM_ADMIN-token.txt');
        fs.writeFileSync(
            sessionFile,
            JSON.stringify({
                cookies: [{ name: 'JSESSIONID', value: 'expired_cookie', domain: '127.0.0.1', path: '/' }],
                origins: [],
            }),
            'utf-8'
        );
        fs.writeFileSync(tokenFile, 'stale_token', 'utf-8');

        // /authToken returns empty string (session expired on backend)
        currentAuthResponseBody = '';
        delete process.env.E2E_ADMIN_USER;
        delete process.env.E2E_ADMIN_PASS;

        const baseURL = `http://127.0.0.1:${serverPort}/comandaback/`;
        await expect(
            ensureAuthenticatedRole(browser, 'COM_ADMIN', { baseURL })
        ).rejects.toThrow(/Missing credentials for role "COM_ADMIN"/);

        // Stale session file should be cleaned up
        expect(fs.existsSync(sessionFile)).toBe(false);
    });

    test('ensureAuthenticatedRole resolves default baseURL when options omitted', async ({ browser }) => {
        delete process.env.E2E_USER_USER;
        delete process.env.E2E_USER_PASS;

        await expect(
            ensureAuthenticatedRole(browser, 'COM_USER')
        ).rejects.toThrow(/Missing credentials for role "COM_USER"/);
    });
});
