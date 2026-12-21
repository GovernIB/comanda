import { defineConfig, devices } from '@playwright/test';
import dotenv from 'dotenv';
import path from 'path';

// Load environment variables from .env file (if present)
dotenv.config({ path: path.resolve(__dirname, '.env') });

const rawBaseUrl = process.env.E2E_BASE_URL || 'http://localhost:8080/comandaback/';
const baseURL = rawBaseUrl.endsWith('/') ? rawBaseUrl : `${rawBaseUrl}/`;

const videoMode = (process.env.RECORD_VIDEO === 'on' || process.env.RECORD_VIDEO === 'true')
    ? 'on'
    : ((process.env.RECORD_VIDEO as 'off' | 'on' | 'retain-on-failure' | 'on-first-retry') || 'retain-on-failure');

// Configurable timeouts with generous defaults for slow development/staging servers
const expectTimeout = Number(process.env.E2E_EXPECT_TIMEOUT) || 20_000;
const testTimeout = Number(process.env.E2E_TEST_TIMEOUT) || 90_000;
const actionTimeout = Number(process.env.E2E_ACTION_TIMEOUT) || 20_000;
const navigationTimeout = Number(process.env.E2E_NAV_TIMEOUT) || 30_000;

export default defineConfig({
    testDir: './tests',
    timeout: testTimeout,
    expect: {
        timeout: expectTimeout,
    },
    fullyParallel: false, // Sequential execution to avoid state conflicts on shared staging environments
    workers: 1,
    retries: process.env.CI ? 1 : 0,

    reporter: [
        ['list'],
        ['html', { outputFolder: 'playwright-report', open: 'never' }],
    ],

    use: {
        baseURL,
        viewport: { width: 1920, height: 1080 },
        locale: 'ca-ES',
        screenshot: 'only-on-failure',
        video: videoMode,
        trace: 'retain-on-failure',
        actionTimeout,
        navigationTimeout,
    },

    projects: [
        // Main E2E test project with on-demand lazy authentication
        {
            name: 'e2e',
            use: {
                ...devices['Desktop Chrome'],
            },
            testMatch: 'e2e/**/*.spec.ts',
            teardown: 'cleanup-audit',
        },
        // Teardown & on-demand sweeper: audits and cleans up stranded test entities
        {
            name: 'cleanup-audit',
            use: {
                ...devices['Desktop Chrome'],
            },
            testMatch: 'audit/residual-data-audit.spec.ts',
        },
        // Internal diagnostic tests (fixtures, authentication state, etc.)
        {
            name: 'internal',
            use: {
                ...devices['Desktop Chrome'],
            },
            testMatch: 'internal/**/*.spec.ts',
        },
    ],
});
