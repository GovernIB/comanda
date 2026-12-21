/**
 * COMANDA E2E Test Suite - Entorn Constants & Selectors (Single Source of Truth)
 *
 * Defines centralized routes, locators, and test payloads shared symmetrically
 * between positive assertions (Admin) and negative authorization assertions (Consulta, User).
 */

import { CreatedEntityId, generateTestCode } from '../utils/suiteContext';

/**
 * Unique suite-level test code generated once per execution run.
 * Shared across all sequential tests in `test.describe.serial` (GEN-CREA -> GEN-EDIT -> GEN-FILT -> GEN-ESBO).
 * Strictly <= 16 characters to satisfy JPA `@Size(max = 16)` on `Entorn.codi`.
 */
const SUITE_ENTORN_CODE = generateTestCode('QA_ENT', 16);
const SUITE_ENTORN_SUFFIX = SUITE_ENTORN_CODE.replace(/^QA_ENT_/, '');
const UNAUTHORIZED_USER_CODE = generateTestCode('QA_USR', 16);
const UNAUTHORIZED_CONSULTA_CODE = generateTestCode('QA_CON', 16);

export const ENTORN_ROUTES = {
    /** Relative page URL for Entorn maintenance */
    PAGE: 'entorn',
    /** REST API collection endpoint (returns HAL links/templates only when called without pagination) */
    API: 'api/entorns',
    /** REST API unpaged collection endpoint (returns _embedded.entorns items) */
    API_LIST_UNPAGED: 'api/entorns?page=UNPAGED',
    /**
     * REST API single-item endpoint generator.
     * Strictly requires a validated `CreatedEntityId` to guarantee that tests
     * only ever interact with entities created within the active test lifecycle.
     */
    API_ITEM: (id: CreatedEntityId) => `api/entorns/${id}`,
} as const;

