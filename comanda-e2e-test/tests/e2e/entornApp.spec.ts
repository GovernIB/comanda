import { APIRequestContext } from '@playwright/test';
import { test, expect } from '../fixtures';
import { createAuditLogger } from '../utils/auditLogger';
import { createSuiteContext, CreatedEntityId } from '../utils/suiteContext';
import { extractItems } from '../utils/sweeperHelpers';
import { readJsonBody } from '../utils/httpHelpers';
import { applyQuickFilter, clearQuickFilter } from '../utils/quickFilter';
import {
    ENTORN_APP_ROUTES,
    ENTORN_APP_SELECTORS,
    ENTORN_APP_PAYLOAD,
} from './entornApp.constants';

const audit = createAuditLogger('EntornApp');

/**
 * Strict suite context enforcing hermetic test isolation.
 * Guarantees tests only reference entities created explicitly within the test lifecycle.
 */
const suiteContext = createSuiteContext('EntornApp');

/**
 * Suite-level cached auxiliary entities required by the associative EntornApp entity.
 */
let auxiliaryAppId: CreatedEntityId | undefined;
let auxiliaryEntornId: CreatedEntityId | undefined;

/**
 * Lazily provisions the required auxiliary App and Entorn entities once per suite execution.
 * Tracks each created entity with suiteContext.trackAuxiliary for LIFO cleanup at the end of GEN-ESBO.
 */
async function ensureAuxiliaries(
    adminRequest: APIRequestContext
): Promise<{ appId: CreatedEntityId; entornId: CreatedEntityId }> {
    if (!auxiliaryAppId) {
        audit.tentative(`Setting up auxiliary App entity '${ENTORN_APP_PAYLOAD.AUX_APP_CODE}'`);
        const appRes = await adminRequest.post(ENTORN_APP_ROUTES.API_APPS, {
            data: {
                codi: ENTORN_APP_PAYLOAD.AUX_APP_CODE,
                nom: ENTORN_APP_PAYLOAD.AUX_APP_NAME,
                activa: true,
            },
        });
        expect(appRes.status()).toBe(201);
        const appData = await readJsonBody(appRes);
        expect(appData?.id).toBeDefined();
        auxiliaryAppId = suiteContext.trackAuxiliary(
            ENTORN_APP_ROUTES.API_APPS,
            appData.id,
            ENTORN_APP_PAYLOAD.AUX_APP_CODE
        );
        audit.success(`Auxiliary App entity created (ID: ${auxiliaryAppId})`);
    }

    if (!auxiliaryEntornId) {
        audit.tentative(`Setting up auxiliary Entorn entity '${ENTORN_APP_PAYLOAD.AUX_ENTORN_CODE}'`);
        const entornRes = await adminRequest.post(ENTORN_APP_ROUTES.API_ENTORNS, {
            data: {
                codi: ENTORN_APP_PAYLOAD.AUX_ENTORN_CODE,
                nom: ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME,
            },
        });
        expect(entornRes.status()).toBe(201);
        const entornData = await readJsonBody(entornRes);
        expect(entornData?.id).toBeDefined();
        auxiliaryEntornId = suiteContext.trackAuxiliary(
            ENTORN_APP_ROUTES.API_ENTORNS,
            entornData.id,
            ENTORN_APP_PAYLOAD.AUX_ENTORN_CODE
        );
        audit.success(`Auxiliary Entorn entity created (ID: ${auxiliaryEntornId})`);
    }

    return { appId: auxiliaryAppId, entornId: auxiliaryEntornId };
}

