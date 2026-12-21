import { expect, Locator, Page } from '@playwright/test';

/**
 * Resolves a Playwright Locator from either a selector string or an existing Locator.
 */
function resolveLocator(page: Page, target: string | Locator): Locator {
    return typeof target === 'string' ? page.locator(target) : target;
}

/**
 * Fills a COMANDA `DataQuickFilter` input and waits deterministically for both:
 * 1. The 300ms `useDebounce` timer in `MuiDataGrid` / `MuiDataList`, and
 * 2. The resulting `GET` request carrying `quickFilter=<query>` to complete.
 *
 * This prevents race conditions where a target row already visible on page 1
 * passes `toBeVisible()` before the debounced filter fires, causing the subsequent
 * DataGrid re-render to detach or reset row menus/dialogs mid-interaction.
 */
export async function applyQuickFilter(
    page: Page,
    input: string | Locator,
    apiPath: string,
    query: string
): Promise<void> {
    const inputLocator = resolveLocator(page, input);
    await expect(inputLocator).toBeVisible();

    const responsePromise = page.waitForResponse((res) => {
        if (res.request().method() !== 'GET' || !res.url().includes(apiPath)) {
            return false;
        }
        try {
            return new URL(res.url()).searchParams.get('quickFilter') === query;
        } catch {
            return false;
        }
    });

    await inputLocator.fill(query);
    await responsePromise;
}

/**
 * Clicks the `DataQuickFilter` clear button and waits deterministically for the
 * unfiltered `GET` collection request (`quickFilter` absent) to complete.
 */
export async function clearQuickFilter(
    page: Page,
    clearButton: string | Locator,
    apiPath: string
): Promise<void> {
    const clearLocator = resolveLocator(page, clearButton);
    await expect(clearLocator).toBeVisible();

    const responsePromise = page.waitForResponse((res) => {
        if (res.request().method() !== 'GET' || !res.url().includes(apiPath)) {
            return false;
        }
        try {
            const qf = new URL(res.url()).searchParams.get('quickFilter');
            return qf === null || qf === '';
        } catch {
            return false;
        }
    });

    await clearLocator.click();
    await responsePromise;
}