export const ENTORN_SELECTORS = {
    /** Visible toolbar heading for the Entorns maintenance page (from Toolbar.tsx + translationCa.ts) */
    PAGE_TITLE: 'h6:has-text("Entorns")',
    /** DataGrid main container */
    GRID_CONTAINER: '.MuiDataGrid-root',
    /** Overlay displayed when no rows are available */
    NO_ROWS_OVERLAY: '.MuiDataGrid-overlay',
    /**
     * Action toolbar button to create a new resource.
     * Rendered by MuiDataCommon -> ToolbarIcon with title=t('datacommon.create.label') ("Crear" in CA/ES, "Create" in EN).
     * Tag-agnostic: supports both <a> (when linkTo configured) and <button> (when onClick dialog configured).
     */
    BUTTON_CREATE:
        'a[title="Crear"], button[title="Crear"], a[title="Create"], button[title="Create"], [title="Crear"]:has(.material-icons:text-is("add")), [title="Create"]:has(.material-icons:text-is("add")), a[aria-label="Crear"], button[aria-label="Crear"], a[aria-label="Create"], button[aria-label="Create"], [title="Crear"], [title="Create"], [aria-label="Crear"], [aria-label="Create"]',
    /**
     * Row cell identifying an entity by its exact text content or title attribute.
     * Uses `:text-is()` and `[title="..."]` instead of substring `:has-text()` to prevent
     * Playwright strict-mode violations when multiple cells in the same row share substrings.
     */
    CELL_BY_TEXT: (text: string) =>
        `.MuiDataGrid-cell[title="${text}"], .MuiDataGrid-cell:text-is("${text}")`,
    /** DataGrid row locator */
    ROW: '.MuiDataGrid-row',
    /**
     * Row action button for editing (Admin).
     * Rendered by MuiDataCommon -> GridActionsCellItem with label=t('datacommon.edit.label') ("Modificar" / "Editar" / "Edit").
     * Tag-agnostic: supports both <a> and <button>.
     */
    BUTTON_EDIT:
        '.MuiDataGrid-actionsCell a[title="Modificar"], .MuiDataGrid-actionsCell button[title="Modificar"], .MuiDataGrid-actionsCell a[aria-label="Modificar"], .MuiDataGrid-actionsCell button[aria-label="Modificar"], .MuiDataGrid-actionsCell a[title="Editar"], .MuiDataGrid-actionsCell button[title="Editar"], .MuiDataGrid-actionsCell a[aria-label="Editar"], .MuiDataGrid-actionsCell button[aria-label="Editar"], .MuiDataGrid-actionsCell a[title="Edit"], .MuiDataGrid-actionsCell button[title="Edit"], .MuiDataGrid-actionsCell a[aria-label="Edit"], .MuiDataGrid-actionsCell button[aria-label="Edit"], .MuiDataGrid-actionsCell [title="Modificar"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Edit"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Modificar"], .MuiDataGrid-actionsCell [aria-label="Modificar"], .MuiDataGrid-actionsCell [title="Editar"], .MuiDataGrid-actionsCell [aria-label="Editar"], .MuiDataGrid-actionsCell [title="Edit"], .MuiDataGrid-actionsCell [aria-label="Edit"]',
    /**
     * Row action button for read-only details (Consulta).
     * Rendered by MuiDataCommon -> GridActionsCellItem with label=t('datacommon.details.label') ("Detalls" / "Detalles" / "Details").
     * Tag-agnostic: supports both <a> and <button>.
     */
    BUTTON_DETAILS:
        '.MuiDataGrid-actionsCell a[title="Detalls"], .MuiDataGrid-actionsCell button[title="Detalls"], .MuiDataGrid-actionsCell a[aria-label="Detalls"], .MuiDataGrid-actionsCell button[aria-label="Detalls"], .MuiDataGrid-actionsCell a[title="Detalles"], .MuiDataGrid-actionsCell button[title="Detalles"], .MuiDataGrid-actionsCell a[aria-label="Detalles"], .MuiDataGrid-actionsCell button[aria-label="Detalles"], .MuiDataGrid-actionsCell a[title="Details"], .MuiDataGrid-actionsCell button[title="Details"], .MuiDataGrid-actionsCell a[aria-label="Details"], .MuiDataGrid-actionsCell button[aria-label="Details"], .MuiDataGrid-actionsCell [title="Detalls"], .MuiDataGrid-actionsCell [aria-label="Detalls"], .MuiDataGrid-actionsCell [title="Detalles"], .MuiDataGrid-actionsCell [aria-label="Detalles"], .MuiDataGrid-actionsCell [title="Details"], .MuiDataGrid-actionsCell [aria-label="Details"]',
    /**
     * Row 3-dots overflow menu trigger in .MuiDataGrid-actionsCell.
     * Opened to access actions configured with `showInMenu: true` (such as Delete).
     * Absent when `rowHideDeleteButton={true}` (e.g., COM_CONSULTA) and no other menu actions exist.
     */
    ROW_ACTIONS_MENU_BUTTON:
        '.MuiDataGrid-actionsCell [aria-haspopup="menu"], .MuiDataGrid-actionsCell [aria-label="Més"], .MuiDataGrid-actionsCell [aria-label="Más"], .MuiDataGrid-actionsCell [aria-label="More"], .MuiDataGrid-actionsCell button:has(svg[data-testid="MoreVertIcon"])',
    /**
     * Delete action item inside the opened MUI portal menu (`ul[role="menu"]`).
     * Rendered by MuiDataCommon with `showInMenu: true` and label=t('datacommon.delete.label') ("Esborrar" / "Borrar" / "Delete")
     * and icon <Icon>delete</Icon>.
     */
    MENU_ITEM_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /** Alias for MENU_ITEM_DELETE for backwards compatibility */
    BUTTON_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /**
     * Quick filter search input.
     * Rendered by DataQuickFilter.tsx with slotProps.htmlInput['aria-label'] = t('datacommon.quickfilter.label') ("Filtre ràpid").
     */
    QUICK_FILTER_INPUT:
        'input[aria-label="Filtre ràpid"], input[aria-label="Filtro rápido"], input[aria-label="Quick filter"]',
    /**
     * Quick filter clear button inside the DataQuickFilter TextField (`title="Filtre ràpid"`).
     * Contains `<span class="material-icons">clear</span>`.
     */
    QUICK_FILTER_CLEAR:
        '[title="Filtre ràpid"] button:has(.material-icons:text-is("clear")), [title="Filtro rápido"] button:has(.material-icons:text-is("clear")), [title="Quick filter"] button:has(.material-icons:text-is("clear"))',
    /**
     * Modal dialog surface container.
     * Note: In MUI Dialog, `.MuiDialog-root` is the Modal backdrop wrapper (`role="presentation"`),
     * whereas the inner `.MuiDialog-paper` carries `role="dialog"`.
     */
    MODAL_FORM: '.MuiDialog-paper[role="dialog"]',
    /** Form input field: codi */
    FIELD_CODI: 'input[name="codi"]',
    /** Form input field: nom */
    FIELD_NOM: 'input[name="nom"]',
    /** Form action: Save / Desar / Guardar (DialogButtons.tsx -> t('dialog.save.label')) */
    BUTTON_SAVE:
        '.MuiDialog-root button:has-text("Desar"), .MuiDialog-root button:has-text("Guardar"), .MuiDialog-root button:has-text("Save")',
    /** Form action: Cancel·lar (DialogButtons.tsx -> t('dialog.cancel.label')) */
    BUTTON_CANCEL:
        '.MuiDialog-root button:has-text("Cancel·lar"), .MuiDialog-root button:has-text("Cancelar"), .MuiDialog-root button:has-text("Cancel")',
    /** Confirmation dialog: Accept / Confirm (DialogButtons.tsx -> t('dialog.accept.label')) */
    BUTTON_CONFIRM_ACCEPT:
        '.MuiDialog-root button:has-text("Acceptar"), .MuiDialog-root button:has-text("Aceptar"), .MuiDialog-root button:has-text("Accept")',
    /** Toast notification alert */
    ALERT_SUCCESS: '.MuiAlert-standardSuccess, .MuiAlert-filledSuccess, [role="alert"]',
    /** Loading spinner */
    LOADING_SPINNER: '.MuiCircularProgress-root, [role="progressbar"]',
} as const;

export const ENTORN_PAYLOAD = {
    /** Primary valid test entity code (unique per run, <= 16 chars) */
    VALID_CODE: SUITE_ENTORN_CODE,
    /**
     * Primary valid test entity descriptive name.
     * Uses `SUITE_ENTORN_SUFFIX` instead of full `SUITE_ENTORN_CODE` so `VALID_CODE` is never
     * a substring of `VALID_NAME` (avoiding multi-cell substring collisions in the DataGrid row).
     */
    VALID_NAME: `Entorn E2E ${SUITE_ENTORN_SUFFIX}`,
    /** Updated descriptive name for EDIT test */
    UPDATED_NAME: `Entorn E2E Modificat ${SUITE_ENTORN_SUFFIX}`,
    /** Dynamic negative-RBAC test payloads */
    UNAUTHORIZED_USER_CREATE: { codi: UNAUTHORIZED_USER_CODE, nom: 'Fail User' },
    UNAUTHORIZED_CONSULTA_CREATE: { codi: UNAUTHORIZED_CONSULTA_CODE, nom: 'Fail Consulta' },
    /** Non-existent search token */
    NON_EXISTENT_QUERY: '###NON_EXISTENT###',
} as const;
