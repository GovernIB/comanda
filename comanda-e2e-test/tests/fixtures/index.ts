import { test as base, Page, BrowserContext, APIRequestContext } from '@playwright/test';
import fs from 'fs';
import {
    Role,
    ensureAuthenticatedRole,
    getRoleStorageStatePath,
    getAuthTokenForRole,
    createAuthenticatedRequestContext,
    validateSessionWithAuthToken,
    extractTokenFromAuthResponse,
    parseJwtPayload,
    isTokenValid,
    shouldSendBearerHeader,
    buildAuthenticatedHeaders,
    resolveBaseURL,
    AUTH_DIR,
    ROLES,
    getAuthDir,
    clearVerifiedSessionTokens,
    getRoleTokenPath,
    ensureLocalStorageInStorageState,
} from '../auth/session';
import { hasCredentials } from '../auth/credentials';

export interface ComandaRoleFixtures {
    /** Page pre-authenticated on demand with COM_ADMIN role */
    adminPage: Page;
    /** BrowserContext pre-authenticated on demand with COM_ADMIN role */
    adminContext: BrowserContext;
    /** Authenticated APIRequestContext for COM_ADMIN with session cookies and Bearer token */
    adminRequest: APIRequestContext;
    /** Live Bearer token string for COM_ADMIN */
    adminToken: string;

    /** Page pre-authenticated on demand with COM_CONSULTA role */
    consultaPage: Page;
    /** BrowserContext pre-authenticated on demand with COM_CONSULTA role */
    consultaContext: BrowserContext;
    /** Authenticated APIRequestContext for COM_CONSULTA with session cookies and Bearer token */
    consultaRequest: APIRequestContext;
    /** Live Bearer token string for COM_CONSULTA */
    consultaToken: string;

    /** Page pre-authenticated on demand with COM_USER role */
    userPage: Page;
    /** BrowserContext pre-authenticated on demand with COM_USER role */
    userContext: BrowserContext;
    /** Authenticated APIRequestContext for COM_USER with session cookies and Bearer token */
    userRequest: APIRequestContext;
    /** Live Bearer token string for COM_USER */
    userToken: string;
}

/**
 * Safely resolves authentication for a role within a fixture.
 * If credentials are missing and no valid session exists (or existing session is expired), skips cleanly.
 */
async function resolveRoleAuth(
    browser: any,
    role: Role,
    baseURL: string | undefined,
    testInfo: any
): Promise<{ storageStatePath: string; token: string } | null> {
    if (!hasCredentials(role) && !fs.existsSync(getRoleStorageStatePath(role))) {
        testInfo.skip(
            true,
            `[Auth] Missing credentials for ${role}. Set E2E_${role.replace(/^COM_/, '')}_USER/E2E_${role.replace(/^COM_/, '')}_PASS in your .env file or environment.`
        );
        return null;
    }

    try {
        return await ensureAuthenticatedRole(browser, role, { baseURL });
    } catch (err: any) {
        if (!hasCredentials(role)) {
            testInfo.skip(
                true,
                `[Auth] Session for ${role} could not be validated and no credentials are configured to re-authenticate: ${err?.message || err}`
            );
            return null;
        }
        throw err;
    }
}

interface ManagedRoleContext {
    context: BrowserContext;
    pagesWithVideo: Page[];
}

/**
 * Creates an authenticated browser context for a role, properly configuring
 * viewport, locale, and video recording.
 */
async function createRoleBrowserContext(
    browser: any,
    role: Role,
    baseURL: string | undefined,
    testInfo: any
): Promise<ManagedRoleContext | null> {
    const auth = await resolveRoleAuth(browser, role, baseURL, testInfo);
    if (!auth) {
        return null;
    }

    const videoConfig = testInfo?.project?.use?.video ?? process.env.RECORD_VIDEO ?? 'retain-on-failure';
    const isVideoEnabled = videoConfig === 'on' || videoConfig === 'retain-on-failure';
    const videoDir = testInfo?.outputDir;

    const context = await browser.newContext({
        storageState: auth.storageStatePath,
        baseURL: resolveBaseURL(baseURL),
        viewport: testInfo?.project?.use?.viewport ?? { width: 1920, height: 1080 },
        locale: testInfo?.project?.use?.locale ?? 'ca-ES',
        ...(isVideoEnabled && videoDir ? { recordVideo: { dir: videoDir } } : {}),
    });

    const pagesWithVideo: Page[] = [];
    if (isVideoEnabled) {
        context.on('page', (page: Page) => pagesWithVideo.push(page));
    }

    return { context, pagesWithVideo };
}

/**
 * Closes the browser context and finalizes video recording.
 */
