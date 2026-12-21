/**
 * COMANDA E2E Test Suite - EntornApp Constants & Selectors (Single Source of Truth)
 *
 * Defines centralized routes, locators, and test payloads shared symmetrically
 * between positive assertions (Admin) and negative authorization assertions (Consulta, User).
 */

import { CreatedEntityId, generateTestCode } from '../utils/suiteContext';

/**
 * Unique suite-level codes generated once per execution run.
 * EntornApp requires pre-existing auxiliary App and Entorn entities.
 */
const SUITE_AUX_APP_CODE = generateTestCode('QA_APP', 16);
const SUITE_AUX_APP_SUFFIX = SUITE_AUX_APP_CODE.replace(/^QA_APP_/, '');

const SUITE_AUX_ENTORN_CODE = generateTestCode('QA_ENT', 16);
const SUITE_AUX_ENTORN_SUFFIX = SUITE_AUX_ENTORN_CODE.replace(/^QA_ENT_/, '');

export const ENTORN_APP_ROUTES = {
    /** Form page for parent App holding the EntornApp tab */
    PAGE_APP_FORM: (appId: CreatedEntityId) => `app/form/${appId}`,
    /** REST API collection endpoint */
    API: 'api/entornApps',
    /** REST API unpaged collection endpoint */
    API_LIST_UNPAGED: 'api/entornApps?page=UNPAGED',
    /**
     * REST API single-item endpoint generator.
     * Strictly requires a validated `CreatedEntityId`.
     */
    API_ITEM: (id: CreatedEntityId) => `api/entornApps/${id}`,
    /** Auxiliary App endpoints */
    API_APPS: 'api/apps',
    API_APPS_LIST_UNPAGED: 'api/apps?page=UNPAGED',
    API_APP_ITEM: (id: CreatedEntityId) => `api/apps/${id}`,
    /** Auxiliary Entorn endpoints */
    API_ENTORNS: 'api/entorns',
    API_ENTORNS_LIST_UNPAGED: 'api/entorns?page=UNPAGED',
    API_ENTORN_ITEM: (id: CreatedEntityId) => `api/entorns/${id}`,
} as const;

