import {
    test as baseTest,
    expect,
    Role,
    AUTH_DIR,
    getAuthDir,
    clearVerifiedSessionTokens,
} from '../fixtures';
import http from 'http';
import fs from 'fs';
import path from 'path';
import os from 'os';

let serverPort: number;

const test = baseTest.extend({
    baseURL: async ({}, use) => {
        await use(`http://127.0.0.1:${serverPort}/comandaback/`);
    },
});

function createMockJwt(expiresInSeconds: number, claims: Record<string, any> = {}): string {
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const nowSec = Math.floor(Date.now() / 1000);
    const payload = Buffer.from(
        JSON.stringify({
            sub: 'fixture_admin',
            preferred_username: 'fixture_admin',
            iat: nowSec,
            exp: nowSec + expiresInSeconds,
            ...claims,
        })
    ).toString('base64url');
    const signature = Buffer.from('mock_signature').toString('base64url');
    return `${header}.${payload}.${signature}`;
}

test.describe('Playwright Role Fixtures Verification with Mock Server', () => {
    let server: http.Server;
    let mockToken: string;
    let originalBaseUrl: string | undefined;
    let fixtureAuthDir: string;

    test.beforeAll(async () => {
        originalBaseUrl = process.env.E2E_BASE_URL;
        mockToken = createMockJwt(3600, { role: 'COM_ADMIN' });

        // Isolate auth directory for mock server fixture tests to prevent polluting or reading live .auth/
        fixtureAuthDir = fs.mkdtempSync(path.join(os.tmpdir(), 'comanda-e2e-fixtures-auth-'));
        process.env.E2E_AUTH_DIR = fixtureAuthDir;
        clearVerifiedSessionTokens();

        server = http.createServer((req, res) => {
            const url = req.url || '';
            const cookies = req.headers['cookie'] || '';
            const isLoggedIn = cookies.includes('JSESSIONID=mock_session_active');

            if (url.includes('authToken')) {
                res.writeHead(200, { 'Content-Type': 'text/javascript' });
                if (isLoggedIn) {
                    res.end(`window.__AUTH_TOKEN__ = '${mockToken}'`);
                } else {
                    res.end('window.__AUTH_TOKEN__ = ""');
                }
                return;
            }

            if (url.includes('api/apps')) {
                const authHeader = req.headers['authorization'];
                const roleHeader = req.headers['x-app-role'];
                if (authHeader && authHeader === `Bearer ${mockToken}`) {
                    res.writeHead(200, { 'Content-Type': 'application/json' });
                    res.end(JSON.stringify([{ id: 42, nom: 'Fixture App Test', roleHeader }]));
                } else {
                    res.writeHead(401, { 'Content-Type': 'application/json' });
                    res.end(JSON.stringify({ error: 'Unauthorized' }));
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
            res.end('<!DOCTYPE html><html><body><h1 id="app-title">Comanda App Area</h1></body></html>');
        });

        await new Promise<void>((resolve) => {
            server.listen(0, '127.0.0.1', () => {
                const addr = server.address();
                if (addr && typeof addr === 'object') {
                    serverPort = addr.port;
                    process.env.E2E_BASE_URL = `http://127.0.0.1:${serverPort}/comandaback/`;
                }
                resolve();
            });
        });
    });

    test.afterAll(async () => {
        if (originalBaseUrl) {
            process.env.E2E_BASE_URL = originalBaseUrl;
        } else {
            delete process.env.E2E_BASE_URL;
        }
        delete process.env.E2E_AUTH_DIR;
        clearVerifiedSessionTokens();
        try {
            fs.rmSync(fixtureAuthDir, { recursive: true, force: true });
        } catch {}
        await new Promise<void>((resolve) => server.close(() => resolve()));
    });

    test.describe('Active Authentication with configured credentials', () => {
        test.beforeEach(() => {
            process.env.E2E_ADMIN_USER = 'admin_user';
            process.env.E2E_ADMIN_PASS = 'admin_pass';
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

        test.afterEach(() => {
            delete process.env.E2E_ADMIN_USER;
            delete process.env.E2E_ADMIN_PASS;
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

        test('adminPage fixture performs on-demand login and injects localStorage', async ({
            adminPage,
        }) => {
            await adminPage.goto('app');
            const heading = adminPage.locator('#app-title');
            await expect(heading).toHaveText('Comanda App Area');

            // Verify injected localStorage items
            const role = await adminPage.evaluate(() => localStorage.getItem('comanda_userRole'));
            const lng = await adminPage.evaluate(() => localStorage.getItem('i18nextLng'));
            expect(role).toBe('COM_ADMIN');
            expect(lng).toBe('ca');
        });

        test('adminRequest and adminToken fixtures provide authenticated API access', async ({
            adminRequest,
            adminToken,
        }) => {
            expect(adminToken).toBe(mockToken);

            const res = await adminRequest.get('api/apps');
            expect(res.status()).toBe(200);
            const data = await res.json();
            expect(data[0].nom).toBe('Fixture App Test');
            expect(data[0].roleHeader).toBe('COM_ADMIN');
        });

        test('Hybrid UI + API fixture scenario runs concurrently without conflict', async ({
            adminPage,
            adminRequest,
            adminToken,
        }) => {
            expect(adminToken).toBe(mockToken);

            const apiRes = await adminRequest.get('api/apps');
            expect(apiRes.status()).toBe(200);

            await adminPage.goto('app');
            await expect(adminPage.locator('#app-title')).toBeVisible();
        });
    });

    test.describe('Graceful Skipping when credentials are not configured', () => {
        test.beforeEach(() => {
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

        test.afterEach(() => {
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

        test('adminPage skips cleanly without throwing when credentials missing', async ({
            adminPage,
        }) => {
            // Should be skipped by fixture, this line won't execute
            expect(adminPage).toBeNull();
        });

        test('consultaPage skips cleanly without throwing when credentials missing', async ({
            consultaPage,
        }) => {
            expect(consultaPage).toBeNull();
        });

        test('userPage and userRequest skip cleanly without throwing when credentials missing', async ({
            userPage,
            userRequest,
        }) => {
            expect(userPage).toBeNull();
            expect(userRequest).toBeNull();
        });
    });

    test.describe('Graceful Skipping with expired session file', () => {
        test.beforeEach(() => {
            delete process.env.E2E_ADMIN_USER;
            delete process.env.E2E_ADMIN_PASS;
            clearVerifiedSessionTokens();
            const authDir = getAuthDir();
            fs.mkdirSync(authDir, { recursive: true });
            const sessionFile = path.join(authDir, 'COM_ADMIN.json');
            fs.writeFileSync(
                sessionFile,
                JSON.stringify({
                    cookies: [{ name: 'JSESSIONID', value: 'stale_expired', domain: '127.0.0.1', path: '/' }],
                    origins: [],
                }),
                'utf-8'
            );
        });

        test.afterEach(() => {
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

        test('adminPage skips cleanly when session file exists on disk but is expired and no credentials', async ({
            adminPage,
        }) => {
            // Fixture must detect that session cannot be renewed because credentials are missing, and skip cleanly
            expect(adminPage).toBeNull();
        });
    });
});
