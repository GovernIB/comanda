import { useEffect } from 'react';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { WidgetCreationWizard, isIndicatorsStepValid, isPeriodStepValid } from './WidgetCreationWizard';

const mocks = vi.hoisted(() => ({
    temporalMessageShowMock: vi.fn(),
    createDashboardItemMock: vi.fn(),
    createDashboardTitolMock: vi.fn(),
    hasVisualOverridesTitolMock: vi.fn(),
    useDashboardPlantillaMock: vi.fn(),
    useFormContextMock: vi.fn(),
    translations: {
        page: {
            widget: {
                form: {
                    preview: 'Previsualització',
                },
                wizard: {
                    title: 'Crear un component nou',
                    steps: {
                        type: 'Tipus',
                        content: 'Contingut',
                        indicators: 'Indicadors',
                        dimensions: 'Dimensions',
                        period: 'Període',
                        visual: 'Visualització',
                    },
                    types: {
                        titol: { label: 'Títol', description: 'Descripció títol' },
                        simple: { label: 'Simple', description: 'Descripció simple' },
                        grafic: { label: 'Gràfic', description: 'Descripció gràfic' },
                        taula: { label: 'Taula', description: 'Descripció taula' },
                    },
                    help: {
                        type: 'Ajuda tipus',
                        appEntorn: 'Ajuda app entorn',
                        content: 'Ajuda contingut',
                        indicators: 'Ajuda indicadors',
                        dimensions: 'Ajuda dimensions',
                        period: 'Ajuda període',
                        visual: 'Ajuda visualització',
                    },
                    visual: {
                        personalitzat: 'Personalitzat',
                        personalitzatHelp: 'Ajuda personalitzat',
                    },
                    actions: {
                        cancel: 'Cancel·lar',
                        back: 'Enrere',
                        next: 'Següent',
                        finish: 'Crear',
                        validationError: 'Hi ha camps amb errors',
                    },
                },
                editor: {
                    titleType: 'Tipus de títol',
                    showDestacat: 'Mostrar com a destacat',
                    template: 'Plantilla',
                    textSize: 'Mida del text',
                    textColor: 'Color del text',
                    subtitleSize: 'Mida del subtítol',
                    subtitleColor: 'Color del subtítol',
                    backgroundColor: 'Color de fons',
                    subtitlePosition: 'Posició del subtítol',
                    subtitleSpacing: 'Separació del subtítol',
                },
            },
            dashboards: {
                action: {
                    addWidget: {
                        success: 'Widget afegit correctament',
                    },
                },
            },
        },
    },
}));

mocks.useFormContextMock.mockReturnValue({
    data: { aplicacio: { id: 3 }, titol: 'El meu widget' },
    apiRef: { current: { setFieldValue: vi.fn() } },
});

vi.mock('reactlib', () => ({
    FormField: ({ name, label, disabled }: { name: string; label?: string; disabled?: boolean }) => (
        <div data-testid={`field-${name}`} data-disabled={disabled ? 'true' : 'false'}>{label || name}</div>
    ),
    MuiFilter: ({ children }: any) => <div data-testid="app-entorn-picker">{children}</div>,
    useBaseAppContext: () => ({
        temporalMessageShow: mocks.temporalMessageShowMock,
    }),
    useFormContext: () => mocks.useFormContextMock(),
    useResourceApiService: (resourceName: string) => {
        if (resourceName === 'dashboardItem') {
            return { create: mocks.createDashboardItemMock };
        }
        if (resourceName === 'dashboardTitol') {
            return { create: mocks.createDashboardTitolMock };
        }
        return {};
    },
}));

vi.mock('react-i18next', () => ({
    useTranslation: () => ({ t: (selector: any) => selector(mocks.translations) }),
}));

