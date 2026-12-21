/**
 * COMANDA E2E Test Suite - App Constants & Selectors (Single Source of Truth)
 *
 * Defines centralized routes, locators, and test payloads shared symmetrically
 * between positive assertions (Admin) and negative authorization assertions (Consulta, User).
 */

import { CreatedEntityId, generateTestCode } from '../utils/suiteContext';

/**
 * Unique suite-level test code generated once per execution run.
 * Shared across all sequential tests in `test.describe.serial` (GEN-CREA -> GEN-EDIT -> GEN-FILT -> GEN-ESBO).
 * Strictly <= 16 characters to satisfy JPA `@Size(max = 16)` on `App.codi`.
 */
const SUITE_APP_CODE = generateTestCode('QA_APP', 16);
const SUITE_APP_SUFFIX = SUITE_APP_CODE.replace(/^QA_APP_/, '');
const UNAUTHORIZED_USER_CODE = generateTestCode('QA_USR', 16);
const UNAUTHORIZED_CONSULTA_CODE = generateTestCode('QA_CON', 16);

export const APP_ROUTES = {
    /** Relative page URL for App maintenance grid */
    PAGE: 'app',
    /** Relative page URL for App creation form */
    FORM: 'app/form',
    /** Relative page URL generator for App edit/detail form */
    FORM_ITEM: (id: CreatedEntityId) => `app/form/${id}`,
    /** REST API collection endpoint */
    API: 'api/apps',
    /** REST API unpaged collection endpoint (returns _embedded.apps items) */
    API_LIST_UNPAGED: 'api/apps?page=UNPAGED',
    /**
     * REST API single-item endpoint generator.
     * Strictly requires a validated `CreatedEntityId` to guarantee that tests
     * only ever interact with entities created within the active test lifecycle.
     */
    API_ITEM: (id: CreatedEntityId) => `api/apps/${id}`,
} as const;

