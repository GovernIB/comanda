import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import App from './App';

const mocks = vi.hoisted(() => ({
    baseAppPropsMock: vi.fn(),
    useUserContextMock: vi.fn(),
    useIsUserAdminMock: vi.fn(),
    useIsUserConsultaMock: vi.fn(),
    useIsUserUsuariMock: vi.fn(),
    useThemeMock: vi.fn(),
    entornAppFindMock: vi.fn(),
    dashboardFindMock: vi.fn(),
    useStatsEnabledMock: vi.fn(),
    resourceApiContextMock: {
        baseUrl: 'http://localhost:8080',
        isReady: true,
        indexState: {
            links: {
                getAll: vi.fn(() => [
                    { rel: 'salut' },
                    { rel: 'dashboard' },
                    { rel: 'tasca' },
                    { rel: 'avis' },
                    { rel: 'monitor' },
                    { rel: 'comandaCache' },
                    { rel: 'broker' },
                    { rel: 'alarmaConfig' },
                    { rel: 'app' },
                    { rel: 'appGrup' },
                    { rel: 'entorn' },
                    { rel: 'entornApp' },
                    { rel: 'entornAppHist' },
                    { rel: 'integracio' },
                    { rel: 'dimensio' },
                    { rel: 'indicador' },
                    { rel: 'plantilla' },
                    { rel: 'paleta' },
                    { rel: 'fet' },
                    { rel: 'parametre' },
                ]),
            },
        },
    },
    tMock: vi.fn((selector: any) =>
        selector({
            app: {
                logoTitle: 'Comanda',
            },
            menu: {
                salut: 'Salut',
                estadistiques: 'Estadístiques',
                tasca: 'Tasca',
                avis: 'Avisos',
                versions: 'Versions',
                versionsDescription: 'Descripció versions',
                versionsEntorn: 'Versions entorn',
                entornAppHist: 'Historial versions',
                monitoritzacio: 'Monitorització',
                monitoritzacioDescription: 'Descripció monitorització',
                monitor: 'Monitor',
                monitorDb: 'Monitor de BD',
                monitorRendiment: 'Monitor de rendiment',
                cache: 'Cache',
                broker: 'Broker',
                configuracio: 'Configuració',
                configuracioDescription: 'Descripció configuració',
                app: 'Apps',
                appGrup: 'Grups',
                entorn: 'Entorns',
                alarmaConfig: 'Alarmes',
                integracio: 'Integracions',
                dimensio: 'Dimensions',
                indicador: 'Indicadors',
                widget: 'Widgets',
                plantilla: 'Plantilles',
                paleta: 'Paletes',
                dashboard: 'Dashboards',
                calendari: 'Calendari',
                parametre: 'Paràmetres',
            },
            page: {
                entitats: {
                    title: 'Entitats',
                },
            },
        })
    ),
}));

vi.mock('./components/BaseApp', () => ({
    BaseApp: ({ children, ...props }: { children: React.ReactNode }) => {
        mocks.baseAppPropsMock(props);
        return <div data-testid="base-app">{children}</div>;
    },
}));

vi.mock('./AppRoutes', () => ({
    default: () => <div>AppRoutes mock</div>,
}));

vi.mock('./components/KeepAlive', () => ({
    default: () => <div>KeepAlive mock</div>,
}));

vi.mock('./hooks/useStatsEnabled', () => ({
    default: () => mocks.useStatsEnabledMock(),
}));

vi.mock('./components/UserContext', () => ({
    useUserContext: () => mocks.useUserContextMock(),
    useIsUserAdmin: () => mocks.useIsUserAdminMock(),
    useIsUserConsulta: () => mocks.useIsUserConsultaMock(),
    useIsUserUsuari: () => mocks.useIsUserUsuariMock(),
}));

vi.mock('reactlib', () => ({
    useResourceApiService: (resourceName: string) => {
        if (resourceName === 'entornApp') {
            return {
                isReady: true,
                find: mocks.entornAppFindMock,
            };
        }
        if (resourceName === 'dashboard') {
            return {
                isReady: true,
                find: mocks.dashboardFindMock,
            };
        }
        return {
            isReady: true,
            find: vi.fn().mockResolvedValue({ rows: [] }),
        };
    },
    useResourceApiContext: () => mocks.resourceApiContextMock,
}));