async function closeRoleBrowserContext(
    managed: ManagedRoleContext,
    testInfo: any,
    rolePrefix: string
): Promise<void> {
    const { context, pagesWithVideo } = managed;
    const videoConfig = testInfo?.project?.use?.video ?? process.env.RECORD_VIDEO ?? 'retain-on-failure';
    const videos = pagesWithVideo.map((p) => p.video()).filter((v): v is NonNullable<typeof v> => !!v);

    await context.close().catch(() => {});

    const isFailed = testInfo && testInfo.status !== testInfo.expectedStatus;
    const shouldKeep = videoConfig === 'on' || (videoConfig === 'retain-on-failure' && isFailed);

    for (let i = 0; i < videos.length; i++) {
        const video = videos[i];
        try {
            if (shouldKeep) {
                const videoPath = await video.path();
                const attachmentName = videos.length > 1 ? `${rolePrefix}-video-${i + 1}` : `${rolePrefix}-video`;
                testInfo?.attachments?.push({
                    name: attachmentName,
                    path: videoPath,
                    contentType: 'video/webm',
                });
            } else {
                await video.delete().catch(() => {});
            }
        } catch {
            // Ignore if video was not finalized
        }
    }
}

export const test = base.extend<ComandaRoleFixtures>({
    // --- COM_ADMIN Fixtures ---
    adminContext: async ({ browser, baseURL }, use, testInfo) => {
        const managed = await createRoleBrowserContext(browser, 'COM_ADMIN', baseURL, testInfo);
        if (!managed) {
            await use(null as any);
            return;
        }

        await use(managed.context);
        await closeRoleBrowserContext(managed, testInfo, 'admin');
    },

    adminPage: async ({ adminContext }, use) => {
        if (!adminContext) {
            await use(null as any);
            return;
        }
        const page = await adminContext.newPage();
        await use(page);
        await page.close().catch(() => {});
    },

    adminRequest: async ({ playwright, browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_ADMIN', baseURL, testInfo);
        if (!auth) {
            await use(null as any);
            return;
        }

        const requestContext = await playwright.request.newContext({
            baseURL: resolveBaseURL(baseURL),
            storageState: auth.storageStatePath,
            extraHTTPHeaders: buildAuthenticatedHeaders('COM_ADMIN', auth.token),
        });
        await use(requestContext);
        await requestContext.dispose().catch(() => {});
    },

    adminToken: async ({ browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_ADMIN', baseURL, testInfo);
        if (!auth) {
            await use('');
            return;
        }

        await use(auth.token);
    },

    // --- COM_CONSULTA Fixtures ---
    consultaContext: async ({ browser, baseURL }, use, testInfo) => {
        const managed = await createRoleBrowserContext(browser, 'COM_CONSULTA', baseURL, testInfo);
        if (!managed) {
            await use(null as any);
            return;
        }

        await use(managed.context);
        await closeRoleBrowserContext(managed, testInfo, 'consulta');
    },

    consultaPage: async ({ consultaContext }, use) => {
        if (!consultaContext) {
            await use(null as any);
            return;
        }
        const page = await consultaContext.newPage();
        await use(page);
        await page.close().catch(() => {});
    },

    consultaRequest: async ({ playwright, browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_CONSULTA', baseURL, testInfo);
        if (!auth) {
            await use(null as any);
            return;
        }

        const requestContext = await playwright.request.newContext({
            baseURL: resolveBaseURL(baseURL),
            storageState: auth.storageStatePath,
            extraHTTPHeaders: buildAuthenticatedHeaders('COM_CONSULTA', auth.token),
        });
        await use(requestContext);
        await requestContext.dispose().catch(() => {});
    },

    consultaToken: async ({ browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_CONSULTA', baseURL, testInfo);
        if (!auth) {
            await use('');
            return;
        }

        await use(auth.token);
    },

    // --- COM_USER Fixtures ---
    userContext: async ({ browser, baseURL }, use, testInfo) => {
        const managed = await createRoleBrowserContext(browser, 'COM_USER', baseURL, testInfo);
        if (!managed) {
            await use(null as any);
            return;
        }

        await use(managed.context);
        await closeRoleBrowserContext(managed, testInfo, 'user');
    },

    userPage: async ({ userContext }, use) => {
        if (!userContext) {
            await use(null as any);
            return;
        }
        const page = await userContext.newPage();
        await use(page);
        await page.close().catch(() => {});
    },

    userRequest: async ({ playwright, browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_USER', baseURL, testInfo);
        if (!auth) {
            await use(null as any);
            return;
        }

        const requestContext = await playwright.request.newContext({
            baseURL: resolveBaseURL(baseURL),
            storageState: auth.storageStatePath,
            extraHTTPHeaders: buildAuthenticatedHeaders('COM_USER', auth.token),
        });
        await use(requestContext);
        await requestContext.dispose().catch(() => {});
    },

    userToken: async ({ browser, baseURL }, use, testInfo) => {
        const auth = await resolveRoleAuth(browser, 'COM_USER', baseURL, testInfo);
        if (!auth) {
            await use('');
            return;
        }

        await use(auth.token);
    },
});

export { expect } from '@playwright/test';
export {
    Role,
    ROLES,
    AUTH_DIR,
    getAuthDir,
    clearVerifiedSessionTokens,
    getRoleStorageStatePath,
    getRoleTokenPath,
    ensureAuthenticatedRole,
    getAuthTokenForRole,
    createAuthenticatedRequestContext,
    validateSessionWithAuthToken,
    extractTokenFromAuthResponse,
    parseJwtPayload,
    isTokenValid,
    shouldSendBearerHeader,
    buildAuthenticatedHeaders,
    resolveBaseURL,
    ensureLocalStorageInStorageState,
};