export const APP_SELECTORS = {
    /** Visible toolbar heading for the Apps maintenance page (from Toolbar.tsx + translationCa.ts) */
    PAGE_TITLE: 'h6:has-text("Aplicacions")',
    /** Form page heading for creation (from translationCa.ts page.apps.create) */
    FORM_TITLE_CREATE: 'h6:has-text("Crear aplicació")',
    /** Form page heading prefix for modification (from translationCa.ts page.apps.update) */
    FORM_TITLE_EDIT: 'h6:has-text("Modificar aplicació")',
    /** DataGrid main container */
    GRID_CONTAINER: '.MuiDataGrid-root',
    /** Overlay displayed when no rows are available */
    NO_ROWS_OVERLAY: '.MuiDataGrid-overlay',
    /**
     * Action toolbar button to navigate to create form.
     * Rendered by MuiDataCommon -> ToolbarIcon with title=t('datacommon.create.label') ("Crear" in CA/ES, "Create" in EN).
     * Tag-agnostic: supports both <a> (toolbarCreateLink) and <button>.
     */
    BUTTON_CREATE:
        'a[title="Crear"], button[title="Crear"], a[title="Create"], button[title="Create"], [title="Crear"]:has(.material-icons:text-is("add")), [title="Create"]:has(.material-icons:text-is("add")), a[aria-label="Crear"], button[aria-label="Crear"], a[aria-label="Create"], button[aria-label="Create"], [title="Crear"], [title="Create"], [aria-label="Crear"], [aria-label="Create"]',
    /**
     * Row cell identifying an entity by its exact text content or title attribute.
     * Uses `:text-is()` and `[title="..."]` instead of substring `:has-text()`.
     */
    CELL_BY_TEXT: (text: string) =>
        `.MuiDataGrid-cell[title="${text}"], .MuiDataGrid-cell:text-is("${text}")`,
    /** DataGrid row locator */
    ROW: '.MuiDataGrid-row',
    /**
     * Row action button for editing (Admin).
     * Tag-agnostic: supports both <a> (rowUpdateLink) and <button>.
     */
    BUTTON_EDIT:
        '.MuiDataGrid-actionsCell a[title="Modificar"], .MuiDataGrid-actionsCell button[title="Modificar"], .MuiDataGrid-actionsCell a[aria-label="Modificar"], .MuiDataGrid-actionsCell button[aria-label="Modificar"], .MuiDataGrid-actionsCell a[title="Editar"], .MuiDataGrid-actionsCell button[title="Editar"], .MuiDataGrid-actionsCell a[aria-label="Editar"], .MuiDataGrid-actionsCell button[aria-label="Editar"], .MuiDataGrid-actionsCell a[title="Edit"], .MuiDataGrid-actionsCell button[title="Edit"], .MuiDataGrid-actionsCell a[aria-label="Edit"], .MuiDataGrid-actionsCell button[aria-label="Edit"], .MuiDataGrid-actionsCell [title="Modificar"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Edit"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Modificar"], .MuiDataGrid-actionsCell [aria-label="Modificar"], .MuiDataGrid-actionsCell [title="Editar"], .MuiDataGrid-actionsCell [aria-label="Editar"], .MuiDataGrid-actionsCell [title="Edit"], .MuiDataGrid-actionsCell [aria-label="Edit"]',
    /**
     * Row action button for read-only details (Consulta).
     */
    BUTTON_DETAILS:
        '.MuiDataGrid-actionsCell a[title="Detalls"], .MuiDataGrid-actionsCell button[title="Detalls"], .MuiDataGrid-actionsCell a[aria-label="Detalls"], .MuiDataGrid-actionsCell button[aria-label="Detalls"], .MuiDataGrid-actionsCell a[title="Detalles"], .MuiDataGrid-actionsCell button[title="Detalles"], .MuiDataGrid-actionsCell a[aria-label="Detalles"], .MuiDataGrid-actionsCell button[aria-label="Detalles"], .MuiDataGrid-actionsCell a[title="Details"], .MuiDataGrid-actionsCell button[title="Details"], .MuiDataGrid-actionsCell a[aria-label="Details"], .MuiDataGrid-actionsCell button[aria-label="Details"], .MuiDataGrid-actionsCell [title="Detalls"], .MuiDataGrid-actionsCell [aria-label="Detalls"], .MuiDataGrid-actionsCell [title="Detalles"], .MuiDataGrid-actionsCell [aria-label="Detalles"], .MuiDataGrid-actionsCell [title="Details"], .MuiDataGrid-actionsCell [aria-label="Details"]',
    /**
     * Row 3-dots overflow menu trigger in .MuiDataGrid-actionsCell.
     */
    ROW_ACTIONS_MENU_BUTTON:
        '.MuiDataGrid-actionsCell [aria-haspopup="menu"], .MuiDataGrid-actionsCell [aria-label="Més"], .MuiDataGrid-actionsCell [aria-label="Más"], .MuiDataGrid-actionsCell [aria-label="More"], .MuiDataGrid-actionsCell button:has(svg[data-testid="MoreVertIcon"])',
    /**
     * Delete action item inside the opened MUI portal menu (`ul[role="menu"]`).
     */
    MENU_ITEM_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /** Alias for MENU_ITEM_DELETE for backwards compatibility */
    BUTTON_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /**
     * Quick filter search input.
     */
    QUICK_FILTER_INPUT:
        'input[aria-label="Filtre ràpid"], input[aria-label="Filtro rápido"], input[aria-label="Quick filter"]',
    /**
     * Quick filter clear button inside the DataQuickFilter TextField (`title="Filtre ràpid"`).
     */
    QUICK_FILTER_CLEAR:
        '[title="Filtre ràpid"] button:has(.material-icons:text-is("clear")), [title="Filtro rápido"] button:has(.material-icons:text-is("clear")), [title="Quick filter"] button:has(.material-icons:text-is("clear"))',
    /** Form input field: codi */
    FIELD_CODI: 'input[name="codi"]',
    /** Form input field: nom */
    FIELD_NOM: 'input[name="nom"]',
    /** Form input field: descripcio */
    FIELD_DESCRIPCIO: 'textarea[name="descripcio"], input[name="descripcio"]',
    /** Form input field: activa */
    FIELD_ACTIVA: 'input[name="activa"]',
    /**
     * Form toolbar save button on create form (MuiFormContent -> t('form.create.title') = "Crear").
     */
    BUTTON_FORM_SAVE_CREATE:
        '.MuiToolbar-root [title="Crear"]:has(.material-icons:text-is("save")), .MuiToolbar-root [title="Create"]:has(.material-icons:text-is("save")), .MuiToolbar-root a[title="Crear"], .MuiToolbar-root button[title="Crear"], .MuiToolbar-root a[title="Create"], .MuiToolbar-root button[title="Create"], .MuiToolbar-root a:has(.material-icons:text-is("save")), .MuiToolbar-root button:has(.material-icons:text-is("save"))',
    /**
     * Form toolbar save button on update form (MuiFormContent -> t('form.update.title') = "Modificar").
     */
    BUTTON_FORM_SAVE_EDIT:
        '.MuiToolbar-root [title="Modificar"]:has(.material-icons:text-is("save")), .MuiToolbar-root [title="Modify"]:has(.material-icons:text-is("save")), .MuiToolbar-root [title="Update"]:has(.material-icons:text-is("save")), .MuiToolbar-root a[title="Modificar"], .MuiToolbar-root button[title="Modificar"], .MuiToolbar-root a[title="Modify"], .MuiToolbar-root button[title="Modify"], .MuiToolbar-root a[title="Update"], .MuiToolbar-root button[title="Update"], .MuiToolbar-root a:has(.material-icons:text-is("save")), .MuiToolbar-root button:has(.material-icons:text-is("save"))',
    /**
     * Form toolbar back button (MuiFormContent -> t('form.goBack.title') = "Tornar enrere").
     */
    BUTTON_BACK:
        '.MuiToolbar-root a[title="Tornar enrere"], .MuiToolbar-root button[title="Tornar enrere"], .MuiToolbar-root a[title="Volver"], .MuiToolbar-root button[title="Volver"], .MuiToolbar-root a[title="Go back"], .MuiToolbar-root button[title="Go back"], .MuiToolbar-root [title="Tornar enrere"], .MuiToolbar-root [title="Volver"], .MuiToolbar-root [title="Go back"], .MuiToolbar-root a:has(.material-icons:text-is("arrow_back")), .MuiToolbar-root button:has(.material-icons:text-is("arrow_back"))',
    /** Confirmation dialog surface container */
    MODAL_FORM: '.MuiDialog-paper[role="dialog"]',
    /** Form action: Cancel·lar */
    BUTTON_CANCEL:
        '.MuiDialog-root button:has-text("Cancel·lar"), .MuiDialog-root button:has-text("Cancelar"), .MuiDialog-root button:has-text("Cancel")',
    /** Confirmation dialog: Accept / Confirm */
    BUTTON_CONFIRM_ACCEPT:
        '.MuiDialog-root button:has-text("Acceptar"), .MuiDialog-root button:has-text("Aceptar"), .MuiDialog-root button:has-text("Accept")',
    /** Toast notification alert */
    ALERT_SUCCESS: '.MuiAlert-standardSuccess, .MuiAlert-filledSuccess, [role="alert"]',
    /** Loading spinner */
    LOADING_SPINNER: '.MuiCircularProgress-root, [role="progressbar"]',
} as const;