vi.mock('../../../lib/components/mui/form/MuiForm.tsx', () => ({
    default: ({ children, apiRef }: any) => {
        if (apiRef) {
            apiRef.current = {
                save: vi.fn().mockResolvedValue({ id: 123 }),
                getData: vi.fn().mockReturnValue({ posX: 0, width: 3, height: 3 }),
            };
        }
        return <div data-testid="mui-form">{children}</div>;
    },
}));

vi.mock('./EstadisticaSimpleWidgetForm.tsx', () => ({
    default: ({ mode }: { mode?: string }) => <div data-testid="simple-widget-form">{mode}</div>,
    hasVisualOverrides: () => false,
    SIMPLE_OVERRIDE_FIELDS: ['colorText'],
}));
vi.mock('./EstadisticaGraficWidgetForm.tsx', () => ({
    default: ({ mode }: { mode?: string }) => <div data-testid="grafic-widget-form">{mode}</div>,
    hasVisualOverrides: () => false,
    GRAFIC_OVERRIDE_FIELDS: ['colorText'],
}));
vi.mock('./EstadisticaTaulaWidgetForm.tsx', () => ({
    default: ({ mode }: { mode?: string }) => <div data-testid="taula-widget-form">{mode}</div>,
    hasVisualOverrides: () => false,
    TAULA_OVERRIDE_FIELDS: ['colorTextTaula'],
}));

vi.mock('./EstadisticaWidgetFormFields.tsx', () => ({
    TitleDescriptionFields: () => <div data-testid="title-description-fields" />,
    DimensionsFields: () => <div data-testid="dimensions-fields" />,
    PeriodFields: () => <div data-testid="period-fields" />,
    FieldHelp: ({ text }: { text: string }) => <div data-testid="field-help">{text}</div>,
    PersonalitzatFields: ({
        hasOverrides,
        destacatLabel,
        plantillaLabel,
        onExpandedChange,
    }: {
        hasOverrides: boolean;
        destacatLabel?: string;
        plantillaLabel?: string;
        onExpandedChange?: (expanded: boolean) => void;
    }) => {
        // Reprodueix el comportament real: en muntar-se, si ja hi ha overrides es desplega automàticament.
        useEffect(() => {
            if (hasOverrides) onExpandedChange?.(true);
        }, [hasOverrides]);
        return (
            <div
                data-testid="personalitzat-fields"
                data-has-overrides={hasOverrides ? 'true' : 'false'}
                data-destacat-label={destacatLabel ?? ''}
                data-plantilla-label={plantillaLabel ?? ''}
            />
        );
    },
    VoraGraphicalFormEditor: () => <div data-testid="vora-graphical-form-editor" />,
    hasVisualOverridesTitol: (data: any) => mocks.hasVisualOverridesTitolMock(data),
    TITOL_OVERRIDE_FIELDS: ['colorTitol'],
}));

vi.mock('./WidgetPreview.tsx', () => ({
    WidgetPreview: ({ widgetType }: { widgetType: string }) => <div data-testid="widget-preview">{widgetType}</div>,
}));

vi.mock('./dashboardPlantillaHook.ts', () => ({
    useDashboardPlantilla: (id: number) => mocks.useDashboardPlantillaMock(id),
}));

