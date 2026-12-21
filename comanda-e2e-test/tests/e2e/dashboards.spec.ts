import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { createSuiteContext } from '../utils/suiteContext';
import { extractItems } from '../utils/sweeperHelpers';
import { readJsonBody } from '../utils/httpHelpers';
import { applyQuickFilter, clearQuickFilter } from '../utils/quickFilter';
import { DASHBOARD_ROUTES, DASHBOARD_SELECTORS, DASHBOARD_PAYLOAD } from './dashboards.constants';

const audit = createAuditLogger('Dashboards');

/**
 * Strict suite context enforcing hermetic test isolation.
 * Guarantees tests only reference entities created explicitly within the test lifecycle.
 */
const suiteContext = createSuiteContext('Dashboards');

test.describe.serial('Dashboards Resource Tests', () => {
    // -------------------------------------------------------------------------
    // 1. GEN-LLIS: Visualitzar llistat
    // -------------------------------------------------------------------------
    test('GEN-LLIS: Visualitzar llistat de taulers de control amb rols permesos i control d\'accés', async ({
        adminPage,
        consultaPage,
        consultaRequest,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-LLIS', 'Multi-Role');

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-LLIS',
            'Admin views Dashboards DataGrid with Crear and Importar tauler buttons',
            async () => {
                await adminPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(adminPage).toHaveURL(new RegExp(DASHBOARD_ROUTES.PAGE));
                await expect(adminPage).toHaveTitle(/Taulers de control/);
                await expect(adminPage.locator(DASHBOARD_SELECTORS.PAGE_TITLE).first()).toBeVisible();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toBeVisible();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.BUTTON_IMPORT)).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-LLIS',
            'Consulta is redirected from /dashboard, accesses /estadistiques, and gets HTTP 200 on REST unpaged read',
            async () => {
                await consultaPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(consultaPage).not.toHaveURL(
                    new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`)
                );
                await expect(consultaPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                await consultaPage.goto(DASHBOARD_ROUTES.PAGE_ESTADISTIQUES);
                await expect(consultaPage).toHaveURL(
                    new RegExp(DASHBOARD_ROUTES.PAGE_ESTADISTIQUES)
                );
                const consultaApiRes = await consultaRequest.get(DASHBOARD_ROUTES.API_LIST_UNPAGED);
                expect(consultaApiRes.status()).toBe(200);
            }
        );

        await audit.verifyRole(
            'COM_USER',
            'GEN-LLIS',
            'User is redirected from /dashboard while GET unpaged returns 200 (ACL-filtered)',
            async () => {
                await userPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`));
                const userApiRes = await userRequest.get(DASHBOARD_ROUTES.API_LIST_UNPAGED);
                expect(userApiRes.status()).toBe(200);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 2. GEN-CREA: Crear nou recurs
    // -------------------------------------------------------------------------
    test('GEN-CREA: Crear nou tauler de control amb persistència REST i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-CREA', 'Multi-Role');

        await audit.verifyRole(
            'COM_USER',
            'GEN-CREA',
            'User is redirected from /dashboard and REST POST returns 403',
            async () => {
                await userPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                const userPostRes = await userRequest.post(DASHBOARD_ROUTES.API, {
                    data: DASHBOARD_PAYLOAD.UNAUTHORIZED_USER_CREATE,
                });
                expect(userPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-CREA',
            'Consulta is redirected from /dashboard and REST POST returns 403',
            async () => {
                await consultaPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(consultaPage).not.toHaveURL(
                    new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`)
                );
                await expect(consultaPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                const consultaPostRes = await consultaRequest.post(DASHBOARD_ROUTES.API, {
                    data: DASHBOARD_PAYLOAD.UNAUTHORIZED_CONSULTA_CREATE,
                });
                expect(consultaPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-CREA',
            'Admin creates dashboard via modal, verifies empty-required validation and maxlength, REST persistence, and grid row',
            async () => {
                await adminPage.goto(DASHBOARD_ROUTES.PAGE);
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE).click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeVisible();

                const titolInput = adminPage.locator(DASHBOARD_SELECTORS.FIELD_TITOL);
                const descripcioInput = adminPage.locator(DASHBOARD_SELECTORS.FIELD_DESCRIPCIO);
                await expect(titolInput).toHaveAttribute('maxlength', '64');

                // Empty required submission must be blocked (titol is @NotNull)
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_SAVE).click();
                await expect(titolInput).toHaveAttribute('aria-invalid', 'true');
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeVisible();

                await titolInput.fill(DASHBOARD_PAYLOAD.VALID_TITLE);
                await descripcioInput.fill(DASHBOARD_PAYLOAD.VALID_DESCRIPTION);
                await descripcioInput.blur();
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_SAVE).click();

                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeHidden();

                // Hybrid REST verification first so suiteContext immediately tracks the created ID
                const restRes = await adminRequest.get(DASHBOARD_ROUTES.API_LIST_UNPAGED);
                expect(restRes.status()).toBe(200);
                const body = await readJsonBody(restRes);
                const items = extractItems(body);
                const created = items.find((i: any) => i.titol === DASHBOARD_PAYLOAD.VALID_TITLE);

                expect(created).toBeDefined();
                suiteContext.setCreatedId(created.id);

                await applyQuickFilter(
                    adminPage,
                    DASHBOARD_SELECTORS.QUICK_FILTER_INPUT,
                    DASHBOARD_ROUTES.API,
                    DASHBOARD_PAYLOAD.VALID_TITLE
                );
                await expect(
                    adminPage.locator(DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE))
                ).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 3. GEN-EDIT: Edició del recurs
    // -------------------------------------------------------------------------
    test('GEN-EDIT: Edició del tauler de control creat i denegació de mutació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-EDIT', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, DASHBOARD_PAYLOAD.VALID_TITLE, 'GEN-EDIT');

        await audit.verifyRole(
            'COM_USER',
            'GEN-EDIT',
            'User REST PUT is denied with 403 or 404 (service ACL filter)',
            async () => {
                const userPutRes = await userRequest.put(DASHBOARD_ROUTES.API_ITEM(targetId), {
                    data: { titol: DASHBOARD_PAYLOAD.VALID_TITLE, descripcio: 'Hacked by User' },
                });
                expect([403, 404]).toContain(userPutRes.status());
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-EDIT',
            'Consulta is redirected without Editar controls and REST PUT returns 403',
            async () => {
                await consultaPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(consultaPage).not.toHaveURL(
                    new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`)
                );
                await expect(consultaPage.locator(DASHBOARD_SELECTORS.BUTTON_EDIT)).toHaveCount(0);
                const consultaPutRes = await consultaRequest.put(
                    DASHBOARD_ROUTES.API_ITEM(targetId),
                    {
                        data: {
                            titol: DASHBOARD_PAYLOAD.VALID_TITLE,
                            descripcio: 'Hacked by Consulta',
                        },
                    }
                );
                expect(consultaPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-EDIT',
            'Admin edits dashboard descripcio via modal and confirms UI + REST persistence',
            async () => {
                await adminPage.goto(DASHBOARD_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    DASHBOARD_SELECTORS.QUICK_FILTER_INPUT,
                    DASHBOARD_ROUTES.API,
                    DASHBOARD_PAYLOAD.VALID_TITLE
                );
                const row = adminPage.locator(DASHBOARD_SELECTORS.ROW).filter({
                    has: adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    ),
                });
                await expect(row).toBeVisible();
                await row.locator(DASHBOARD_SELECTORS.BUTTON_EDIT).click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeVisible();

                const titolInput = adminPage.locator(DASHBOARD_SELECTORS.FIELD_TITOL);
                await expect(titolInput).toHaveValue(DASHBOARD_PAYLOAD.VALID_TITLE);
                const descripcioInput = adminPage.locator(DASHBOARD_SELECTORS.FIELD_DESCRIPCIO);
                await descripcioInput.fill(DASHBOARD_PAYLOAD.UPDATED_DESCRIPTION);
                await descripcioInput.blur();
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_SAVE).click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.UPDATED_DESCRIPTION)
                    )
                ).toBeVisible();

                const getRes = await adminRequest.get(DASHBOARD_ROUTES.API_ITEM(targetId));
                expect(getRes.status()).toBe(200);
                const json = await readJsonBody(getRes);
                expect(json?.descripcio).toBe(DASHBOARD_PAYLOAD.UPDATED_DESCRIPTION);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 4. GEN-FILT: Filtrar llistat
    // -------------------------------------------------------------------------
    test('GEN-FILT: Filtrar llistat de taulers de control pel recurs creat, patró inexistent i neteja', async ({
        adminPage,
        consultaPage,
        userPage,
    }) => {
        audit.start('GEN-FILT', 'Multi-Role');

        await audit.verifyRole(
            'COM_USER',
            'GEN-FILT',
            'User is redirected away from /dashboard without create controls',
            async () => {
                await userPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-FILT',
            'Consulta is redirected away from /dashboard without create controls',
            async () => {
                await consultaPage.goto(DASHBOARD_ROUTES.PAGE);
                await expect(consultaPage).not.toHaveURL(
                    new RegExp(`/${DASHBOARD_ROUTES.PAGE}(?:/|$)`)
                );
                await expect(consultaPage.locator(DASHBOARD_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-FILT',
            'Admin filters by existing title, non-existent query, and clears filter',
            async () => {
                await adminPage.goto(DASHBOARD_ROUTES.PAGE);
                const adminFilter = adminPage.locator(DASHBOARD_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    DASHBOARD_ROUTES.API,
                    DASHBOARD_PAYLOAD.VALID_TITLE
                );
                await expect(
                    adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    )
                ).toBeVisible();

                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    DASHBOARD_ROUTES.API,
                    DASHBOARD_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    )
                ).toBeHidden();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    adminPage,
                    DASHBOARD_SELECTORS.QUICK_FILTER_CLEAR,
                    DASHBOARD_ROUTES.API
                );
                await expect(adminFilter).toHaveValue('');
                await expect(adminPage.locator(DASHBOARD_SELECTORS.ROW).first()).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 5. GEN-ESBO: Esborrar recurs (Terminal test of the serial chain)
    // -------------------------------------------------------------------------
    test('GEN-ESBO: Esborrar tauler de control amb confirmació UI, comprovació REST 404 i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-ESBO', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, DASHBOARD_PAYLOAD.VALID_TITLE, 'GEN-ESBO');

        await audit.verifyRole(
            'COM_USER',
            'GEN-ESBO',
            'User REST DELETE is denied with 403 or 404 (service ACL filter)',
            async () => {
                const userDelRes = await userRequest.delete(DASHBOARD_ROUTES.API_ITEM(targetId));
                expect([403, 404]).toContain(userDelRes.status());
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-ESBO',
            'Consulta REST DELETE returns 403',
            async () => {
                const consultaDelRes = await consultaRequest.delete(
                    DASHBOARD_ROUTES.API_ITEM(targetId)
                );
                expect(consultaDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-ESBO',
            'Admin verifies delete cancellation, confirms deletion via UI, and checks REST 404',
            async () => {
                await adminPage.goto(DASHBOARD_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    DASHBOARD_SELECTORS.QUICK_FILTER_INPUT,
                    DASHBOARD_ROUTES.API,
                    DASHBOARD_PAYLOAD.VALID_TITLE
                );
                const targetRow = adminPage.locator(DASHBOARD_SELECTORS.ROW).filter({
                    has: adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    ),
                });

                await expect(targetRow).toBeVisible();
                await targetRow.locator(DASHBOARD_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                const deleteMenuItem = adminPage.locator(DASHBOARD_SELECTORS.MENU_ITEM_DELETE);
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeVisible();

                // Cancellation preserves row
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_CANCEL).click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeHidden();
                await expect(
                    adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    )
                ).toBeVisible();

                // Confirmation deletes row
                await targetRow.locator(DASHBOARD_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeVisible();
                await adminPage.locator(DASHBOARD_SELECTORS.BUTTON_CONFIRM_ACCEPT).click();
                await expect(adminPage.locator(DASHBOARD_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(
                        DASHBOARD_SELECTORS.CELL_BY_TEXT(DASHBOARD_PAYLOAD.VALID_TITLE)
                    )
                ).toBeHidden();

                // Hybrid REST verification: ensure 404
                const checkRes = await adminRequest.get(DASHBOARD_ROUTES.API_ITEM(targetId));
                expect(checkRes.status()).toBe(404);
                suiteContext.clear();
            }
        );
    });
});
