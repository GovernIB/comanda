import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import userEvent from '@testing-library/user-event';
import SalutAppInfo, { getColorForPercentage } from './SalutAppInfo';

const mocks = vi.hoisted(() => ({
    useIsUserAdminMock: vi.fn(),
    artifactReportMock: vi.fn(),
    iniciaDescargaCSVMock: vi.fn(),
    temporalMessageShowMock: vi.fn(),
}));

const translations = {
    common: {
        error: 'Error',
    },
    page: {
        salut: {
            appInfoTitle: 'Informació de salut',
            nd: 'N/D',
            tabs: {
                entorn: 'Entorn',
                estatActual: 'Estat actual',
                integracions: 'Integracions',
                historic: 'Històric',
                historicEstat: "Històric d'estat",
                historicVersions: 'Històric de versions',
                logs: 'Logs',
            },
            info: {
                title: 'Informació d entorn',
                versio: 'Versió',
                revisio: 'Revisió',
                data: 'Data',
                refresh: 'Refrescar informació',
                noInfo: 'No hi ha informació de salut',
                downAlert: 'La petició de salut ha fallat',
                bdEstat: 'Estat BD',
                appLatencia: 'Latència app',
                darreraDataInfo1: "L'aplicació va deixar d'estar operativa el ",
                darreraDataInfoHora: " a les ",
                darreraDataInfoHores: " hores",
                darreraDataInfo2: "Estat anterior: ",
                jdk: {
                    versio: 'Versió JDK',
                },
            },
            contexts: {
                title: 'Contexts',
                noInfo: 'Sense contexts',
                column: {
                    nom: 'Nom',
                    path: 'Path',
                    api: 'API',
                },
            },
            missatges: {
                title: 'Missatges',
                noInfo: 'Sense missatges',
                column: {
                    data: 'Data',
                    nivell: 'Nivell',
                    missatge: 'Missatge',
                },
            },
            manuals: {
                title: 'Manuals',
            },
            detalls: {
                title: 'Detalls',
                noInfo: 'Sense detalls',
            },
            subsistemes: {
                title: 'Subsistemes',
                noInfo: 'Sense subsistemes',
                subsistemaDownCount: 'Subsistemes avall',
                column: {
                    codi: 'Codi',
                    nom: 'Nom',
                    estat: 'Estat',
                    peticionsTotals: 'Totals',
                    tempsMigTotal: 'Temps mig total',
                    peticionsPeriode: 'Període',
                    tempsMigPeriode: 'Temps mig període',
                },
                filter: {
                    estat: 'Filtrar per estat',
                },
                noResults: 'Cap subsistema coincideix amb els filtres',
            },
            integracions: {
                title: 'Integracions',
                noInfo: 'Sense integracions',
                integracioDownCount: 'Integracions avall',
                column: {
                    nom: 'Nom',
                    estat: 'Estat',
                    peticionsTotals: 'Totals',
                    tempsMigTotal: 'Temps mig total',
                    peticionsPeriode: 'Període',
                    tempsMigPeriode: 'Temps mig període',
                },
                filter: {
                    estat: 'Filtrar per estat',
                },
                noResults: 'Cap integració coincideix amb els filtres',
            },
            estats: {
                title: 'Estats',
            },
            estatLatencia: {
                noInfo: 'Sense històric',
            },
            latencia: {
                title: 'Latència',
            },
            historicEstat: {
                title: "Històric d'estat",
                noInfo: "No hi ha canvis d'estat registrats",
                exportCsv: 'Exportar',
                exportSuccess: 'Arxiu descarregat correctament',
                column: {
                    dataInici: 'Data d\'inici',
                    dataFi: 'Data de fi',
                    appEstat: 'Estat',
                },
            },
            memoria: {
                title: 'Memòria',
                espaiMeoria: 'Memòria emprada: {{disp}} / {{total}}',
                espaiDisc: 'Disc emprat: {{disp}} / {{total}}',
            },
            historicVersions: {
                title: 'Històric de versions',
                noInfo: 'Sense canvis de versions',
                column: {
                    data: 'Data',
                    versio: 'Versió',
                    revisio: 'Revisió',
                },
            },
        },
    },
    enum: {
        appEstat: {
            UP: { title: 'UP', tooltip: 'UP' },
            WARN: { title: 'WARN', tooltip: 'WARN' },
            DEGRADED: { title: 'DEGRADED', tooltip: 'DEGRADED' },
            DOWN: { title: 'DOWN', tooltip: 'DOWN' },
            MAINTENANCE: { title: 'MAINTENANCE', tooltip: 'MAINTENANCE' },
            UNKNOWN: { title: 'UNKNOWN', tooltip: 'UNKNOWN' },
            ERROR: { title: 'ERROR', tooltip: 'ERROR' },
        },
    },
};