describe('WidgetCreationWizard', () => {
    const defaultDashboard = {
        id: 1,
        titol: 'Dashboard Test',
        plantilla: { id: 10 },
        entorn: { id: 5 },
        aplicacio: { id: 3 },
    };

    beforeEach(() => {
        mocks.createDashboardItemMock.mockResolvedValue({ id: 123 });
        mocks.createDashboardTitolMock.mockResolvedValue({ id: 456 });
        mocks.hasVisualOverridesTitolMock.mockReturnValue(false);
        mocks.useDashboardPlantillaMock.mockReturnValue({ plantilla: null, loading: false });
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 3 },
                titol: 'El meu widget',
                indicador: { id: 1 },
                titolIndicador: 'Indicador X',
                tipusIndicador: 'SUM',
                dimensionsValor: [{ id: 1 }],
                periodeMode: 'PRESET',
                presetPeriode: 'LAST_30_DAYS',
            },
            apiRef: { current: { setFieldValue: vi.fn() } },
        });
    });

    afterEach(() => {
        vi.clearAllMocks();
    });

    it('WidgetCreationWizard_alObrir_mostraLes4TargetesDeTipus', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        expect(screen.getByText('Títol')).toBeInTheDocument();
        expect(screen.getByText('Simple')).toBeInTheDocument();
        expect(screen.getByText('Gràfic')).toBeInTheDocument();
        expect(screen.getByText('Taula')).toBeInTheDocument();
    });

    it('WidgetCreationWizard_senseTipusSeleccionat_botoSeguentDeshabilitat', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        expect(screen.getByRole('button', { name: 'Següent' })).toBeDisabled();
    });

    it('WidgetCreationWizard_quanEsTriaSimpleIDadesValides_permetAvancarAIndicadors', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByText('Simple'));
        expect(screen.getByTestId('title-description-fields')).toBeInTheDocument();

        const nextButton = screen.getByRole('button', { name: 'Següent' });
        expect(nextButton).not.toBeDisabled();
        fireEvent.click(nextButton);

        expect(screen.getByTestId('simple-widget-form')).toHaveTextContent('indicators');
    });

    it('WidgetCreationWizard_quanAplicacioIEntornEstanFixatsAlDashboard_esMostrenDesactivats', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByText('Simple'));

        expect(screen.getByTestId('field-app')).toHaveAttribute('data-disabled', 'true');
        expect(screen.getByTestId('field-entorn')).toHaveAttribute('data-disabled', 'true');
    });

    it('WidgetCreationWizard_quanNoHiHaAplicacioNiEntornFixats_esPodenSeleccionar', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={{ id: 2, titol: 'Dashboard sense app' }}
                dashboardId="2"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByText('Simple'));

        expect(screen.getByTestId('field-app')).toHaveAttribute('data-disabled', 'false');
        expect(screen.getByTestId('field-entorn')).toHaveAttribute('data-disabled', 'false');
    });

    it('WidgetCreationWizard_quanEsTriaTitol_mostraPassesDeTitol', () => {
        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByText('Títol'));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));

        expect(screen.getByTestId('field-titol')).toBeInTheDocument();
        expect(screen.getByTestId('field-subtitol')).toBeInTheDocument();
    });

    it('WidgetCreationWizard_quanEsCreaUnTitolAmbOverrides_mostraLaPrevisualitzacioIGuardaPersonalitzatCert', async () => {
        // La passa de visualització d'un títol ha de mostrar la previsualització, permetre triar el
        // tipus de títol, i desar `personalitzat` segons si l'usuari ha emplenat camps propis.
        mocks.hasVisualOverridesTitolMock.mockReturnValue(true);

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByText('Títol'));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // type -> content
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // content -> visual

        expect(screen.getByTestId('widget-preview')).toHaveTextContent('TITOL');
        expect(screen.getByTestId('field-tipusTitol')).toHaveTextContent('Tipus de títol');
        expect(screen.getByTestId('personalitzat-fields')).toHaveAttribute('data-destacat-label', 'Mostrar com a destacat');
        expect(screen.getByTestId('personalitzat-fields')).toHaveAttribute('data-plantilla-label', 'Plantilla');
        // Amb overrides ja detectats, la secció es desplega automàticament i mostra la posició/separació
        // del subtítol i l'editor gràfic de vores (rectangle + modal), no els camps plans antics.
        expect(screen.getByTestId('field-posicioSubtitol')).toHaveTextContent('Posició del subtítol');
        expect(screen.getByTestId('field-separacioSubtitol')).toHaveTextContent('Separació del subtítol');
        expect(screen.getByTestId('vora-graphical-form-editor')).toBeInTheDocument();
        expect(screen.queryByTestId('field-mostrarVora')).not.toBeInTheDocument();

        fireEvent.click(screen.getByRole('button', { name: 'Crear' }));

        await waitFor(() => {
            expect(mocks.createDashboardTitolMock).toHaveBeenCalledWith({
                data: expect.objectContaining({ personalitzat: true }),
            });
        });
    });

    it('WidgetCreationWizard_quanEsPremCrearAlDarrerPas_creaDashboardItemITanca', async () => {
        const onCreated = vi.fn();
        const onClose = vi.fn();

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="SIMPLE"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={onClose}
                onCreated={onCreated}
            />
        );

        // Type -> Indicators -> Dimensions -> Period -> Visual
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));

        fireEvent.click(screen.getByRole('button', { name: 'Crear' }));

        await waitFor(() => {
            expect(mocks.createDashboardItemMock).toHaveBeenCalledWith({
                data: expect.objectContaining({
                    dashboard: { id: '1' },
                    widget: { id: 123 },
                    entornId: 5,
                }),
            });
            expect(onCreated).toHaveBeenCalled();
            expect(onClose).toHaveBeenCalled();
        });
    });

    it('WidgetCreationWizard_quanElDesatFallaPerUnCampDeIndicadors_hiTornaEnLlocDeQuedarBloquejat', async () => {
        // Reprodueix el bug reportat: un 422 no ha de deixar l'usuari bloquejat sense saber quin camp corregir.
        mocks.createDashboardItemMock.mockRejectedValueOnce({
            message: 'HTTP Error 422',
            errors: [{ field: 'indicador', message: 'Camp obligatori' }],
        });

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="SIMPLE"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        expect(screen.getByTestId('personalitzat-fields')).toBeInTheDocument();

        fireEvent.click(screen.getByRole('button', { name: 'Crear' }));

        await waitFor(() => {
            expect(screen.getByTestId('simple-widget-form')).toHaveTextContent('indicators');
        });
        expect(screen.queryByTestId('personalitzat-fields')).not.toBeInTheDocument();
        expect(mocks.temporalMessageShowMock).toHaveBeenCalledWith(null, 'Hi ha camps amb errors', 'error');
    });

    it('WidgetCreationWizard_quanFaltaUnCampObligatoriALaPassaDIndicadors_noEsPotAvancar', () => {
        // No s'ha de poder passar de fase si hi ha camps obligatoris no emplenats (bug reportat).
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 3 }, titol: 'El meu widget', indicador: { id: 1 } }, // falten titolIndicador i tipusIndicador
            apiRef: { current: { setFieldValue: vi.fn() } },
        });

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="SIMPLE"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        expect(screen.getByTestId('simple-widget-form')).toHaveTextContent('indicators');
        expect(screen.getByRole('button', { name: 'Següent' })).toBeDisabled();
    });

    it('WidgetCreationWizard_quanFaltaElPeriode_noEsPotAvancarALaPassaDeVisualitzacio', () => {
        // Comprova que la passa de període també bloqueja l'avanç si no s'ha indicat cap valor.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 3 },
                titol: 'El meu widget',
                indicador: { id: 1 },
                titolIndicador: 'Indicador X',
                tipusIndicador: 'SUM',
                dimensionsValor: [{ id: 1 }],
                // periodeMode buit
            },
            apiRef: { current: { setFieldValue: vi.fn() } },
        });

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="SIMPLE"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // indicators
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // dimensions
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // period
        expect(screen.getByTestId('period-fields')).toBeInTheDocument();
        expect(screen.getByRole('button', { name: 'Següent' })).toBeDisabled();
    });

    it('WidgetCreationWizard_quanNoHiHaDimensionsValor_permetAvancarDeLaPassaDeDimensions', () => {
        // La dimensió de filtre és opcional: si no se n'indica cap, es mostren totes les dades.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 3 },
                titol: 'El meu widget',
                indicador: { id: 1 },
                titolIndicador: 'Indicador X',
                tipusIndicador: 'SUM',
                // dimensionsValor buit/absent
            },
            apiRef: { current: { setFieldValue: vi.fn() } },
        });

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="SIMPLE"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // type -> indicators
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // indicators -> dimensions
        fireEvent.click(screen.getByRole('button', { name: 'Següent' })); // dimensions -> period
        expect(screen.getByTestId('period-fields')).toBeInTheDocument();
    });

    it('WidgetCreationWizard_quanEsGraficGaugeDosIndicadorsSenseIndicadorMax_noEsPotAvancar', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 3 },
                titol: 'El meu widget',
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                indicador: { id: 1 },
                agregacio: 'SUM',
                tempsAgrupacio: 'MES',
                // falten indicadorMax, agregacioMax i tipusValors
            },
            apiRef: { current: { setFieldValue: vi.fn() } },
        });

        render(
            <WidgetCreationWizard
                open
                dashboard={defaultDashboard}
                dashboardId="1"
                initialWidgetType="GRAFIC"
                initialEntornId={5}
                initialAplicacio={{ id: 3 }}
                onClose={vi.fn()}
                onCreated={vi.fn()}
            />
        );

        fireEvent.click(screen.getByRole('button', { name: 'Següent' }));
        expect(screen.getByTestId('grafic-widget-form')).toHaveTextContent('indicators');
        expect(screen.getByRole('button', { name: 'Següent' })).toBeDisabled();
    });
});