export const APP_PAYLOAD = {
    /** Primary valid test entity code (unique per run, <= 16 chars) */
    VALID_CODE: SUITE_APP_CODE,
    /**
     * Primary valid test entity descriptive name.
     * Uses `SUITE_APP_SUFFIX` instead of full `SUITE_APP_CODE` so `VALID_CODE` is never
     * a substring of `VALID_NAME`.
     */
    VALID_NAME: `Aplicació E2E ${SUITE_APP_SUFFIX}`,
    /** Updated descriptive name for EDIT test */
    UPDATED_NAME: `Aplicació E2E Modificada ${SUITE_APP_SUFFIX}`,
    /** Valid description for form test */
    VALID_DESCRIPCIO: `Descripció aplicació E2E ${SUITE_APP_SUFFIX}`,
    /** Non-existent search token */
    NON_EXISTENT_QUERY: '###NON_EXISTENT###',
    /** Valid creation payload object for REST tests */
    VALID_CREATE: {
        codi: SUITE_APP_CODE,
        nom: `Aplicació E2E ${SUITE_APP_SUFFIX}`,
        descripcio: `Descripció aplicació E2E ${SUITE_APP_SUFFIX}`,
        activa: true,
    },
    /** Dynamic negative-RBAC test payloads */
    UNAUTHORIZED_USER_CREATE: {
        codi: UNAUTHORIZED_USER_CODE,
        nom: 'Fail User App',
        activa: true,
    },
    UNAUTHORIZED_CONSULTA_CREATE: {
        codi: UNAUTHORIZED_CONSULTA_CODE,
        nom: 'Fail Consulta App',
        activa: true,
    },
    /** Valid update payload object for REST tests */
    VALID_UPDATE: {
        nom: `Aplicació E2E Modificada ${SUITE_APP_SUFFIX}`,
    },
} as const;
