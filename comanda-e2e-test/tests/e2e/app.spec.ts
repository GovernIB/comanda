import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { createSuiteContext } from '../utils/suiteContext';
import { extractItems } from '../utils/sweeperHelpers';
import { readJsonBody } from '../utils/httpHelpers';
import { applyQuickFilter, clearQuickFilter } from '../utils/quickFilter';
import { APP_ROUTES, APP_SELECTORS, APP_PAYLOAD } from './app.constants';

const audit = createAuditLogger('App');

/**
 * Strict suite context enforcing hermetic test isolation.
 * Guarantees tests only reference entities created explicitly within the test lifecycle.
 */
const suiteContext = createSuiteContext('App');

test.describe.serial('App Resource Tests', () => {
    // -------------------------------------------------------------------------
    // 1. GEN-LLIS: Visualitzar llistat
    // -------------------------------------------------------------------------
    test('GEN-LLIS: Visualitzar llistat d\'aplicacions amb rols permesos i control d\'accés', async ({
        adminPage,
        consultaPage,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-LLIS', 'Multi-Role');

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-LLIS',
            'Admin views Apps DataGrid with Crear button',
            async () => {
                await adminPage.goto(APP_ROUTES.PAGE);
                await expect(adminPage).toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await expect(adminPage).toHaveTitle(/Aplicacions/);
                await expect(adminPage.locator(APP_SELECTORS.PAGE_TITLE).first()).toBeVisible();
                await expect(adminPage.locator(APP_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(adminPage.locator(APP_SELECTORS.BUTTON_CREATE)).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-LLIS',
            'Consulta views Apps DataGrid in read-only mode',
            async () => {
                await consultaPage.goto(APP_ROUTES.PAGE);
                await expect(consultaPage).toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await expect(consultaPage.locator(APP_SELECTORS.PAGE_TITLE).first()).toBeVisible();
                await expect(consultaPage.locator(APP_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(consultaPage.locator(APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                await expect(consultaPage.locator(APP_SELECTORS.BUTTON_EDIT)).toBeHidden();
            }
        );

        await audit.verifyRole(
            'COM_USER',
            'GEN-LLIS',
            'User is redirected from UI route while GET unpaged returns 200 per AUTHENTICATED READ constraint',
            async () => {
                await userPage.goto(APP_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                const userApiRes = await userRequest.get(APP_ROUTES.API_LIST_UNPAGED);
                expect(userApiRes.status()).toBe(200);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 2. GEN-CREA: Crear nou recurs
    // -------------------------------------------------------------------------
    test('GEN-CREA: Crear nova aplicació amb persistència REST i denegació RBAC', async ({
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
            'User blocked from creating app on UI and REST (403)',
            async () => {
                await userPage.goto(APP_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(APP_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                const userPostRes = await userRequest.post(APP_ROUTES.API, {
                    data: APP_PAYLOAD.UNAUTHORIZED_USER_CREATE,
                });
                expect(userPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-CREA',
            'Consulta has Crear button hidden and REST POST returns 403',
            async () => {
                await consultaPage.goto(APP_ROUTES.PAGE);
                await expect(consultaPage.locator(APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaPostRes = await consultaRequest.post(APP_ROUTES.API, {
                    data: APP_PAYLOAD.UNAUTHORIZED_CONSULTA_CREATE,
                });
                expect(consultaPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-CREA',
            'Admin creates app via /app/form, verifies empty-required validation and maxlength, REST persistence, and grid row',
            async () => {
                await adminPage.goto(APP_ROUTES.PAGE);
                await adminPage.locator(APP_SELECTORS.BUTTON_CREATE).click();
                await expect(adminPage).toHaveURL(new RegExp(`${APP_ROUTES.PAGE}/form`));
                await expect(adminPage.locator(APP_SELECTORS.FORM_TITLE_CREATE).first()).toBeVisible();

                const codiInput = adminPage.locator(APP_SELECTORS.FIELD_CODI);
                const nomInput = adminPage.locator(APP_SELECTORS.FIELD_NOM);
                const descripcioInput = adminPage.locator(APP_SELECTORS.FIELD_DESCRIPCIO);
                await expect(codiInput).toHaveAttribute('maxlength', '16');
                await expect(nomInput).toHaveAttribute('maxlength', '100');

                // Empty required submission must be blocked (codi and nom are @NotNull)
                await adminPage.locator(APP_SELECTORS.BUTTON_FORM_SAVE_CREATE).click();
                await expect(codiInput).toHaveAttribute('aria-invalid', 'true');
                await expect(nomInput).toHaveAttribute('aria-invalid', 'true');
                await expect(adminPage).toHaveURL(new RegExp(`/${APP_ROUTES.FORM}(?:\\?.*)?$`));

                await codiInput.fill(APP_PAYLOAD.VALID_CODE);
                await nomInput.fill(APP_PAYLOAD.VALID_NAME);
                await descripcioInput.fill(APP_PAYLOAD.VALID_DESCRIPCIO);
                await descripcioInput.blur();
                await adminPage.locator(APP_SELECTORS.BUTTON_FORM_SAVE_CREATE).click();

                await expect(adminPage.locator(APP_SELECTORS.ALERT_SUCCESS).first()).toBeVisible();
                await expect(adminPage).toHaveURL(new RegExp(`${APP_ROUTES.PAGE}/form/\\d+`));

                // Hybrid REST verification first so suiteContext immediately tracks the created ID
                const restRes = await adminRequest.get(APP_ROUTES.API_LIST_UNPAGED);
                expect(restRes.status()).toBe(200);
                const body = await readJsonBody(restRes);
                const items = extractItems(body);
                const created = items.find((i: any) => i.codi === APP_PAYLOAD.VALID_CODE);

                expect(created).toBeDefined();
                suiteContext.setCreatedId(created.id);

                // Return to maintenance grid and locate row via Quick Filter
                await adminPage.locator(APP_SELECTORS.BUTTON_BACK).click();
                await expect(adminPage).toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await applyQuickFilter(
                    adminPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 3. GEN-EDIT: Edició del recurs
    // -------------------------------------------------------------------------
    test('GEN-EDIT: Edició de l\'aplicació creada i denegació de mutació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-EDIT', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, APP_PAYLOAD.VALID_CODE, 'GEN-EDIT');

        await audit.verifyRole(
            'COM_USER',
            'GEN-EDIT',
            'User REST PUT returns 403',
            async () => {
                const userPutRes = await userRequest.put(APP_ROUTES.API_ITEM(targetId), {
                    data: APP_PAYLOAD.VALID_UPDATE,
                });
                expect(userPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-EDIT',
            'Consulta has Edit hidden (Detalls visible) and REST PUT returns 403',
            async () => {
                await consultaPage.goto(APP_ROUTES.PAGE);
                await applyQuickFilter(
                    consultaPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                const consultaRow = consultaPage
                    .locator(APP_SELECTORS.ROW)
                    .filter({ has: consultaPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE)) });
                await expect(consultaRow).toBeVisible();
                await expect(consultaRow.locator(APP_SELECTORS.BUTTON_EDIT)).toBeHidden();
                await expect(consultaRow.locator(APP_SELECTORS.BUTTON_DETAILS)).toBeVisible();
                const consultaPutRes = await consultaRequest.put(APP_ROUTES.API_ITEM(targetId), {
                    data: APP_PAYLOAD.VALID_UPDATE,
                });
                expect(consultaPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-EDIT',
            'Admin edits app nom via /app/form/:id and confirms UI + REST persistence',
            async () => {
                await adminPage.goto(APP_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                const row = adminPage
                    .locator(APP_SELECTORS.ROW)
                    .filter({ has: adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE)) });
                await expect(row).toBeVisible();
                await row.locator(APP_SELECTORS.BUTTON_EDIT).click();

                await expect(adminPage).toHaveURL(new RegExp(`${APP_ROUTES.PAGE}/form/${targetId}`));
                const nomInput = adminPage.locator(APP_SELECTORS.FIELD_NOM);
                await expect(nomInput).toHaveValue(APP_PAYLOAD.VALID_NAME);
                await nomInput.fill(APP_PAYLOAD.UPDATED_NAME);
                await nomInput.blur();
                await adminPage.locator(APP_SELECTORS.BUTTON_FORM_SAVE_EDIT).click();

                await expect(adminPage.locator(APP_SELECTORS.ALERT_SUCCESS).first()).toBeVisible();

                await adminPage.locator(APP_SELECTORS.BUTTON_BACK).click();
                await expect(adminPage).toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await applyQuickFilter(
                    adminPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.UPDATED_NAME))
                ).toBeVisible();

                const getRes = await adminRequest.get(APP_ROUTES.API_ITEM(targetId));
                expect(getRes.status()).toBe(200);
                const json = await readJsonBody(getRes);
                expect(json?.nom).toBe(APP_PAYLOAD.UPDATED_NAME);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 4. GEN-FILT: Filtrar llistat
    // -------------------------------------------------------------------------
    test('GEN-FILT: Filtrar llistat d\'aplicacions pel recurs creat, patró inexistent i neteja', async ({
        adminPage,
        consultaPage,
        userPage,
    }) => {
        audit.start('GEN-FILT', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, APP_PAYLOAD.VALID_CODE, 'GEN-FILT');

        await audit.verifyRole(
            'COM_USER',
            'GEN-FILT',
            'User is redirected away from filter page without create controls',
            async () => {
                await userPage.goto(APP_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${APP_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(APP_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-FILT',
            'Consulta filters by existing code, non-existent query, and clears filter',
            async () => {
                await consultaPage.goto(APP_ROUTES.PAGE);
                await expect(consultaPage.locator(APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaFilter = consultaPage.locator(APP_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                await expect(
                    consultaPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    APP_ROUTES.API,
                    APP_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    consultaPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeHidden();
                await expect(consultaPage.locator(APP_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    consultaPage,
                    APP_SELECTORS.QUICK_FILTER_CLEAR,
                    APP_ROUTES.API
                );
                await expect(consultaFilter).toHaveValue('');
                await expect(consultaPage.locator(APP_SELECTORS.ROW).first()).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-FILT',
            'Admin filters by existing code, non-existent query, and clears filter',
            async () => {
                await adminPage.goto(APP_ROUTES.PAGE);
                const adminFilter = adminPage.locator(APP_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    APP_ROUTES.API,
                    APP_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeHidden();
                await expect(adminPage.locator(APP_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    adminPage,
                    APP_SELECTORS.QUICK_FILTER_CLEAR,
                    APP_ROUTES.API
                );
                await expect(adminFilter).toHaveValue('');
                await expect(adminPage.locator(APP_SELECTORS.ROW).first()).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 5. GEN-ESBO: Esborrar recurs (Terminal test of the serial chain)
    // -------------------------------------------------------------------------
    test('GEN-ESBO: Esborrar aplicació amb confirmació UI, comprovació REST 404 i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-ESBO', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, APP_PAYLOAD.VALID_CODE, 'GEN-ESBO');

        await audit.verifyRole(
            'COM_USER',
            'GEN-ESBO',
            'User REST DELETE returns 403',
            async () => {
                const userDelRes = await userRequest.delete(APP_ROUTES.API_ITEM(targetId));
                expect(userDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-ESBO',
            'Consulta has Esborrar menu item hidden and REST DELETE returns 403',
            async () => {
                await consultaPage.goto(APP_ROUTES.PAGE);
                await applyQuickFilter(
                    consultaPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                const consultaRow = consultaPage
                    .locator(APP_SELECTORS.ROW)
                    .filter({ has: consultaPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE)) });
                await expect(consultaRow).toBeVisible();
                await consultaRow.locator(APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                await expect(consultaPage.locator(APP_SELECTORS.MENU_ITEM_DELETE)).toBeHidden();
                await consultaPage.keyboard.press('Escape');
                const consultaDelRes = await consultaRequest.delete(APP_ROUTES.API_ITEM(targetId));
                expect(consultaDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-ESBO',
            'Admin verifies delete cancellation, confirms deletion via UI, and checks REST 404',
            async () => {
                await adminPage.goto(APP_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    APP_SELECTORS.QUICK_FILTER_INPUT,
                    APP_ROUTES.API,
                    APP_PAYLOAD.VALID_CODE
                );
                const targetRow = adminPage
                    .locator(APP_SELECTORS.ROW)
                    .filter({ has: adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE)) });

                await expect(targetRow).toBeVisible();
                await targetRow.locator(APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                const deleteMenuItem = adminPage.locator(APP_SELECTORS.MENU_ITEM_DELETE);
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(APP_SELECTORS.MODAL_FORM)).toBeVisible();

                // Cancellation preserves row
                await adminPage.locator(APP_SELECTORS.BUTTON_CANCEL).click();
                await expect(adminPage.locator(APP_SELECTORS.MODAL_FORM)).toBeHidden();
                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                // Confirmation deletes row
                await targetRow.locator(APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(APP_SELECTORS.MODAL_FORM)).toBeVisible();
                await adminPage.locator(APP_SELECTORS.BUTTON_CONFIRM_ACCEPT).click();
                await expect(adminPage.locator(APP_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(APP_SELECTORS.CELL_BY_TEXT(APP_PAYLOAD.VALID_CODE))
                ).toBeHidden();

                // Hybrid REST verification: ensure 404
                const checkRes = await adminRequest.get(APP_ROUTES.API_ITEM(targetId));
                expect(checkRes.status()).toBe(404);
                suiteContext.clear();
            }
        );
    });
});