describe('isIndicatorsStepValid', () => {
    it('SIMPLE_rebutjaPercentatge', () => {
        expect(isIndicatorsStepValid('SIMPLE', {
            indicador: { id: 1 },
            titolIndicador: 'Visites',
            tipusIndicador: 'PERCENTAGE',
        })).toBe(false);
        expect(isIndicatorsStepValid('SIMPLE', {
            indicador: { id: 1 },
            titolIndicador: 'Visites',
            tipusIndicador: 'SUM',
        })).toBe(true);
    });

    it('GRAFIC_rebutjaTipusNoSuportatsIAgregacionsInvalides', () => {
        const base = {
            tipusGrafic: 'BAR_CHART',
            tipusDades: 'UN_INDICADOR',
            indicador: { id: 1 },
            agregacio: 'SUM',
            tempsAgrupacio: 'DIA',
        };
        expect(isIndicatorsStepValid('GRAFIC', base)).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'SCATTER_CHART' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'HEATMAP_CHART' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'PIE_CHART', tipusDades: 'UN_INDICADOR' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            tipusGrafic: 'GAUGE_CHART',
            tipusDades: 'VARIS_INDICADORS',
            indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'SUM' }],
        })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            tipusGrafic: 'BAR_CHART',
            tipusDades: 'DOS_INDICADORS',
            indicadorMax: { id: 2 },
            agregacioMax: 'SUM',
            tipusValors: 'NUMERIC',
        })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            tipusGrafic: 'SPARK_LINE_CHART',
            tipusDades: 'VARIS_INDICADORS',
            indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'SUM' }],
        })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'PIE_CHART', agregacio: 'DIFFERENCE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'GAUGE_CHART', agregacio: 'DIFFERENCE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'BAR_CHART', tempsAgrupacio: 'DIA', agregacio: 'DIFFERENCE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'BAR_CHART', tempsAgrupacio: 'SETMANA', agregacio: 'DIFFERENCE' })).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
            descomposicioDimensio: { id: 2 },
            tempsAgrupacio: 'DIA',
            agruparPerDimensioDescomposicio: true,
            agregacio: 'DIFFERENCE',
        })).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tipusGrafic: 'GAUGE_CHART', agregacio: 'PERCENTAGE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, agregacio: 'FIRST_SEEN' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, agregacio: 'AVERAGE', unitatAgregacio: 'MES', tempsAgrupacio: 'DIA' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, agregacio: 'AVERAGE', unitatAgregacio: 'DIA', tempsAgrupacio: 'MES' })).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
            descomposicioDimensio: { id: 2 },
            agregacio: 'AVERAGE',
            unitatAgregacio: 'MES',
            tempsAgrupacio: 'DIA',
            agruparPerDimensioDescomposicio: true,
        })).toBe(true);
    });

    it('GRAFIC_DOS_INDICADORS_rebutjaPercentatgeINoExigeixTempsAgrupacioNiRestringeixUnitatMax', () => {
        const base = {
            tipusGrafic: 'GAUGE_CHART',
            tipusDades: 'DOS_INDICADORS',
            indicador: { id: 1 },
            agregacio: 'SUM',
            indicadorMax: { id: 2 },
            agregacioMax: 'SUM',
            tipusValors: 'PERCENTAGE',
        };
        expect(isIndicatorsStepValid('GRAFIC', base)).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, agregacio: 'PERCENTAGE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, agregacioMax: 'PERCENTAGE' })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', { ...base, tempsAgrupacio: 'DIA', agregacioMax: 'MAX', unitatAgregacioMax: 'MES' })).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', {
            tipusGrafic: 'PIE_CHART',
            tipusDades: 'VARIS_INDICADORS',
            indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'MAX', unitatAgregacio: 'MES' }],
        })).toBe(true);
    });

    it('GRAFIC_VARIS_INDICADORS_rebutjaBarrejaPercentatgeIUnitatSuperior', () => {
        const base = {
            tipusGrafic: 'BAR_CHART',
            tipusDades: 'VARIS_INDICADORS',
            tempsAgrupacio: 'DIA',
            indicadorsInfo: [
                { indicador: { id: 1 }, titol: 'A', agregacio: 'SUM' },
                { indicador: { id: 2 }, titol: 'B', agregacio: 'AVERAGE', unitatAgregacio: 'DIA' },
            ],
        };
        expect(isIndicatorsStepValid('GRAFIC', base)).toBe(true);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            indicadorsInfo: [
                { indicador: { id: 1 }, titol: 'A', agregacio: 'PERCENTAGE' },
                { indicador: { id: 2 }, titol: 'B', agregacio: 'SUM' },
            ],
        })).toBe(false);
        expect(isIndicatorsStepValid('GRAFIC', {
            ...base,
            indicadorsInfo: [
                { indicador: { id: 1 }, titol: 'A', agregacio: 'MAX', unitatAgregacio: 'MES' },
            ],
        })).toBe(false);
    });

    it('TAULA_rebutjaColumnaOrdenacioForaDeRangILimitNoPositiu', () => {
        const base = {
            columnes: [{ indicador: { id: 1 }, titol: 'Visites', agregacio: 'SUM' }],
            dimensioAgrupacio: { id: 9 },
        };
        expect(isIndicatorsStepValid('TAULA', base)).toBe(true);
        expect(isIndicatorsStepValid('TAULA', { ...base, columnaOrdenacio: 0, limitResultats: 10 })).toBe(true);
        expect(isIndicatorsStepValid('TAULA', { ...base, columnaOrdenacio: -1 })).toBe(false);
        expect(isIndicatorsStepValid('TAULA', { ...base, columnaOrdenacio: 1 })).toBe(false);
        expect(isIndicatorsStepValid('TAULA', { ...base, columnaOrdenacio: 0, limitResultats: 0 })).toBe(false);
        expect(isIndicatorsStepValid('TAULA', { ...base, columnaOrdenacio: 0, limitResultats: -3 })).toBe(false);
    });

    it('isPeriodStepValid_validaPresetCountIRangsDePeriodeEspecific', () => {
        expect(isPeriodStepValid({ periodeMode: 'PRESET', presetPeriode: 'DARRERS_7_DIES' })).toBe(true);
        expect(isPeriodStepValid({ periodeMode: 'PRESET', presetPeriode: 'DARRERS_N_DIES' })).toBe(false);
        expect(isPeriodStepValid({ periodeMode: 'PRESET', presetPeriode: 'DARRERS_N_DIES', presetCount: 0 })).toBe(false);
        expect(isPeriodStepValid({ periodeMode: 'PRESET', presetPeriode: 'DARRERS_N_DIES', presetCount: 10 })).toBe(true);

        const baseSpec = {
            periodeMode: 'ABSOLUT',
            absolutTipus: 'SPECIFIC_PERIOD_OF_YEAR',
            absolutAnyReferencia: 'CURRENT_YEAR',
            absolutPeriodeUnitat: 'MES',
            absolutPeriodeInici: 1,
            absolutPeriodeFi: 12,
        };
        expect(isPeriodStepValid(baseSpec)).toBe(true);
        expect(isPeriodStepValid({ ...baseSpec, absolutPeriodeFi: 15 })).toBe(false);
        expect(isPeriodStepValid({ ...baseSpec, absolutPeriodeInici: 6, absolutPeriodeFi: 3 })).toBe(false);
        expect(isPeriodStepValid({ ...baseSpec, absolutPeriodeUnitat: 'TRIMESTRE', absolutPeriodeInici: 1, absolutPeriodeFi: 5 })).toBe(false);
        expect(isPeriodStepValid({ ...baseSpec, absolutPeriodeUnitat: 'TRIMESTRE', absolutPeriodeInici: 1, absolutPeriodeFi: 4 })).toBe(true);

        // DATE_RANGE invertit vs vàlid vs obert
        expect(isPeriodStepValid({
            periodeMode: 'ABSOLUT',
            absolutTipus: 'DATE_RANGE',
            absolutDataInici: '2026-06-15',
            absolutDataFi: '2026-06-01',
        })).toBe(false);
        expect(isPeriodStepValid({
            periodeMode: 'ABSOLUT',
            absolutTipus: 'DATE_RANGE',
            absolutDataInici: '2026-06-15',
            absolutDataFi: '2026-06-15',
        })).toBe(true);
        expect(isPeriodStepValid({
            periodeMode: 'ABSOLUT',
            absolutTipus: 'DATE_RANGE',
            absolutDataInici: '2026-06-15',
        })).toBe(true);

        // SETMANA 53: invàlid per a SPECIFIC_YEAR de 52 setmanes (2025), vàlid per a 2026 (53) i CURRENT_YEAR
        expect(isPeriodStepValid({
            ...baseSpec,
            absolutAnyReferencia: 'SPECIFIC_YEAR',
            absolutAnyValor: 2025,
            absolutPeriodeUnitat: 'SETMANA',
            absolutPeriodeInici: 1,
            absolutPeriodeFi: 53,
        })).toBe(false);
        expect(isPeriodStepValid({
            ...baseSpec,
            absolutAnyReferencia: 'SPECIFIC_YEAR',
            absolutAnyValor: 2025,
            absolutPeriodeUnitat: 'SETMANA',
            absolutPeriodeInici: 1,
            absolutPeriodeFi: 52,
        })).toBe(true);
        expect(isPeriodStepValid({
            ...baseSpec,
            absolutAnyReferencia: 'SPECIFIC_YEAR',
            absolutAnyValor: 2026,
            absolutPeriodeUnitat: 'SETMANA',
            absolutPeriodeInici: 1,
            absolutPeriodeFi: 53,
        })).toBe(true);
        expect(isPeriodStepValid({
            ...baseSpec,
            absolutAnyReferencia: 'CURRENT_YEAR',
            absolutPeriodeUnitat: 'SETMANA',
            absolutPeriodeInici: 1,
            absolutPeriodeFi: 53,
        })).toBe(true);
    });
});
