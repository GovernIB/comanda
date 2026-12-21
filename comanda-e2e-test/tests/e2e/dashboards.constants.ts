/**
 * COMANDA E2E Test Suite - Dashboards Constants & Selectors (Single Source of Truth)
 *
 * Defines centralized routes, locators, and test payloads shared symmetrically
 * between positive assertions (Admin) and negative authorization assertions (Consulta, User).
 */

import { CreatedEntityId, generateTestCode } from '../utils/suiteContext';

/**
 * Unique suite-level test code generated once per execution run.
 * Shared across all sequential tests in `test.describe.serial` (GEN-CREA -> GEN-EDIT -> GEN-FILT -> GEN-ESBO).
 * Strictly <= 64 characters to satisfy JPA `@Size(max = 64)` on `Dashboard.titol`.
 */
const SUITE_DASHBOARD_CODE = generateTestCode('QA_DSH', 64);
const SUITE_DASHBOARD_SUFFIX = SUITE_DASHBOARD_CODE.replace(/^QA_DSH_/, '');
const UNAUTHORIZED_USER_TITLE = generateTestCode('QA_USR', 64);
const UNAUTHORIZED_CONSULTA_TITLE = generateTestCode('QA_CON', 64);

export const DASHBOARD_ROUTES = {
    /** Relative page URL for Dashboards management */
    PAGE: 'dashboard',
    /** Relative page URL for Statistics view */
    PAGE_ESTADISTIQUES: 'estadistiques',
    /** REST API collection endpoint */
    API: 'api/dashboards',
    /** REST API unpaged collection endpoint (returns _embedded.dashboards items) */
    API_LIST_UNPAGED: 'api/dashboards?page=UNPAGED',
    /**
     * REST API single-item endpoint generator.
     * Strictly requires a validated `CreatedEntityId` to guarantee that tests
     * only ever interact with entities created within the active test lifecycle.
     */
    API_ITEM: (id: CreatedEntityId) => `api/dashboards/${id}`,
} as const;

export const DASHBOARD_SELECTORS = {
    /** Visible toolbar heading for Dashboards maintenance page (from EstadisticaDashboards.tsx + translationCa.ts) */
    PAGE_TITLE: 'h6:has-text("Taulers de control")',
    /** DataGrid main container */
    GRID_CONTAINER: '.MuiDataGrid-root',
    /** Overlay displayed when no rows are available */
    NO_ROWS_OVERLAY: '.MuiDataGrid-overlay',
    /** Action toolbar button to create a new resource */
    BUTTON_CREATE:
        'a[title="Crear"], button[title="Crear"], a[title="Create"], button[title="Create"], [title="Crear"]:has(.material-icons:text-is("add")), [title="Create"]:has(.material-icons:text-is("add")), a[aria-label="Crear"], button[aria-label="Crear"], a[aria-label="Create"], button[aria-label="Create"], [title="Crear"], [title="Create"], [aria-label="Crear"], [aria-label="Create"]',
    /** Toolbar import button (visible only for COM_ADMIN) */
    BUTTON_IMPORT:
        'button[title="Importar tauler"], [title="Importar tauler"]:has(.material-icons:text-is("upload")), button:has(.material-icons:text-is("upload"))',
    /** Row cell identifying an entity by its exact text content or title attribute */
    CELL_BY_TEXT: (text: string) =>
        `.MuiDataGrid-cell[title="${text}"], .MuiDataGrid-cell:text-is("${text}")`,
    /** DataGrid row locator */
    ROW: '.MuiDataGrid-row',
    /** Row action button for editing (Admin: label="Editar", clickShowUpdateDialog=true) */
    BUTTON_EDIT:
        '.MuiDataGrid-actionsCell button[title="Editar"], .MuiDataGrid-actionsCell a[title="Editar"], .MuiDataGrid-actionsCell [aria-label="Editar"], .MuiDataGrid-actionsCell [title="Editar"]:has(.material-icons:text-is("edit")), .MuiDataGrid-actionsCell [title="Editar"]',
    /** Row action button for visual designer view */
    BUTTON_DASHBOARD_VIEW:
        '.MuiDataGrid-actionsCell button[title="Anar al tauler de control"], .MuiDataGrid-actionsCell a[title="Anar al tauler de control"], .MuiDataGrid-actionsCell [aria-label="Anar al tauler de control"]',
    /** Row 3-dots overflow menu trigger in .MuiDataGrid-actionsCell */
    ROW_ACTIONS_MENU_BUTTON:
        '.MuiDataGrid-actionsCell [aria-haspopup="menu"], .MuiDataGrid-actionsCell [aria-label="Més"], .MuiDataGrid-actionsCell [aria-label="Más"], .MuiDataGrid-actionsCell [aria-label="More"], .MuiDataGrid-actionsCell button:has(svg[data-testid="MoreVertIcon"])',
    /** Delete action item inside the opened MUI portal menu */
    MENU_ITEM_DELETE:
        '[role="menuitem"]:has(.material-icons:text-is("delete")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Esborrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Borrar")), [role="menuitem"]:has(.MuiListItemText-primary:text-is("Delete")), [role="menuitem"]:has(:text-is("Esborrar")), [role="menuitem"]:has(:text-is("Borrar")), [role="menuitem"]:has(:text-is("Delete"))',
    /** Alias for MENU_ITEM_DELETE */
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
    /** Form input field: titol */
    FIELD_TITOL: 'input[name="titol"]',
    /** Form input field: descripcio */
    FIELD_DESCRIPCIO: 'input[name="descripcio"], textarea[name="descripcio"]',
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
    /** Row action button for permissions manager */
    BUTTON_PERMISOS:
        'button[title="Permisos"], [title="Permisos"]:has(.material-icons:text-is("lock"))',
} as const;

export const DASHBOARD_PAYLOAD = {
    /** Primary valid test entity code/title (unique per run, <= 64 chars) */
    VALID_CODE: SUITE_DASHBOARD_CODE,
    VALID_TITLE: SUITE_DASHBOARD_CODE,
    /**
     * Primary valid test entity descriptive text.
     * Uses `SUITE_DASHBOARD_SUFFIX` instead of full `SUITE_DASHBOARD_CODE`.
     */
    VALID_DESCRIPTION: `Descripcio Dashboard E2E ${SUITE_DASHBOARD_SUFFIX}`,
    /** Updated descriptive text for EDIT test */
    UPDATED_DESCRIPTION: `Descripcio Modificada E2E ${SUITE_DASHBOARD_SUFFIX}`,
    /** Dynamic negative-RBAC test payloads */
    UNAUTHORIZED_USER_CREATE: { titol: UNAUTHORIZED_USER_TITLE, descripcio: 'Fail User' },
    UNAUTHORIZED_CONSULTA_CREATE: { titol: UNAUTHORIZED_CONSULTA_TITLE, descripcio: 'Fail Consulta' },
    /** Non-existent search token */
    NON_EXISTENT_QUERY: '###NON_EXISTENT###',
} as const;