export const ENTORN_APP_SELECTORS = {
    /** Tab button for Entorns de l'aplicació in AppForm (from translationCa.ts page.apps.entornApp) */
    TAB_ENTORNS:
        '[role="tab"]:has-text("Entorns de l\'aplicació"), [role="tab"]:has-text("App environments"), [role="tab"]:has-text("Entornos de la aplicación")',
    /** Visible toolbar heading for the Entorns DataGrid (from translationCa.ts page.appsEntorns.title) */
    GRID_TITLE: 'h6:has-text("Entorns")',
    /** DataGrid main container */
    GRID_CONTAINER: '.MuiDataGrid-root',
    /** Overlay displayed when no rows are available */
    NO_ROWS_OVERLAY: '.MuiDataGrid-overlay',
    /**
     * Action toolbar button to create a new resource on the DataGrid.
     */
    BUTTON_CREATE:
        'a[title="Crear"], button[title="Crear"], a[title="Create"], button[title="Create"], [title="Crear"]:has(.material-icons:text-is("add")), [title="Create"]:has(.material-icons:text-is("add")), a[aria-label="Crear"], button[aria-label="Crear"], a[aria-label="Create"], button[aria-label="Create"], [title="Crear"], [title="Create"], [aria-label="Crear"], [aria-label="Create"]',
    /**
     * Row cell identifying an entity by its exact text content or title attribute.
     */
    CELL_BY_TEXT: (text: string) =>
        `.MuiDataGrid-cell[title="${text}"], .MuiDataGrid-cell:text-is("${text}")`,
    /** DataGrid row locator */
    ROW: '.MuiDataGrid-row',
    /** Row action button for editing (Admin) */
    BUTTON_EDIT:
        '.MuiDataGrid-actionsCell a[title="Modificar"], .MuiDataGrid-actionsCell button[title="Modificar"], .MuiDataGrid-actionsCell a[aria-label="Modificar"], .MuiDataGrid-actionsCell button[aria-label="Modificar"], .MuiDataGrid-actionsCell a[title="Editar"], .MuiDataGrid-actionsCell button[title="Editar"], .MuiDataGrid-actionsCell a[aria-label="Editar"], .MuiDataGrid-actionsCell button[aria-label="Editar"], .MuiDataGrid-actionsCell a[title="Edit"], .MuiDataGrid-actionsCell button[title="Edit"], .MuiDataGrid-actionsCell a[aria-label="Edit"], .MuiDataGrid-actionsCell button[aria-label="Edit"], .MuiDataGrid-actionsCell [title="Modificar"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Edit"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Modificar"], .MuiDataGrid-actionsCell [aria-label="Modificar"], .MuiDataGrid-actionsCell [title="Editar"], .MuiDataGrid-actionsCell [aria-label="Editar"], .MuiDataGrid-actionsCell [title="Edit"], .MuiDataGrid-actionsCell [aria-label="Edit"]',
    /** Row action button for read-only details (Consulta) */
    BUTTON_DETAILS:
        '.MuiDataGrid-actionsCell a[title="Detalls"], .MuiDataGrid-actionsCell button[title="Detalls"], .MuiDataGrid-actionsCell a[aria-label="Detalls"], .MuiDataGrid-actionsCell button[aria-label="Detalls"], .MuiDataGrid-actionsCell a[title="Detalles"], .MuiDataGrid-actionsCell button[title="Detalles"], .MuiDataGrid-actionsCell a[aria-label="Detalles"], .MuiDataGrid-actionsCell button[aria-label="Detalles"], .MuiDataGrid-actionsCell a[title="Details"], .MuiDataGrid-actionsCell button[title="Details"], .MuiDataGrid-actionsCell a[aria-label="Details"], .MuiDataGrid-actionsCell button[aria-label="Details"], .MuiDataGrid-actionsCell [title="Detalls"], .MuiDataGrid-actionsCell [aria-label="Detalls"], .MuiDataGrid-actionsCell [title="Detalles"], .MuiDataGrid-actionsCell [aria-label="Detalles"], .MuiDataGrid-actionsCell [title="Details"], .MuiDataGrid-actionsCell [aria-label="Details"]',
    /** Row 3-dots overflow menu trigger in .MuiDataGrid-actionsCell */
    ROW_ACTIONS_MENU_BUTTON:
        '.MuiDataGrid-actionsCell [aria-haspopup="menu"], .MuiDataGrid-actionsCell [aria-label="Més"], .MuiDataGrid-actionsCell [aria-label="Más"], .MuiDataGrid-actionsCell [aria-label="More"], .MuiDataGrid-actionsCell button:has(svg[data-testid="MoreVertIcon"])',
    /** Delete action item inside the opened MUI portal menu (`ul[role="menu"]`) */
    MENU_ITEM_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /** Alias for backwards compatibility */
    BUTTON_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /** Quick filter search input */
    QUICK_FILTER_INPUT:
        'input[aria-label="Filtre ràpid"], input[aria-label="Filtro rápido"], input[aria-label="Quick filter"]',
    /** Quick filter clear button inside the DataQuickFilter TextField (`title="Filtre ràpid"`) */
    QUICK_FILTER_CLEAR:
        '[title="Filtre ràpid"] button:has(.material-icons:text-is("clear")), [title="Filtro rápido"] button:has(.material-icons:text-is("clear")), [title="Quick filter"] button:has(.material-icons:text-is("clear"))',
    /** Modal dialog surface container */
    MODAL_FORM: '.MuiDialog-paper[role="dialog"]',
    /** Form Autocomplete input field: entorn */
    FIELD_ENTORN_INPUT:
        '.MuiDialog-paper .MuiAutocomplete-root input, .MuiDialog-paper input[role="combobox"]',
    /** Form Autocomplete listbox container in portal */
    AUTOCOMPLETE_LISTBOX: 'ul[role="listbox"], [role="listbox"]',
    /** Autocomplete option matcher */
    AUTOCOMPLETE_OPTION: (text: string) =>
        `li[role="option"]:text-is("${text}"), [role="option"]:text-is("${text}"), li[role="option"]:has-text("${text}"), [role="option"]:has-text("${text}")`,
    /** Form input field: activa */
    FIELD_ACTIVA: '.MuiDialog-paper input[name="activa"]',
    /** Form input field: infoUrl */
    FIELD_INFO_URL: '.MuiDialog-paper input[name="infoUrl"]',
    /** Form input field: salutUrl */
    FIELD_SALUT_URL: '.MuiDialog-paper input[name="salutUrl"]',
    /** Form input field: logsUrl */
    FIELD_LOGS_URL: '.MuiDialog-paper input[name="logsUrl"]',
    /** Form action: Save / Desar / Guardar */
    BUTTON_SAVE:
        '.MuiDialog-root button:has-text("Desar"), .MuiDialog-root button:has-text("Guardar"), .MuiDialog-root button:has-text("Save")',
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

export const ENTORN_APP_PAYLOAD = {
    /** Auxiliary App code and name */
    AUX_APP_CODE: SUITE_AUX_APP_CODE,
    AUX_APP_NAME: `App Aux ${SUITE_AUX_APP_SUFFIX}`,
    /** Auxiliary Entorn code and name */
    AUX_ENTORN_CODE: SUITE_AUX_ENTORN_CODE,
    AUX_ENTORN_NAME: `Entorn Aux ${SUITE_AUX_ENTORN_SUFFIX}`,
    /** Valid URLs satisfying JPA `@URL` and `@NotNull` on EntornApp */
    VALID_INFO_URL: 'https://example.com/api/info',
    VALID_SALUT_URL: 'https://example.com/api/salut',
    UPDATED_SALUT_URL: 'https://example.com/api/salut-modificat',
    /** Non-existent search token for negative filter test */
    NON_EXISTENT_QUERY: '###NON_EXISTENT###',
} as const;