vi.mock('react-i18next', () => ({
    useTranslation: () => ({
        t: (selector: any) => (typeof selector === 'function' ? selector(translations) : selector),
    }),
    Trans: ({ i18nKey, values }: { i18nKey: any; values?: any }) => {
        let text = typeof i18nKey === 'function' ? i18nKey(translations) : i18nKey;
        if (values) {
            Object.keys(values).forEach((key) => {
                text = text.replace(`{{${key}}}`, values[key]);
            });
        }
        return <>{text}</>;
    },
}));

vi.mock('reactlib', () => ({
    dateFormatLocale: (value: string) => `format:${value}`,
    timeFormatLocale: (value: string) => `time:${value}`,
    useBaseAppContext: () => ({
        t: (key: string) => key,
        temporalMessageShow: mocks.temporalMessageShowMock,
    }),
    useResourceApiService: () => ({
        artifactReport: mocks.artifactReportMock,
    }),
}));

vi.mock('../../util/commonsActions.ts', () => ({
    iniciaDescargaCSV: mocks.iniciaDescargaCSVMock,
}));

vi.mock('react-error-boundary', () => ({
    ErrorBoundary: ({
        children,
        fallback,
    }: {
        children: React.ReactNode;
        fallback: React.ReactNode;
    }) => <>{children ?? fallback}</>,
}));

vi.mock('@mui/x-charts', () => ({
    ChartContainer: ({ children }: { children: React.ReactNode }) => (
        <div data-testid="chart-container">{children}</div>
    ),
    ChartsTooltip: () => <div data-testid="charts-tooltip">Tooltip</div>,
    ChartsXAxis: () => <div data-testid="charts-x-axis">XAxis</div>,
    ChartsYAxis: () => <div data-testid="charts-y-axis">YAxis</div>,
    LinePlot: () => <div data-testid="line-plot">LinePlot</div>,
}));

vi.mock('@mui/x-charts/LineChart', () => ({
    MarkPlot: () => <div data-testid="mark-plot">MarkPlot</div>,
}));

vi.mock('../../components/salut/UpdownBarChart', () => ({
    default: () => <div data-testid="updown-bar-chart">UpdownBarChart</div>,
}));

vi.mock('../../components/salut/ResponsiveCardTable', () => ({
    default: ({
        title,
        tableSections,
        actions,
    }: {
        title: string;
        tableSections: Array<{ id: string; headerName: string; cellContent: React.ReactNode }>;
        actions?: React.ReactNode;
    }) => (
        <section>
            <h2>{title}</h2>
            {actions}
            {tableSections.map((section) => (
                <div key={section.id}>
                    <span>{section.headerName}</span>
                    <div>{section.cellContent}</div>
                </div>
            ))}
        </section>
    ),
}));

vi.mock('../../components/salut/SalutItemStateChip.tsx', () => ({
    ItemStateChip: ({ salutStatEnum }: { salutStatEnum?: string }) => (
        <span>{salutStatEnum ?? 'UNKNOWN'}</span>
    ),
}));

vi.mock('../../components/salut/SalutChip', () => ({
    default: ({ label }: { label: React.ReactNode }) => <span>{label}</span>,
}));

vi.mock('../../components/salut/SalutErrorBoundaryFallback', () => ({
    SalutErrorBoundaryFallback: () => <div>Fallback salut</div>,
}));

vi.mock('./LogsViewer', () => ({
    default: ({ entornAppId }: { entornAppId: number }) => <div>Logs viewer {entornAppId}</div>,
    PreselectLogsViewer: ({ entornApp }: { entornApp: any }) => <div>Logs viewer {entornApp.id}</div>,
}));

vi.mock('../../components/PageTitle.tsx', () => ({
    default: ({ title }: { title: string }) => <h1>{title}</h1>,
}));

vi.mock('../../components/UserContext.ts', () => ({
    useIsUserAdmin: () => mocks.useIsUserAdminMock(),
    useUserContext: () => ({
        user: {
            numElementsPagina: '_20',
        },
    }),
}));

vi.mock('../../types/salut.model.tsx', () => ({
    SalutEstatEnum: {
        UP: 'UP',
        WARN: 'WARN',
        DEGRADED: 'DEGRADED',
        DOWN: 'DOWN',
        MAINTENANCE: 'MAINTENANCE',
        UNKNOWN: 'UNKNOWN',
    },
    NivellEnum: {
        INFO: 'INFO',
        WARN: 'WARN',
        ERROR: 'ERROR',
    },
    SalutModel: {
        SUBSISTEMA_DOWN_COUNT: 'subsistemaDownCount',
        INTEGRACIO_DOWN_COUNT: 'integracioDownCount',
    },
    useGetColorByIntegracio: () => () => '#ff8800',
    useGetColorByNivellEnum: () => () => '#0088ff',
    useGetColorBySubsistema: () => () => '#00aa00',
    useSalutEstatTranslation: () => {
        return {
            tTitle: (estat: string) => estat,
            tTooltip: (estat: string) => estat,
        };
    },
    useSalutDetallCodeTranslation: () => {
        return {
            tDetallTitle: (codi: String, nom : String) => nom ? nom : codi,
        };
    }
}));