test.describe.serial('EntornApp Resource Tests', () => {
    // -------------------------------------------------------------------------
    // 1. GEN-LLIS: Visualitzar pestanya d'entorns d'aplicació
    // -------------------------------------------------------------------------
    test('GEN-LLIS: Visualitzar la pestanya d\'entorns d\'aplicació amb rols permesos i control d\'accés', async ({
        adminPage,
        adminRequest,
        consultaPage,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-LLIS', 'Multi-Role');
        const { appId } = await ensureAuxiliaries(adminRequest);

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-LLIS',
            'Admin views AppForm Tab 1 Entorns DataGrid with Crear button',
            async () => {
                await adminPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await expect(adminPage).toHaveURL(new RegExp(`/app/form/${appId}(?:/|$)`));
                const adminTab = adminPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS);
                await expect(adminTab).toBeVisible();
                await adminTab.click();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.GRID_TITLE).first()).toBeVisible();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-LLIS',
            'Consulta views AppForm Tab 1 Entorns DataGrid in read-only mode',
            async () => {
                await consultaPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await expect(consultaPage).toHaveURL(new RegExp(`/app/form/${appId}(?:/|$)`));
                const consultaTab = consultaPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS);
                await expect(consultaTab).toBeVisible();
                await consultaTab.click();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.GRID_CONTAINER)).toBeVisible();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.BUTTON_EDIT)).toBeHidden();
            }
        );

        await audit.verifyRole(
            'COM_USER',
            'GEN-LLIS',
            'User is redirected from UI route while GET unpaged returns 200 per AUTHENTICATED READ constraint',
            async () => {
                await userPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await expect(userPage).not.toHaveURL(new RegExp(`/app/form/${appId}(?:/|$)`));
                const userApiRes = await userRequest.get(ENTORN_APP_ROUTES.API_LIST_UNPAGED);
                expect(userApiRes.status()).toBe(200);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 2. GEN-CREA: Crear nou recurs
    // -------------------------------------------------------------------------
    test('GEN-CREA: Crear nova associació entorn-aplicació amb persistència REST i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userPage,
        userRequest,
    }) => {
        audit.start('GEN-CREA', 'Multi-Role');
        const { appId, entornId } = await ensureAuxiliaries(adminRequest);

        const createPayload = {
            app: { id: appId },
            entorn: { id: entornId },
            infoUrl: ENTORN_APP_PAYLOAD.VALID_INFO_URL,
            salutUrl: ENTORN_APP_PAYLOAD.VALID_SALUT_URL,
        };

        await audit.verifyRole(
            'COM_USER',
            'GEN-CREA',
            'User is redirected from AppForm UI and REST POST returns 403',
            async () => {
                await userPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await expect(userPage).not.toHaveURL(new RegExp(`/app/form/${appId}(?:/|$)`));
                await expect(userPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
                const userPostRes = await userRequest.post(ENTORN_APP_ROUTES.API, {
                    data: createPayload,
                });
                expect(userPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-CREA',
            'Consulta has Crear hidden in Tab 1 and REST POST returns 403',
            async () => {
                await consultaPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await consultaPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaPostRes = await consultaRequest.post(ENTORN_APP_ROUTES.API, {
                    data: createPayload,
                });
                expect(consultaPostRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-CREA',
            'Admin creates EntornApp association via modal, verifies empty-required validation and maxlength, REST persistence, and grid row',
            async () => {
                await adminPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await adminPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE).click();

                const modal = adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM);
                await expect(modal).toBeVisible();

                const entornInput = adminPage.locator(ENTORN_APP_SELECTORS.FIELD_ENTORN_INPUT);
                const infoUrlInput = adminPage.locator(ENTORN_APP_SELECTORS.FIELD_INFO_URL);
                const salutUrlInput = adminPage.locator(ENTORN_APP_SELECTORS.FIELD_SALUT_URL);
                await expect(infoUrlInput).toHaveAttribute('maxlength', '200');
                await expect(salutUrlInput).toHaveAttribute('maxlength', '200');

                // Empty required submission must be blocked (entorn, infoUrl, salutUrl are @NotNull)
                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_SAVE).click();
                await expect(entornInput).toHaveAttribute('aria-invalid', 'true');
                await expect(infoUrlInput).toHaveAttribute('aria-invalid', 'true');
                await expect(salutUrlInput).toHaveAttribute('aria-invalid', 'true');
                await expect(modal).toBeVisible();

                await entornInput.click();
                await entornInput.fill(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME);
                const option = adminPage
                    .locator(ENTORN_APP_SELECTORS.AUTOCOMPLETE_OPTION(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME))
                    .first();
                await expect(option).toBeVisible();
                await option.click();

                await infoUrlInput.fill(ENTORN_APP_PAYLOAD.VALID_INFO_URL);
                await salutUrlInput.fill(ENTORN_APP_PAYLOAD.VALID_SALUT_URL);
                await infoUrlInput.blur();
                await salutUrlInput.blur();

                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_SAVE).click();
                await expect(modal).toBeHidden();

                // Hybrid REST verification first to immediately capture the created ID into suiteContext
                const restRes = await adminRequest.get(ENTORN_APP_ROUTES.API_LIST_UNPAGED);
                expect(restRes.status()).toBe(200);
                const body = await readJsonBody(restRes);
                const items = extractItems(body);
                const created = items.find(
                    (i: any) =>
                        (i.app?.id === appId || String(i.app?.id) === String(appId)) &&
                        (i.entorn?.id === entornId || String(i.entorn?.id) === String(entornId))
                );
                expect(created).toBeDefined();
                suiteContext.setCreatedId(created.id);

                await applyQuickFilter(
                    adminPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                await expect(
                    adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 3. GEN-EDIT: Edició del recurs
    // -------------------------------------------------------------------------
    test('GEN-EDIT: Edició de l\'entorn d\'aplicació creat i denegació de mutació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-EDIT', 'Multi-Role');
        const { appId, entornId } = await ensureAuxiliaries(adminRequest);
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME, 'GEN-EDIT');

        const updatePayload = {
            app: { id: appId },
            entorn: { id: entornId },
            infoUrl: ENTORN_APP_PAYLOAD.VALID_INFO_URL,
            salutUrl: ENTORN_APP_PAYLOAD.UPDATED_SALUT_URL,
        };

        await audit.verifyRole(
            'COM_USER',
            'GEN-EDIT',
            'User REST PUT returns 403',
            async () => {
                const userPutRes = await userRequest.put(ENTORN_APP_ROUTES.API_ITEM(targetId), {
                    data: updatePayload,
                });
                expect(userPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-EDIT',
            'Consulta has Edit hidden (Detalls visible) and REST PUT returns 403',
            async () => {
                await consultaPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await consultaPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await applyQuickFilter(
                    consultaPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                const consultaRow = consultaPage.locator(ENTORN_APP_SELECTORS.ROW).filter({
                    has: consultaPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    ),
                });
                await expect(consultaRow).toBeVisible();
                await expect(consultaRow.locator(ENTORN_APP_SELECTORS.BUTTON_EDIT)).toBeHidden();
                await expect(consultaRow.locator(ENTORN_APP_SELECTORS.BUTTON_DETAILS)).toBeVisible();
                const consultaPutRes = await consultaRequest.put(
                    ENTORN_APP_ROUTES.API_ITEM(targetId),
                    { data: updatePayload }
                );
                expect(consultaPutRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-EDIT',
            'Admin edits salutUrl via modal (entorn locked) and confirms REST persistence',
            async () => {
                await adminPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await adminPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await applyQuickFilter(
                    adminPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                const row = adminPage.locator(ENTORN_APP_SELECTORS.ROW).filter({
                    has: adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    ),
                });
                await expect(row).toBeVisible();
                await row.locator(ENTORN_APP_SELECTORS.BUTTON_EDIT).click();

                const modal = adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM);
                await expect(modal).toBeVisible();

                await expect(
                    adminPage.locator(ENTORN_APP_SELECTORS.FIELD_ENTORN_INPUT)
                ).toBeDisabled();

                const salutUrlInput = adminPage.locator(ENTORN_APP_SELECTORS.FIELD_SALUT_URL);
                await expect(salutUrlInput).toHaveValue(ENTORN_APP_PAYLOAD.VALID_SALUT_URL);
                await salutUrlInput.fill(ENTORN_APP_PAYLOAD.UPDATED_SALUT_URL);
                await salutUrlInput.blur();

                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_SAVE).click();
                await expect(modal).toBeHidden();

                const getRes = await adminRequest.get(ENTORN_APP_ROUTES.API_ITEM(targetId));
                expect(getRes.status()).toBe(200);
                const json = await readJsonBody(getRes);
                expect(json?.salutUrl).toBe(ENTORN_APP_PAYLOAD.UPDATED_SALUT_URL);
            }
        );
    });

    // -------------------------------------------------------------------------
    // 4. GEN-FILT: Filtrar llistat
    // -------------------------------------------------------------------------
    test('GEN-FILT: Filtrar llistat d\'entorns d\'aplicació pel recurs creat, patró inexistent i neteja', async ({
        adminPage,
        adminRequest,
        consultaPage,
        userPage,
    }) => {
        audit.start('GEN-FILT', 'Multi-Role');
        const { appId } = await ensureAuxiliaries(adminRequest);
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME, 'GEN-FILT');

        await audit.verifyRole(
            'COM_USER',
            'GEN-FILT',
            'User is redirected away from AppForm without create controls',
            async () => {
                await userPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await expect(userPage).not.toHaveURL(new RegExp(`/app/form/${appId}(?:/|$)`));
                await expect(userPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toHaveCount(0);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-FILT',
            'Consulta filters Tab 1 grid by auxiliary entorn name, non-existent query, and clears filter',
            async () => {
                await consultaPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await consultaPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.BUTTON_CREATE)).toBeHidden();
                const consultaFilter = consultaPage.locator(ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                await expect(
                    consultaPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeVisible();

                await applyQuickFilter(
                    consultaPage,
                    consultaFilter,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    consultaPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeHidden();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    consultaPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_CLEAR,
                    ENTORN_APP_ROUTES.API
                );
                await expect(consultaFilter).toHaveValue('');
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.ROW).first()).toBeVisible();
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-FILT',
            'Admin filters Tab 1 grid by auxiliary entorn name, non-existent query, and clears filter',
            async () => {
                await adminPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await adminPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                const adminFilter = adminPage.locator(ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT);
                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                await expect(
                    adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeVisible();

                await applyQuickFilter(
                    adminPage,
                    adminFilter,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.NON_EXISTENT_QUERY
                );
                await expect(
                    adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeHidden();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.ROW)).toHaveCount(0);

                await clearQuickFilter(
                    adminPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_CLEAR,
                    ENTORN_APP_ROUTES.API
                );
                await expect(adminFilter).toHaveValue('');
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.ROW).first()).toBeVisible();
            }
        );
    });

    // -------------------------------------------------------------------------
    // 5. GEN-ESBO: Esborrar recurs (Terminal test of the serial chain)
    // -------------------------------------------------------------------------
    test('GEN-ESBO: Esborrar entorn d\'aplicació amb confirmació UI, comprovació REST 404 i denegació RBAC', async ({
        adminPage,
        adminRequest,
        consultaPage,
        consultaRequest,
        userRequest,
    }) => {
        audit.start('GEN-ESBO', 'Multi-Role');
        const { appId } = await ensureAuxiliaries(adminRequest);
        const targetId = suiteContext.getCreatedId();
        audit.reuse(targetId, ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME, 'GEN-ESBO');

        await audit.verifyRole(
            'COM_USER',
            'GEN-ESBO',
            'User REST DELETE returns 403',
            async () => {
                const userDelRes = await userRequest.delete(ENTORN_APP_ROUTES.API_ITEM(targetId));
                expect(userDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_CONSULTA',
            'GEN-ESBO',
            'Consulta has 3-dots delete menu hidden and REST DELETE returns 403',
            async () => {
                await consultaPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await consultaPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await applyQuickFilter(
                    consultaPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                const consultaRow = consultaPage.locator(ENTORN_APP_SELECTORS.ROW).filter({
                    has: consultaPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    ),
                });
                await expect(consultaRow).toBeVisible();
                await expect(
                    consultaRow.locator(ENTORN_APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON)
                ).toBeHidden();
                await expect(consultaPage.locator(ENTORN_APP_SELECTORS.MENU_ITEM_DELETE)).toBeHidden();
                const consultaDelRes = await consultaRequest.delete(
                    ENTORN_APP_ROUTES.API_ITEM(targetId)
                );
                expect(consultaDelRes.status()).toBe(403);
            }
        );

        await audit.verifyRole(
            'COM_ADMIN',
            'GEN-ESBO',
            'Admin verifies delete cancellation, confirms deletion via UI, checks REST 404, and cleans auxiliaries',
            async () => {
                await adminPage.goto(ENTORN_APP_ROUTES.PAGE_APP_FORM(appId));
                await adminPage.locator(ENTORN_APP_SELECTORS.TAB_ENTORNS).click();
                await applyQuickFilter(
                    adminPage,
                    ENTORN_APP_SELECTORS.QUICK_FILTER_INPUT,
                    ENTORN_APP_ROUTES.API,
                    ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME
                );
                const targetRow = adminPage.locator(ENTORN_APP_SELECTORS.ROW).filter({
                    has: adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    ),
                });

                await expect(targetRow).toBeVisible();
                await targetRow.locator(ENTORN_APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                const deleteMenuItem = adminPage.locator(ENTORN_APP_SELECTORS.MENU_ITEM_DELETE);
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM)).toBeVisible();

                // Cancellation preserves row
                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_CANCEL).click();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM)).toBeHidden();
                await expect(
                    adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeVisible();

                // Confirmation deletes row
                await targetRow.locator(ENTORN_APP_SELECTORS.ROW_ACTIONS_MENU_BUTTON).click();
                await expect(deleteMenuItem).toBeVisible();
                await deleteMenuItem.click();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM)).toBeVisible();
                await adminPage.locator(ENTORN_APP_SELECTORS.BUTTON_CONFIRM_ACCEPT).click();
                await expect(adminPage.locator(ENTORN_APP_SELECTORS.MODAL_FORM)).toBeHidden();

                await expect(
                    adminPage.locator(
                        ENTORN_APP_SELECTORS.CELL_BY_TEXT(ENTORN_APP_PAYLOAD.AUX_ENTORN_NAME)
                    )
                ).toBeHidden();

                // Hybrid REST verification: ensure 404
                const checkRes = await adminRequest.get(ENTORN_APP_ROUTES.API_ITEM(targetId));
                expect(checkRes.status()).toBe(404);
                suiteContext.clear();

                // LIFO auxiliary teardown (Entorn, then App)
                await suiteContext.cleanupAuxiliaries(adminRequest, audit);
            }
        );
    });
});
