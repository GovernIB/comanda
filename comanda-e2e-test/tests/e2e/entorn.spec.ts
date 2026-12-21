import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { createSuiteContext } from '../utils/suiteContext';
import { extractItems } from '../utils/sweeperHelpers';
import { readJsonBody } from '../utils/httpHelpers';
import { applyQuickFilter, clearQuickFilter } from '../utils/quickFilter';
import { ENTORN_ROUTES, ENTORN_SELECTORS, ENTORN_PAYLOAD } from './entorn.constants';

const audit = createAuditLogger('Entorn');

/**
 * Strict suite context enforcing hermetic test isolation.
 * Guarantees tests only reference entities created explicitly within the test lifecycle.
 */
const suiteContext = createSuiteContext('Entorn');

test.describe.serial('Entorn Resource Tests', () => {
    // -------------------------------------------------------------------------
    // 1. GEN-LLIS: Visualitzar llistat
    // -------------------------------------------------------------------------
    test('GEN-LLIS: Visualitzar llistat d\'entorns amb rols permesos i control d\'accés', async ({
        adminPage,
        consultaPage,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-LLIS', 'Multi-Role');

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-LLIS',
            'Admin views Entorns DataGrid with Crear button',
            async () => {
                await adminPage.goto(ENTORN_ROUTES.PAGE);
                await expect(adminPage).toHaveURL(new RegExp(ENTORN_ROUTES.PAGE));
                await expect(adminPage).toHaveTitle(/Entorns/);
                await expect(adminPage.locator(ENTORN_SELECTORS.PAGE_TITLE).first()).toBeVisible();
                await expect(adminPage.locator(ENTORN_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(adminPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-LLIS',
            'Consulta views Entorns DataGrid in read-only mode',
            async () => {
                await consultaPage.goto(ENTORN_ROUTES.PAGE);
                await expect(consultaPage).toHaveURL(new RegExp(ENTORN_ROUTES.PAGE));
                await expect(consultaPage.locator(ENTORN_SELECTORS.PAGE_TITLE).first()).toBeVisible();
                await expect(consultaPage.locator(ENTORN_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(consultaPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toBeHidden();
                await expect(consultaPage.locator(ENTORN_SELECTORS.ROW_ACTIONS_MENU_BUTTON)).toBeHidden();
            }
        );

        await audit.verifyRole(
            'COM_USER',
            'GEN-LLIS',
            'User is redirected from UI route while GET unpaged returns 200 per AUTHENTICATED READ constraint',
            async () => {
                await userPage.goto(ENTORN_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${ENTORN_ROUTES.PAGE}(?:/|$)`));
                const userApiRes = await userRequest.get(ENTORN_ROUTES.API_LIST_UNPAGED);
                expect(userApiRes.status()).toBe(200);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 2. GEN-CREA: Crear nou recurs
    // -------------------------------------------------------------------------
    test('GEN-CREA: Crear nou entorn amb persistència REST i denegació RBAC', async ({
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
            'User blocked from creating entorn on UI and REST (403)',
            async () => {
                await userPage.goto(ENTORN_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${ENTORN_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                const userPostRes = await userRequest.post(ENTORN_ROUTES.API, {
                    data: ENTORN_PAYLOAD.UNAUTHORIZED_USER_CREATE,
                });
                expect(userPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-CREA',
            'Consulta has Crear button hidden and REST POST returns 403',
            async () => {
                await consultaPage.goto(ENTORN_ROUTES.PAGE);
                await expect(consultaPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaPostRes = await consultaRequest.post(ENTORN_ROUTES.API, {
                    data: ENTORN_PAYLOAD.UNAUTHORIZED_CONSULTA_CREATE,
                });
                expect(consultaPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-CREA',
            'Admin creates entorn via modal, verifies empty-required validation and maxlength, REST persistence, and grid row',
            async () => {
                await adminPage.goto(ENTORN_ROUTES.PAGE);
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_CREATE).click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeVisible();

                const codiInput = adminPage.locator(ENTORN_SELECTORS.FIELD_CODI);
                const nomInput = adminPage.locator(ENTORN_SELECTORS.FIELD_NOM);
                await expect(codiInput).toHaveAttribute('maxlength', '16');

                // Empty required submission must be blocked (codi is @NotNull)
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_SAVE).click();
                await expect(codiInput).toHaveAttribute('aria-invalid', 'true');
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeVisible();

                await codiInput.fill(ENTORN_PAYLOAD.VALID_CODE);
                await nomInput.fill(ENTORN_PAYLOAD.VALID_NAME);
                // Flush InnerFormFieldTextDebounce state via blur before clicking Save
                await nomInput.blur();
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_SAVE).click();

                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeHidden();

                // Hybrid REST verification first so suiteContext immediately tracks the created ID
                const restRes = await adminRequest.get(ENTORN_ROUTES.API_LIST_UNPAGED);
                expect(restRes.status()).toBe(200);
                const body = await readJsonBody(restRes);
                const items = extractItems(body);
                const created = items.find((i: any) => i.codi === ENTORN_PAYLOAD.VALID_CODE);

                expect(created).toBeDefined();
                suiteContext.setCreatedId(created.id);

                // Always filter the paginated DataGrid via Quick Filter to locate the newly created row
                await applyQuickFilter(
                    adminPage,
                    ENTORN_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 3. GEN-EDIT: Edició del recurs
    // -------------------------------------------------------------------------
    test('GEN-EDIT: Edició de l\'entorn creat i denegació de mutació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-EDIT', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, ENTORN_PAYLOAD.VALID_CODE, 'GEN-EDIT');

        await audit.verifyRole(
            'COM_USER',
            'GEN-EDIT',
            'User REST PUT returns 403',
            async () => {
                const userPutRes = await userRequest.put(ENTORN_ROUTES.API_ITEM(targetId), {
                    data: { nom: 'Hacked by User' },
                });
                expect(userPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-EDIT',
            'Consulta has Edit hidden (Detalls visible) and REST PUT returns 403',
            async () => {
                await consultaPage.goto(ENTORN_ROUTES.PAGE);
                await applyQuickFilter(
                    consultaPage,
                    ENTORN_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                const consultaRow = consultaPage.locator(ENTORN_SELECTORS.ROW).filter({
                    has: consultaPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE)),
                });
                await expect(consultaRow).toBeVisible();
                await expect(consultaRow.locator(ENTORN_SELECTORS.BUTTON_EDIT)).toBeHidden();
                await expect(consultaRow.locator(ENTORN_SELECTORS.BUTTON_DETAILS)).toBeVisible();
                const consultaPutRes = await consultaRequest.put(ENTORN_ROUTES.API_ITEM(targetId), {
                    data: { nom: 'Hacked by Consulta' },
                });
                expect(consultaPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-EDIT',
            'Admin edits entorn nom via modal and confirms UI + REST persistence',
            async () => {
                await adminPage.goto(ENTORN_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    ENTORN_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                const row = adminPage
                    .locator(ENTORN_SELECTORS.ROW)
                    .filter({ has: adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE)) });
                await expect(row).toBeVisible();
                await row.locator(ENTORN_SELECTORS.BUTTON_EDIT).click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeVisible();

                const nomInput = adminPage.locator(ENTORN_SELECTORS.FIELD_NOM);
                // Wait for Form.tsx apiGetOne(id) -> reset(initialData) to populate the field before editing
                await expect(nomInput).toHaveValue(ENTORN_PAYLOAD.VALID_NAME);
                await nomInput.fill(ENTORN_PAYLOAD.UPDATED_NAME);
                await nomInput.blur();
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_SAVE).click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.UPDATED_NAME))
                ).toBeVisible();

                const getRes = await adminRequest.get(ENTORN_ROUTES.API_ITEM(targetId));
                expect(getRes.status()).toBe(200);
                const json = await readJsonBody(getRes);
                expect(json?.nom).toBe(ENTORN_PAYLOAD.UPDATED_NAME);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 4. GEN-FILT: Filtrar llistat
    // -------------------------------------------------------------------------
    test('GEN-FILT: Filtrar llistat d\'entorns pel recurs creat, patró inexistent i neteja', async ({
        adminPage,
        consultaPage,
        userPage,
    }) => {
        audit.start('GEN-FILT', 'Multi-Role');

        await audit.verifyRole(
            'COM_USER',
            'GEN-FILT',
            'User is redirected away from filter page without create controls',
            async () => {
                await userPage.goto(ENTORN_ROUTES.PAGE);
                await expect(userPage).not.toHaveURL(new RegExp(`/${ENTORN_ROUTES.PAGE}(?:/|$)`));
                await expect(userPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-FILT',
            'Consulta filters by existing code, non-existent query, and clears filter',
            async () => {
                await consultaPage.goto(ENTORN_ROUTES.PAGE);
                await expect(consultaPage.locator(ENTORN_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaFilter = consultaPage.locator(ENTORN_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                await expect(
                    consultaPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    consultaPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeHidden();
                await expect(consultaPage.locator(ENTORN_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    consultaPage,
                    ENTORN_SELECTORS.QUICK_FILTER_CLEAR,
                    ENTORN_ROUTES.API
                );
                await expect(consultaFilter).toHaveValue('');
                await expect(consultaPage.locator(ENTORN_SELECTORS.ROW).first()).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-FILT',
            'Admin filters by existing code, non-existent query, and clears filter',
            async () => {
                await adminPage.goto(ENTORN_ROUTES.PAGE);
                const adminFilter = adminPage.locator(ENTORN_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeHidden();
                await expect(adminPage.locator(ENTORN_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    adminPage,
                    ENTORN_SELECTORS.QUICK_FILTER_CLEAR,
                    ENTORN_ROUTES.API
                );
                await expect(adminFilter).toHaveValue('');
                await expect(adminPage.locator(ENTORN_SELECTORS.ROW).first()).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 5. GEN-ESBO: Esborrar recurs (Terminal test of the serial chain)
    // -------------------------------------------------------------------------
    test('GEN-ESBO: Esborrar entorn amb confirmació UI, comprovació REST 404 i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-ESBO', 'Multi-Role');
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, ENTORN_PAYLOAD.VALID_CODE, 'GEN-ESBO');

        await audit.verifyRole(
            'COM_USER',
            'GEN-ESBO',
            'User REST DELETE returns 403',
            async () => {
                const userDelRes = await userRequest.delete(ENTORN_ROUTES.API_ITEM(targetId));
                expect(userDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-ESBO',
            'Consulta has 3-dots delete menu hidden and REST DELETE returns 403',
            async () => {
                await consultaPage.goto(ENTORN_ROUTES.PAGE);
                await applyQuickFilter(
                    consultaPage,
                    ENTORN_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                await expect(
                    consultaPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeVisible();
                await expect(consultaPage.locator(ENTORN_SELECTORS.ROW_ACTIONS_MENU_BUTTON)).toBeHidden();
                const consultaDelRes = await consultaRequest.delete(ENTORN_ROUTES.API_ITEM(targetId));
                expect(consultaDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-ESBO',
            'Admin verifies delete cancellation, confirms deletion via UI, and checks REST 404',
            async () => {
                await adminPage.goto(ENTORN_ROUTES.PAGE);
                await applyQuickFilter(
                    adminPage,
                    ENTORN_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_ROUTES.API,
                    ENTORN_PAYLOAD.VALID_CODE
                );
                const targetRow = adminPage
                    .locator(ENTORN_SELECTORS.ROW)
                    .filter({ has: adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE)) });

                await expect(targetRow).toBeVisible();
                await targetRow.locator(ENTORN_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                const deleteMenuItem = adminPage.locator(ENTORN_SELECTORS.MENU_ITEM_DELETE);
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeVisible();

                // Cancellation preserves row
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_CANCEL).click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeHidden();
                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeVisible();

                // Confirmation deletes row
                await targetRow.locator(ENTORN_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeVisible();
                await adminPage.locator(ENTORN_SELECTORS.BUTTON_CONFIRM_ACCEPT).click();
                await expect(adminPage.locator(ENTORN_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(ENTORN_SELECTORS.CELL_BY_TEXT(ENTORN_PAYLOAD.VALID_CODE))
                ).toBeHidden();

                // Hybrid REST verification: ensure 404
                const checkRes = await adminRequest.get(ENTORN_ROUTES.API_ITEM(targetId));
                expect(checkRes.status()).toBe(404);
                suiteContext.clear();
            }
        );
    });
});