const createAppInfoData = (overrides: Record<string, unknown> = {}) => ({
    loading: false,
    entornApp: {
        id: 7,
        infoUrl: 'http://app/info',
        infoData: '2026-03-13T09:55:00',
        versio: '1.0.0',
        revisioSimplificat: 'abc123',
        jdkVersion: '17',
        logsUrl: 'http://logs',
        logsDisponibles: true,
        entornAppHistorics: [
        {
            id: 1,
            data: '2026-03-13T09:00:00',
            versio: '1.0.0',
            revisio: 'abc123def456789',
            canviVersio: true,
        },
        {
            id: 2,
            data: '2026-03-12T08:00:00',
            versio: '0.9.0',
            revisio: 'xyz987uvw654321',
            canviVersio: false,
        },
    ],
    },
    estats: {
        7: [{ data: '2026-03-13T10:00:00', totalUp: 3 }],
    },
    latencies: [
        {
            data: '2026-03-13T10:00:00',
            latenciaMitja: 25,
        },
    ],
    agrupacio: 'HORA',
    grupsDates: ['13/03 10:00', '13/03 11:00'],
    salutCurrentApp: {
        id: 1,
        entornAppId: 7,
        data: '2026-03-13T10:00:00',
        peticioError: false,
        bdEstat: 'UP',
        appLatencia: 15,
        subsistemaDownCount: 2,
        integracioDownCount: 1,
        detalls: [
            {
                id: 'detall-1',
                nom: 'Build',
                valor: '2026.03',
            },
        ],
        contexts: [
            {
                nom: 'API',
                path: 'http://app/api',
                api: 'http://app/swagger',
                manuals: [
                    {
                        nom: 'Manual',
                        path: 'http://docs/manual',
                    },
                ],
            },
        ],
        missatges: [
            {
                data: '2026-03-13T10:00:00',
                nivell: 'INFO',
                missatge: 'Tot correcte',
            },
        ],
        historics: [
            {
                id: 1,
                data: '2026-03-13T09:00:00',
                appEstat: 'DOWN',
                peticioError: true,
                // dataSeguent: '2026-03-13T10:00:00',
            },
        ],
        subsistemes: [
            {
                codi: 'SUB-1',
                nom: 'Subsistema principal',
                estat: 'UP',
                totalOk: 12,
                totalError: 1,
                totalTempsMig: 20,
                peticionsOkUltimPeriode: 4,
                peticionsErrorUltimPeriode: 0,
                tempsMigUltimPeriode: 18,
            },
        ],
        integracions: [
            {
                id: 10,
                codi: 'PARENT',
                nom: 'Integració pare',
                estat: 'UP',
                totalOk: 9,
                totalError: 1,
                totalTempsMig: 33,
                peticionsOkUltimPeriode: 2,
                peticionsErrorUltimPeriode: 0,
                tempsMigUltimPeriode: 30,
            },
            {
                id: 11,
                codi: 'CHILD',
                nom: 'Integració filla',
                estat: 'UP',
                totalOk: 3,
                totalError: 0,
                totalTempsMig: 12,
                peticionsOkUltimPeriode: 1,
                peticionsErrorUltimPeriode: 0,
                tempsMigUltimPeriode: 10,
                pare: {
                    id: 10,
                },
            },
        ],
    },
    refreshInfo: vi.fn(),
    refreshInfoLoading: false,
    ...overrides,
});

const expectedEstats = ['UP', 'WARN', 'DEGRADED', 'DOWN', 'MAINTENANCE', 'UNKNOWN'];

const getOptionByValue = (value: string) => {
    const option = document.querySelector(`li[data-value="${value}"]`);
    expect(option).toBeInTheDocument();
    return option as HTMLElement;
};