vi.mock('react-i18next', () => ({
    useTranslation: () => ({
        t: (selector: any) =>
            typeof selector === 'function' ? mocks.tMock(selector) : selector,
    }),
    Trans: ({ i18nKey }: { i18nKey: any }) => (
        <>{typeof i18nKey === 'function' ? mocks.tMock(i18nKey) : i18nKey}</>
    ),
}));

vi.mock('@mui/material/styles', () => ({
    useTheme: () => mocks.useThemeMock(),
}));

vi.mock('./assets/goib_logo.svg', () => ({
    default: 'logo-clar',
}));

vi.mock('./assets/goib_logo.png', () => ({
    default: 'logo-fosc',
}));

vi.mock('./assets/COM_DRA_COL.svg?react', () => ({
    default: ({ title }: { title?: string }) => <svg data-testid="comanda-logo" aria-label={title} />,
}));

describe('App', () => {
    beforeEach(() => {
        mocks.useUserContextMock.mockReturnValue({
            user: {
                numElementsPagina: '20',
                estilMenu: 'TEMA',
            },
        });
        mocks.useIsUserAdminMock.mockReturnValue(true);
        mocks.useIsUserConsultaMock.mockReturnValue(false);
        mocks.useIsUserUsuariMock.mockReturnValue(false);
        mocks.useThemeMock.mockReturnValue({
            palette: {
                mode: 'light',
                divider: '#ccc',
                getContrastText: vi.fn(() => '#111'),
            },
        });
        mocks.entornAppFindMock.mockResolvedValue({ rows: [{ id: 1 }] });
        mocks.dashboardFindMock.mockResolvedValue({ rows: [{ id: 1 }] });
        mocks.useStatsEnabledMock.mockReturnValue(true);
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    it('App_quanLusuariEsAdmin_configuraElMenuILaPaginacioPerDefecte', () => {
        // Comprova que l’aplicació passa a BaseApp el menú complet i la paginació derivada de la configuració d’usuari.
        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(screen.getByTestId('base-app')).toBeInTheDocument();
        expect(screen.getByText('KeepAlive mock')).toBeInTheDocument();
        expect(screen.getByText('AppRoutes mock')).toBeInTheDocument();
        expect(props.logo).toBe('logo-clar');
        expect(props.appbarBackgroundColor).toBe('#fff');
        expect(props.availableLanguages).toEqual(['ca', 'es']);
        expect(props.headerMenuEntries).toBeUndefined();
        expect(props.menuEntries).toHaveLength(6);
        expect(props.menuAppearance).toBe('theme');
        expect(props.defaultMuiComponentProps.dataGrid.defaultPaginationModel).toEqual({
            page: 0,
            pageSize: 20,
        });
        expect(props.menuEntries[5].children.some((entry: { id: string }) => entry.id === 'plantilla')).toBe(true);
        expect(props.menuEntries[5].children.some((entry: { id: string }) => entry.id === 'parametre')).toBe(true);
        expect(props.menuEntries[4].description).toBe('Descripció monitorització');
        expect(props.menuEntries[5].description).toBe('Descripció configuració');
        const monitoritzacioChildren = props.menuEntries[4].children;
        expect(monitoritzacioChildren).toEqual(
            expect.arrayContaining([
                expect.objectContaining({
                    id: 'monitorRendiment',
                    title: 'Monitor de rendiment',
                    to: '/monitor-rendiment',
                }),
            ])
        );
    });

    it('App_quanLusuariNoTeRolsFuncionals_mostraElMenuLateralLimitat', async () => {
        // Verifica que un usuari sense rol funcional veu només salut si hi té accés, tasques, avisos i alarmes.
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(false);
        mocks.useIsUserUsuariMock.mockReturnValue(true);

        render(<App />);

        await waitFor(() => {
            const props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
            expect(props.menuEntries.map((entry: { id: string }) => entry.id)).toEqual(['salut', 'tasca', 'avis', 'alarma', 'estadistiques', 'dashboard']);
        });

        expect(mocks.entornAppFindMock).toHaveBeenCalledWith(
            expect.objectContaining({
                namedQueries: ['permis_salut'],
            })
        );
    });

    it('App_quanLusuariEsConsulta_noMostraElMenuSuperior', () => {
        // Verifica que un usuari amb el rol consulta no veu el menú superior.
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(true);
        mocks.useIsUserUsuariMock.mockReturnValue(false);

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(props.headerMenuEntries).toBeUndefined();
        expect(props.menuEntries).toHaveLength(6);
    });

    it('App_quanLusuariNoEstaLlest_noMostraElMenuSuperior', () => {
        // Verifica que si l'usuari no està llest no es mostra cap menú funcional encara.
        mocks.useUserContextMock.mockReturnValue({
            user: null,
        });
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(false);
        mocks.useIsUserUsuariMock.mockReturnValue(false);

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(props.headerMenuEntries).toBeUndefined();
        expect(props.menuEntries).toEqual([]);
    });

    it('App_quanElTemaEsFosc_usaElLogoFoscISenseColorDeFonsFix', () => {
        // Comprova que en tema fosc es fa servir el logo alternatiu i no es força el color blanc a l’appbar.
        mocks.useThemeMock.mockReturnValue({
            palette: {
                mode: 'dark',
                divider: '#222',
                getContrastText: vi.fn(() => '#fff'),
            },
        });
        mocks.useUserContextMock.mockReturnValue({
            user: {
                numElementsPagina: 'AUTOMATIC',
                estilMenu: 'TEMA',
            },
        });

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(props.logo).toBe('logo-fosc');
        expect(props.appbarBackgroundColor).toBeUndefined();
        expect(props.menuAppearance).toBe('theme');
        expect(props.defaultMuiComponentProps.dataGrid.paginationModel).toBeUndefined();
    });

    it('App_quanLusuariEsConsulta_habilitaElMenuSenseOpcionsNomesAdmin', () => {
        // Verifica que el perfil consulta veu el menú lateral però sense les entrades reservades a administració.
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(true);
        mocks.useIsUserUsuariMock.mockReturnValue(false);

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];
        const configuracioChildren = props.menuEntries[5].children;

        expect(props.menuEntries).toHaveLength(6);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'plantilla')).toBe(false);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'parametre')).toBe(false);
        const monitoritzacioChildren = props.menuEntries[4].children;
        expect(monitoritzacioChildren.some((entry: { id: string }) => entry.id === 'monitorRendiment')).toBe(false);
    });

    it('App_quanLusuariEsConsultaSensePermisDisseny_amagaDashboardDeConfiguracio', async () => {
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(true);
        mocks.useIsUserUsuariMock.mockReturnValue(false);
        mocks.entornAppFindMock.mockResolvedValue({ rows: [] });
        mocks.dashboardFindMock.mockResolvedValue({ rows: [] });

        render(<App />);

        await waitFor(() => {
            const props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
            const configuracioChildren = props.menuEntries[5].children;
            expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'dashboard')).toBe(false);
        });
    });

    it('App_quanLusuariTeAccesASalutPeroNoADashboard_amagaDashboardDelMenuLimitat', async () => {
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(false);
        mocks.useIsUserUsuariMock.mockReturnValue(true);
        mocks.entornAppFindMock.mockImplementation(({ namedQueries }: { namedQueries?: string[] }) => {
            if (namedQueries?.includes('permis_salut')) {
                return Promise.resolve({ rows: [{ id: 1 }] });
            }
            return Promise.resolve({ rows: [] });
        });
        mocks.dashboardFindMock.mockResolvedValue({ rows: [] });

        render(<App />);

        await waitFor(() => {
            const props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
            expect(props.menuEntries.map((entry: { id: string }) => entry.id)).toEqual([
                'salut',
                'tasca',
                'avis',
                'alarma',
                'estadistiques',
            ]);
        });
    });

    it('App_quanLusuariNoTeAccesASalut_amagaLentradaSalutDelMenuLimitat', async () => {
        mocks.useIsUserAdminMock.mockReturnValue(false);
        mocks.useIsUserConsultaMock.mockReturnValue(false);
        mocks.useIsUserUsuariMock.mockReturnValue(true);
        mocks.entornAppFindMock.mockResolvedValue({ rows: [] });

        render(<App />);

        await waitFor(() => {
            const props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
            expect(props.menuEntries.map((entry: { id: string }) => entry.id)).toEqual(['tasca', 'avis', 'estadistiques', 'dashboard']);
        });

        expect(mocks.entornAppFindMock).toHaveBeenCalledWith(
            expect.objectContaining({
                namedQueries: ['permis_salut'],
            })
        );
    });

    it('App_quanLesEstadistiquesNoEstanActives_amagaElsMenusRelacionats', () => {
        mocks.useStatsEnabledMock.mockReturnValue(false);

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];
        const configuracioChildren = props.menuEntries[4].children;

        expect(props.menuEntries.map((entry: { id: string }) => entry.id)).toEqual([
            'salut',
            'tasca',
            'avis',
            'monitoritzacio',
            'configuracio',
        ]);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'dimensio')).toBe(false);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'indicador')).toBe(false);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'plantilla')).toBe(false);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'dashboard')).toBe(false);
        expect(configuracioChildren.some((entry: { id: string }) => entry.id === 'calendari')).toBe(false);
    });

    it('App_quanCanviaLaPropietatDEstadistiques_actualitzaElsMenusRelacionats', () => {
        mocks.useStatsEnabledMock.mockReturnValue(false);

        const { rerender } = render(<App />);
        let props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];

        expect(props.menuEntries.map((entry: { id: string }) => entry.id)).not.toContain('estadistiques');

        mocks.useStatsEnabledMock.mockReturnValue(true);
        rerender(<App />);

        props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
        const configuracioChildrenEnabled = props.menuEntries.find((entry: { id: string }) => entry.id === 'configuracio').children;

        expect(props.menuEntries.map((entry: { id: string }) => entry.id)).toContain('estadistiques');
        expect(configuracioChildrenEnabled.some((entry: { id: string }) => entry.id === 'dimensio')).toBe(true);
        expect(configuracioChildrenEnabled.some((entry: { id: string }) => entry.id === 'indicador')).toBe(true);
        expect(configuracioChildrenEnabled.some((entry: { id: string }) => entry.id === 'plantilla')).toBe(true);
        expect(configuracioChildrenEnabled.some((entry: { id: string }) => entry.id === 'dashboard')).toBe(true);
        expect(configuracioChildrenEnabled.some((entry: { id: string }) => entry.id === 'calendari')).toBe(true);

        mocks.useStatsEnabledMock.mockReturnValue(false);
        rerender(<App />);

        props = mocks.baseAppPropsMock.mock.calls[mocks.baseAppPropsMock.mock.calls.length - 1]?.[0];
        const configuracioChildrenDisabled = props.menuEntries.find((entry: { id: string }) => entry.id === 'configuracio').children;

        expect(props.menuEntries.map((entry: { id: string }) => entry.id)).not.toContain('estadistiques');
        expect(configuracioChildrenDisabled.some((entry: { id: string }) => entry.id === 'dimensio')).toBe(false);
        expect(configuracioChildrenDisabled.some((entry: { id: string }) => entry.id === 'indicador')).toBe(false);
        expect(configuracioChildrenDisabled.some((entry: { id: string }) => entry.id === 'plantilla')).toBe(false);
        expect(configuracioChildrenDisabled.some((entry: { id: string }) => entry.id === 'dashboard')).toBe(false);
        expect(configuracioChildrenDisabled.some((entry: { id: string }) => entry.id === 'calendari')).toBe(false);
    });

    it('App_quanLusuariDemanaMenuInvertit_passaLaparençaInvertida', () => {
        mocks.useUserContextMock.mockReturnValue({
            user: {
                numElementsPagina: '20',
                estilMenu: 'TEMA_INVERTIT',
            },
        });

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(props.menuAppearance).toBe('inverse');
    });

    it('App_quanLusuariDemanaMenuDelPeu_passaLaparençaDelPeu', () => {
        mocks.useUserContextMock.mockReturnValue({
            user: {
                numElementsPagina: '20',
                estilMenu: 'PEU',
            },
        });

        render(<App />);

        const props = mocks.baseAppPropsMock.mock.calls[0]?.[0];

        expect(props.menuAppearance).toBe('footer');
    });
});