describe('SalutAppInfo', () => {
    beforeEach(() => {
        mocks.useIsUserAdminMock.mockReturnValue(true);
        mocks.artifactReportMock.mockResolvedValue({
            name: 'historic_estats.csv',
            content: [68, 97, 116, 97],
        });
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    it('SalutAppInfo_quanEncaraCarrega_mostraLIndicadorDeCarrega', () => {
        // Comprova que el tab principal mostra un spinner mentre les dades encara no estan disponibles.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    loading: true,
                    salutCurrentApp: null,
                    entornApp: null,
                }) as any}
            />
        );

        expect(screen.getByRole('progressbar')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaDadesDespresDeCarregar_mostraLAvís', () => {
        // Verifica que el component informa clarament quan la càrrega ha acabat però no hi ha dades de salut.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    loading: false,
                    salutCurrentApp: null,
                    entornApp: null,
                }) as any}
            />
        );

        expect(screen.getByText('No hi ha informació de salut')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaDadesINoShaAcabatLaCarrega_mostraSpinnerAlTabActiu', () => {
        // Comprova que el wrapper dels tabs mostra un spinner mentre encara no es poden validar les dades carregades.
        render(
            <SalutAppInfo
                ready={false}
                appInfoData={createAppInfoData({
                    loading: undefined,
                    salutCurrentApp: null,
                    entornApp: null,
                }) as any}
            />
        );

        expect(screen.getByRole('progressbar')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanHiHaDadesDEntorn_mostraContextsIMissatges', () => {
        // Comprova que el tab d'entorn renderitza la informació principal, els contexts i els missatges rebuts.
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        expect(screen.getByRole('heading', { name: 'Informació de salut' })).toBeInTheDocument();
        expect(screen.getByRole('heading', { name: 'Informació d entorn' })).toBeInTheDocument();
        expect(screen.getByText('Contexts')).toBeInTheDocument();
        expect(screen.getByText('Missatges')).toBeInTheDocument();
        expect(screen.getByRole('link', { name: 'http://app/api' })).toBeInTheDocument();
        expect(screen.getByText('Tot correcte')).toBeInTheDocument();
        expect(screen.getByText('Manual')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanEsPassaLaPropApp_mostraLaTargetaDeCapçaleraAmbDescripcio', () => {
        const mockApp = {
            id: 1,
            codi: 'APP1',
            nom: 'Aplicació de Prova',
            descripcio: 'Aquesta és la descripció de l\'aplicació de prova',
            logo: 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
        };

        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData() as any}
                app={mockApp}
            />
        );

        expect(screen.getByText('Aquesta és la descripció de l\'aplicació de prova')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanEsPitjaRefrescarInformacio_executaElRefrescManual', () => {
        // Comprova que el botó de refresc manual llança l'acció de consulta de la informació de l'aplicació.
        const refreshInfo = vi.fn();

        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    refreshInfo,
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Refrescar informació' }));

        expect(refreshInfo).toHaveBeenCalledTimes(1);
        expect(screen.getByText('format:2026-03-13T09:55:00')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanLusuariNoEsAdmin_noMostraElBotoDeRefrescManual', () => {
        // Verifica que el refresc manual de la informació només és visible per administradors.
        mocks.useIsUserAdminMock.mockReturnValue(false);

        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        expect(screen.queryByRole('button', { name: 'Refrescar informació' })).not.toBeInTheDocument();
    });

    it('SalutAppInfo_quanLaPeticioFalla_mostraLAlertaDeCaigudaAlsTabsFuncionals', () => {
        // Verifica que els tabs dependents de la resposta de salut mostren l'alerta d'error quan la petició falla.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    salutCurrentApp: {
                        ...createAppInfoData().salutCurrentApp,
                        peticioError: true,
                    },
                }) as any}
            />
        );

        expect(screen.getByText('La petició de salut ha fallat')).toBeInTheDocument();

        fireEvent.click(screen.getByRole('tab', { name: /Estat actual/i }));

        expect(screen.getByText('La petició de salut ha fallat')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanSexpandeixUnaIntegracio_mostraElsFills', () => {
        // Comprova que el tab d'integracions permet expandir una fila pare i veure'n les integracions filles.
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Integracions/i }));

        expect(screen.getByText('Integració pare')).toBeInTheDocument();
        expect(screen.queryByText('Integració filla')).not.toBeInTheDocument();

        fireEvent.click(screen.getByRole('button', { name: '' }));

        expect(screen.getByText('Integració filla')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaIntegracionsNiSubsistemes_mostraElsMissatgesBuitsIValorsPerDefecte', () => {
        // Verifica que els tabs funcionals mostren els estats buits i els valors N/D quan falta informació opcional.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    salutCurrentApp: {
                        ...createAppInfoData().salutCurrentApp,
                        appLatencia: null,
                        contexts: [],
                        missatges: [],
                        subsistemes: [],
                        integracions: [],
                        detalls: [],
                    },
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /Estat actual/i }));
        expect(screen.getByText('N/D')).toBeInTheDocument();
        expect(screen.getByText('Sense subsistemes')).toBeInTheDocument();

        fireEvent.click(screen.getByRole('tab', { name: /Integracions/i }));
        expect(screen.getByText('Sense integracions')).toBeInTheDocument();

        fireEvent.click(screen.getByRole('tab', { name: /Entorn/i }));
        expect(screen.getByText('Sense contexts')).toBeInTheDocument();
        expect(screen.getByText('Sense missatges')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanHiHaComponentsSensePeticions_mostraNDEnllocDeZeroZero', () => {
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    salutCurrentApp: {
                        ...createAppInfoData().salutCurrentApp,
                        subsistemes: [
                            {
                                codi: 'SUB-1',
                                nom: 'Subsistema principal',
                                estat: 'UP',
                                totalOk: null,
                                totalError: null,
                                totalTempsMig: null,
                                peticionsOkUltimPeriode: null,
                                peticionsErrorUltimPeriode: null,
                                tempsMigUltimPeriode: null,
                            },
                        ],
                        integracions: [
                            {
                                id: 10,
                                codi: 'PARENT',
                                nom: 'Integració pare',
                                estat: 'UP',
                                totalOk: null,
                                totalError: null,
                                totalTempsMig: null,
                                peticionsOkUltimPeriode: null,
                                peticionsErrorUltimPeriode: null,
                                tempsMigUltimPeriode: null,
                            },
                        ],
                    },
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /Estat actual/i }));
        expect(screen.getAllByText('N/D').length).toBeGreaterThanOrEqual(3);

        fireEvent.click(screen.getByRole('tab', { name: /Integracions/i }));
        expect(screen.getAllByText('N/D').length).toBeGreaterThanOrEqual(3);
    });

    it('SalutAppInfo_quanEsConsultaLHistoric_mostraElsGraficsPreparats', () => {
        // Verifica que el tab històric renderitza les visualitzacions quan hi ha agrupació, estats i latències.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData() as any}
                grupsDates={['13/03 10:00', '13/03 11:00']}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /^Històric$/i }));

        expect(screen.getByText('Estats')).toBeInTheDocument();
        expect(screen.getByText('Latència')).toBeInTheDocument();
        expect(screen.getByTestId('updown-bar-chart')).toBeInTheDocument();
        expect(screen.getByTestId('chart-container')).toBeInTheDocument();
    });

    it("SalutAppInfo_quanLusuariEsAdmin_iObreHistoricEstat_mostraLhistorial", () => {
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric d'estat/i }));

        expect(screen.getByRole('tab', { name: /Històric d'estat/i })).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByText('format:2026-03-13T09:00:00')).toBeInTheDocument();
        expect(screen.getByText('-')).toBeInTheDocument();
        expect(screen.getByText('DOWN')).toBeInTheDocument();
        expect(screen.getByRole('button', { name: /Exportar/i })).toBeInTheDocument();
        expect(screen.getByText("Data d'inici")).toBeInTheDocument();
        expect(screen.getByText('Data de fi')).toBeInTheDocument();
        expect(screen.getByText('Estat')).toBeInTheDocument();
    });

    it("SalutAppInfo_quanEsPitjaExportarCSV_cridaLaApiIDescarrega", async () => {
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric d'estat/i }));

        const exportButton = screen.getByRole('button', { name: /Exportar/i });
        expect(exportButton).toBeInTheDocument();
        expect(exportButton).not.toBeDisabled();

        fireEvent.click(exportButton);

        await waitFor(() => {
            expect(mocks.artifactReportMock).toHaveBeenCalledWith(null, {
                code: 'estats_historics',
                fileType: 'CSV',
                data: { entornAppId: 7 },
            });
            expect(mocks.iniciaDescargaCSVMock).toHaveBeenCalledWith({
                name: 'historic_estats.csv',
                content: [68, 97, 116, 97],
            });
            expect(mocks.temporalMessageShowMock).toHaveBeenCalledWith(
                null,
                'Arxiu descarregat correctament',
                'success'
            );
        });
    });

    it("SalutAppInfo_quanExportarCSVFalla_mostraMissatgeDError", async () => {
        const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
        mocks.artifactReportMock.mockRejectedValueOnce(new Error('Error del servidor'));
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric d'estat/i }));
        const exportButton = screen.getByRole('button', { name: /Exportar/i });
        fireEvent.click(exportButton);

        await waitFor(() => {
            expect(mocks.temporalMessageShowMock).toHaveBeenCalledWith(
                null,
                'Error del servidor',
                'error'
            );
        });

        expect(consoleErrorSpy).toHaveBeenCalledWith(
            '[SalutAppInfo] Error exportant CSV:',
            expect.any(Error)
        );
        consoleErrorSpy.mockRestore();
    });

    it("SalutAppInfo_quanNoHiHaEntornAppId_handleExportCSVNoFaLaCridaApi", () => {
        const dataSenseEntornAppId = createAppInfoData({
            salutCurrentApp: {
                ...createAppInfoData().salutCurrentApp,
                entornAppId: undefined,
            },
        });
        render(<SalutAppInfo ready appInfoData={dataSenseEntornAppId as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric d'estat/i }));
        const exportButton = screen.getByRole('button', { name: /Exportar/i });
        fireEvent.click(exportButton);

        expect(mocks.artifactReportMock).not.toHaveBeenCalled();
        expect(mocks.temporalMessageShowMock).toHaveBeenCalledWith(null, 'Error', 'error');
    });

    it("SalutAppInfo_quanCanviaEntornAppId_reiniciaLaPaginacioA0", async () => {
        const historicsMolts = Array.from({ length: 25 }, (_, i) => ({
            id: i + 1,
            data: `2026-03-${String(i + 1).padStart(2, '0')}T10:00:00`,
            dataSeguent: null,
            appEstat: 'UP',
        }));

        const appData1 = createAppInfoData({
            salutCurrentApp: {
                ...createAppInfoData().salutCurrentApp,
                entornAppId: 101,
                historics: historicsMolts as any,
            },
        });

        const { rerender } = render(<SalutAppInfo ready appInfoData={appData1 as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric d'estat/i }));

        // Comprova que som a la primera pàgina
        expect(screen.getByText('format:2026-03-01T10:00:00')).toBeInTheDocument();

        // Clica el botó de següent pàgina
        const nextPageButton = screen.getByRole('button', { name: /next page/i });
        fireEvent.click(nextPageButton);

        // Ara som a la pàgina 2
        expect(screen.getByText('format:2026-03-21T10:00:00')).toBeInTheDocument();
        expect(screen.queryByText('format:2026-03-01T10:00:00')).not.toBeInTheDocument();

        // Canvia d'entornAppId
        const appData2 = createAppInfoData({
            salutCurrentApp: {
                ...createAppInfoData().salutCurrentApp,
                entornAppId: 102,
                historics: historicsMolts as any,
            },
        });

        rerender(<SalutAppInfo ready appInfoData={appData2 as any} />);

        // El canvi d'entornAppId ha de reiniciar la pàgina a 0
        await waitFor(() => {
            expect(screen.getByText('format:2026-03-01T10:00:00')).toBeInTheDocument();
        });
    });

    it('SalutAppInfo_quanAppTeNomPeroNoDescripcioNiLogo_noMostraTargetaAppLogo', () => {
        const mockApp = {
            id: 1,
            codi: 'APP1',
            nom: 'Aplicació de Prova',
        };

        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData() as any}
                app={mockApp as any}
            />
        );

        expect(screen.queryByAltText(/logo/i)).not.toBeInTheDocument();
        expect(screen.queryByText('Aplicació de Prova')).not.toBeInTheDocument();
    });

    it('SalutAppInfo_quanHiHaLogsDisponibles_permetObrirElTabDeLogs', () => {
        // Comprova que el tab de logs s'habilita quan l'entorn té URL de logs i renderitza el visor corresponent.
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Logs/i }));

        expect(screen.getByText('Logs viewer 7')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaLogsDeshabilitaElTabDeLogs', () => {
        // Verifica que el tab de logs queda deshabilitat si l'entorn no té logs disponibles.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    entornApp: {
                        id: 7,
                        versio: '1.0.0',
                        revisioSimplificat: 'abc123',
                        jdkVersion: '17',
                        logsUrl: null,
                        logsDisponibles: false,
                    },
                }) as any}
            />
        );

        expect(screen.getByRole('tab', { name: /Logs/i })).toBeDisabled();
    });

    it('SalutAppInfo_quanLogsDisponiblesPeroSenseLogsUrl_permetObrirElTabDeLogs', () => {
        // Verifica que un usuari amb permís de Salut (logsUrl censurat però logsDisponibles true) pot obrir el tab de logs.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    entornApp: {
                        id: 7,
                        versio: '1.0.0',
                        revisioSimplificat: 'abc123',
                        jdkVersion: '17',
                        logsUrl: null,
                        logsDisponibles: true,
                    },
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /Logs/i }));

        expect(screen.getByText('Logs viewer 7')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanSactivaElTabDeLogsSenseEntornMostraSpinner', () => {
        // Comprova que el tab de logs presenta l’indicador de càrrega mentre encara no existeix l’entorn.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    entornApp: null,
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /Logs/i }));

        expect(screen.getByRole('progressbar')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaHistoric_mostraElsMissatgesDeSenseInformacio', () => {
        // Comprova que el tab històric mostra l'estat buit quan no hi ha estats ni latències disponibles.
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    estats: {},
                    latencies: [],
                    agrupacio: 'HORA',
                }) as any}
                grupsDates={['13/03 10:00']}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /^Històric$/i }));

        expect(screen.getAllByText('Sense històric').length).toBeGreaterThan(0);
    });

    it('AlertUltimaDataActiva_quanTeDadesCompletes_mostraLAlertAmbLaDataIEstat', () => {
        const appData = createAppInfoData({
            salutCurrentApp: {
            ...createAppInfoData().salutCurrentApp,
            ultimEstatInfo: { data: '2026-03-15T10:30:00', estat: 'UP' },
            },
        });

        render(<SalutAppInfo ready appInfoData={appData as any} />);

        expect(screen.getByRole('alert')).toBeInTheDocument();
        expect(screen.getByText('format:2026-03-15T10:30:00')).toBeInTheDocument();
        expect(screen.getByText('time:2026-03-15T10:30:00')).toBeInTheDocument();
        expect(screen.getByRole('alert')).toHaveTextContent('Estat anterior: UP');
    });

    it('Integracions_ALL_ESTATS_derivatCorrectamentDeSalutEstatEnum', async () => {
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        await userEvent.click(screen.getByRole('tab', { name: /Integracions/i }));

        const filterLabel = await screen.findByLabelText('Filtrar per estat');
        fireEvent.mouseDown(filterLabel);
        const options = await screen.findAllByRole('option');
        const values = options.map(option => option.getAttribute('data-value'));
        expect(values).toEqual(expectedEstats);
        await userEvent.keyboard('{Escape}');
    });

    it('Subsistemes_ALL_ESTATS_derivatCorrectamentDeSalutEstatEnum', async () => {
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        await userEvent.click(screen.getByRole('tab', { name: /Estat actual/i }));

        const filterLabel = await screen.findByLabelText('Filtrar per estat');
        fireEvent.mouseDown(filterLabel);
        const options = await screen.findAllByRole('option');
        const values = options.map(option => option.getAttribute('data-value'));
        expect(values).toEqual(expectedEstats);
        await userEvent.keyboard('{Escape}');
    });

    it('Integracions_seleccionarEstatsFiltraCorrectamentLesFiles', async () => {
        const appData = createAppInfoData({
            salutCurrentApp: {
                ...createAppInfoData().salutCurrentApp,
                integracions: [
                    {
                        id: 1,
                        codi: 'INT-UP',
                        nom: 'Integració UP',
                        estat: 'UP',
                        totalOk: 10,
                        totalError: 0,
                        totalTempsMig: 20,
                        peticionsOkUltimPeriode: 5,
                        peticionsErrorUltimPeriode: 0,
                        tempsMigUltimPeriode: 15,
                    },
                    {
                        id: 2,
                        codi: 'INT-DOWN',
                        nom: 'Integració DOWN',
                        estat: 'DOWN',
                        totalOk: 8,
                        totalError: 2,
                        totalTempsMig: 25,
                        peticionsOkUltimPeriode: 4,
                        peticionsErrorUltimPeriode: 1,
                        tempsMigUltimPeriode: 22,
                    },
                ],
            },
        });

        render(<SalutAppInfo ready appInfoData={appData as any} />);
        await userEvent.click(screen.getByRole('tab', { name: /Integracions/i }));

        expect(screen.getByText('Integració UP')).toBeInTheDocument();
        expect(screen.getByText('Integració DOWN')).toBeInTheDocument();

        const filterLabel = screen.getByLabelText('Filtrar per estat');
        fireEvent.mouseDown(filterLabel);
        fireEvent.click(getOptionByValue('UP'));
        await userEvent.keyboard('{Escape}');

        expect(screen.getByText('Integració UP')).toBeInTheDocument();
        expect(screen.queryByText('Integració DOWN')).not.toBeInTheDocument();
    });

    it('Subsistemes_seleccionarEstatsFiltraCorrectamentLesFiles', async () => {
        const appData = createAppInfoData({
            salutCurrentApp: {
                ...createAppInfoData().salutCurrentApp,
                subsistemes: [
                    {
                        codi: 'SUB-UP',
                        nom: 'Subsistema UP',
                        estat: 'UP',
                        totalOk: 10,
                        totalError: 0,
                        totalTempsMig: 20,
                        peticionsOkUltimPeriode: 5,
                        peticionsErrorUltimPeriode: 0,
                        tempsMigUltimPeriode: 15,
                    },
                    {
                        codi: 'SUB-WARN',
                        nom: 'Subsistema WARN',
                        estat: 'WARN',
                        totalOk: 8,
                        totalError: 2,
                        totalTempsMig: 25,
                        peticionsOkUltimPeriode: 4,
                        peticionsErrorUltimPeriode: 1,
                        tempsMigUltimPeriode: 22,
                    },
                ],
            },
        });

        render(<SalutAppInfo ready appInfoData={appData as any} />);
        await userEvent.click(screen.getByRole('tab', { name: /Estat actual/i }));

        expect(screen.getByText('Subsistema UP')).toBeInTheDocument();
        expect(screen.getByText('Subsistema WARN')).toBeInTheDocument();

        const filterLabel = screen.getByLabelText('Filtrar per estat');
        fireEvent.mouseDown(filterLabel);
        fireEvent.click(getOptionByValue('WARN'));
        await userEvent.keyboard('{Escape}');

        expect(screen.queryByText('Subsistema UP')).not.toBeInTheDocument();
        expect(screen.getByText('Subsistema WARN')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanObreHistoricVersions_mostraLaTaulaAmbVersionsIRevisions', () => {
        render(<SalutAppInfo ready appInfoData={createAppInfoData() as any} />);

        fireEvent.click(screen.getByRole('tab', { name: /Històric de versions/i }));

        expect(screen.getByRole('tab', { name: /Històric de versions/i })).toHaveAttribute('aria-selected', 'true');
        expect(screen.getByText('format:2026-03-13T09:00:00')).toBeInTheDocument();
        expect(screen.getByText('1.0.0')).toBeInTheDocument();
        expect(screen.getByText('abc123d...')).toBeInTheDocument();
        expect(screen.getByText('format:2026-03-12T08:00:00')).toBeInTheDocument();
        expect(screen.getByText('0.9.0')).toBeInTheDocument();
        expect(screen.getByText('xyz987u...')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanNoHiHaHistoricVersions_mostraElMissatgeBuit', () => {
        render(
            <SalutAppInfo
                ready
                appInfoData={createAppInfoData({
                    entornApp: {
                        ...createAppInfoData().entornApp,
                        entornAppHistorics: [],
                    },
                }) as any}
            />
        );

        fireEvent.click(screen.getByRole('tab', { name: /Històric de versions/i }));

        expect(screen.getByText('Sense canvis de versions')).toBeInTheDocument();
    });

    it('SalutAppInfo_quanLaVersioHaCanviat_mostraEls3TipusDeColorsCorrectament', () => {
        const appData = createAppInfoData({
            entornApp: {
                ...createAppInfoData().entornApp,
                entornAppHistorics: [
                    {
                        id: 1,
                        data: '2026-03-13T09:00:00',
                        versio: '1.0.0',
                        revisio: 'abc123def456789',
                        canviVersio: true,
                    },
                    {
                        id: 2,
                        data: '2026-03-12T08:00:00',
                        versio: '0.9.0',
                        revisio: 'xyz987uvw654321',
                        canviVersio: true,
                    },
                    {
                        id: 3,
                        data: '2026-03-11T08:00:00',
                        versio: '0.9.0',
                        revisio: 'qwe123rty456789',
                        canviVersio: false,
                    },
                ],
            },
        });

        render(<SalutAppInfo ready appInfoData={appData as any} />);
        fireEvent.click(screen.getByRole('tab', { name: /Històric de versions/i }));

        const currentVersionChip = screen.getByText('1.0.0').closest('.MuiChip-colorSuccess');
        expect(currentVersionChip).toBeInTheDocument();
        const versionChips = screen.getAllByText('0.9.0');
        expect(versionChips.length).toBe(2);
        const versionChangeChip = versionChips[0].closest('.MuiChip-colorPrimary');
        expect(versionChangeChip).toBeInTheDocument();
        const revisionOnlyChip = versionChips[1].closest('.MuiChip-colorDefault');
        expect(revisionOnlyChip).toBeInTheDocument();
    });
});

describe('getColorForPercentage', () => {
    it('hauria de retornar "success" per valors NaN o no finits', () => {
        expect(getColorForPercentage(NaN)).toBe('success');
        expect(getColorForPercentage(Infinity)).toBe('success');
        expect(getColorForPercentage(-Infinity)).toBe('success');
        expect(getColorForPercentage(undefined as any)).toBe('success');
        expect(getColorForPercentage('invalid' as any)).toBe('success');
    });

    it('hauria de retornar "success" per percentatges menors o iguals a 69', () => {
        expect(getColorForPercentage(0)).toBe('success');
        expect(getColorForPercentage(50)).toBe('success');
        expect(getColorForPercentage(69)).toBe('success');
    });

    it('hauria de retornar "warning" per percentatges entre 70 i 89', () => {
        expect(getColorForPercentage(70)).toBe('warning');
        expect(getColorForPercentage(80)).toBe('warning');
        expect(getColorForPercentage(89)).toBe('warning');
    });

    it('hauria de retornar "error" per percentatges de 90 o superiors', () => {
        expect(getColorForPercentage(90)).toBe('error');
        expect(getColorForPercentage(95)).toBe('error');
        expect(getColorForPercentage(100)).toBe('error');
    });
});
