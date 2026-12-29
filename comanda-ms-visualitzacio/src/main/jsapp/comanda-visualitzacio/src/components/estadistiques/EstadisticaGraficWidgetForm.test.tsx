import { render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import EstadisticaGraficWidgetForm from './EstadisticaGraficWidgetForm';

const mocks = vi.hoisted(() => ({
    useFormContextMock: vi.fn(),
    setFieldValueMock: vi.fn(),
    fieldOnChanges: {} as Record<string, ((value: any) => void) | undefined>,
    tMock: vi.fn((selector: any) =>
        selector({
            page: {
                widget: {
                    form: {
                        grafic: 'Widget gràfic',
                        configVisual: 'Configuració visual',
                        preview: 'Previsualització',
                        configGeneral: 'Configuració general',
                        graficBar: 'Config barres',
                        graficLin: 'Config línies',
                        configFont: 'Configuració de fonts',
                        help: {
                            tipusDades: 'Ajuda tipus dades',
                            tempsAgrupacio: 'Ajuda temps agrupació',
                            agregacio: 'Ajuda agregació',
                            unitatAgregacio: 'Ajuda unitat agregació',
                            agruparPerDimensioDescomposicio: 'Ajuda agrupar per dimensió',
                        },
                    },
                    atributsVisuals: {
                        colorText: 'Color text',
                        colorFons: 'Color fons',
                        mostrarVora: 'Mostrar vora',
                        colorVora: 'Color vora',
                        ampleVora: 'Ample vora',
                        mostrarReticula: 'Mostrar retícula',
                        barStacked: 'Apilar barres',
                        barHorizontal: 'Barres horitzontals',
                        lineShowPoints: 'Mostrar punts',
                        area: 'Àrea',
                        lineSmooth: 'Línia suau',
                        lineWidth: 'Ample línia',
                        midaFontTitol: 'Mida títol',
                        midaFontDescripcio: 'Mida descripció',
                    },
                    grafic: {
                        indicadors: 'Indicadors',
                    },
                },
                plantilla: {
                    sample: {
                        chartTitle: 'Títol del gràfic',
                    },
                },
            },
        })
    ),
}));

vi.mock('reactlib', () => ({
    FormField: ({
        name,
        disabled,
        required,
        hiddenEnumValues,
        componentProps,
        onChange,
    }: {
        name: string;
        disabled?: boolean;
        required?: boolean;
        hiddenEnumValues?: string[];
        componentProps?: { checked?: boolean };
        onChange?: (value: any) => void;
    }) => {
        mocks.fieldOnChanges[name] = onChange;
        return (
            <div
                data-testid={`field-${name}`}
                data-disabled={disabled ? 'true' : 'false'}
                data-required={required ? 'true' : 'false'}
                data-checked={componentProps?.checked !== undefined ? String(componentProps.checked) : ''}
                data-hidden-enum-values={(hiddenEnumValues ?? []).join(',')}
            >
                {name}
            </div>
        );
    },
    useFormContext: () => mocks.useFormContextMock(),
}));

vi.mock('react-i18next', () => ({
    useTranslation: () => ({ t: mocks.tMock }),
}));

vi.mock('./EstadisticaWidgetFormFields', () => ({
    default: ({ children }: { children: React.ReactNode }) => <div data-testid="widget-form-fields">{children}</div>,
    FieldHelp: ({ text }: { text: string }) => <div data-testid="field-help">{text}</div>,
}));

vi.mock('./WidgetPreview', () => ({
    WidgetPreview: ({ widgetType, widgetData }: { widgetType: string; widgetData: any }) => (
        <div data-testid="widget-preview" data-colors-paleta={widgetData.colorsPaleta ?? ''}>
            {widgetType} - {widgetData.titol}
        </div>
    ),
}));

vi.mock('./VisualAttributesPanel', () => ({
    default: ({ title, children }: { title: string; children: React.ReactNode }) => (
        <div data-testid="visual-panel">
            <div>{title}</div>
            {children}
        </div>
    ),
}));

vi.mock('../ColorPaletteSelector', () => ({
    default: () => <div data-testid="color-palette-selector">palette</div>,
}));

vi.mock('./ColumnesTable.tsx', () => ({
    default: ({
        name,
        hiddenAgregacioValues,
        hiddenUnitatValues,
    }: {
        name: string;
        hiddenAgregacioValues?: string[];
        hiddenUnitatValues?: string[];
    }) => (
        <div
            data-testid={`columnes-table-${name}`}
            data-hidden-agregacio-values={(hiddenAgregacioValues ?? []).join(',')}
            data-hidden-unitat-values={(hiddenUnitatValues ?? []).join(',')}
        >
            {name}
        </div>
    ),
}));

vi.mock('../FormFieldCustomAdvancedSearch', () => ({
    default: ({ name, required }: { name: string; required?: boolean }) => (
        <div data-testid={`advanced-search-${name}`} data-required={required ? 'true' : 'false'}>
            {name}
        </div>
    ),
}));

describe('EstadisticaGraficWidgetForm', () => {
    afterEach(() => {
        mocks.fieldOnChanges = {};
        vi.clearAllMocks();
    });

    it('EstadisticaGraficWidgetForm_quanEsMuntaSenseLineWidth_inicialitzaElValorPerDefecte', () => {
        // Comprova que el formulari fixa `lineWidth` a 2 la primera vegada si no hi havia valor.
        mocks.useFormContextMock.mockReturnValue({
            data: {},
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('lineWidth', 2);
    });

    it('EstadisticaGraficWidgetForm_quanEsBarChartAmbUnIndicador_mostraElsCampsEspecifics', () => {
        // Verifica que el mode de gràfic de barres exposa els camps de tipus i configuració propis.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR',
                mostrarVora: true,
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByText('Widget gràfic')).toBeInTheDocument();
        expect(screen.getByTestId('advanced-search-indicador')).toBeInTheDocument();
        expect(screen.getByTestId('field-barStacked')).toBeInTheDocument();
        expect(screen.getByTestId('field-barHorizontal')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorVora')).toBeInTheDocument();
        expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute('data-disabled', 'true');
        expect(screen.getByTestId('widget-preview')).toHaveTextContent('GRAFIC - Títol del gràfic');
    });

    it.each([
        ['MIN', 'false', 'false'],
        ['MAX', 'false', 'false'],
        ['AVERAGE', 'false', 'true'],
        ['INITIAL', 'true', 'false'],
    ])('EstadisticaGraficWidgetForm_ambAgregacio%s_unitatAgregacioDisabled%s_required%s', (agregacio, disabled, required) => {
        // La unitat s'habilita per AVERAGE, MAX i MIN, però només és obligatòria per AVERAGE.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR',
                agregacio,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        const field = screen.getByTestId('field-unitatAgregacio');
        expect(field).toHaveAttribute('data-disabled', disabled);
        expect(field).toHaveAttribute('data-required', required);
    });

    it('EstadisticaGraficWidgetForm_quanEsVarisIndicadors_mostraLaTaulaDIndicadors', () => {
        // Comprova que el mode de diversos indicadors delega la configuració a `ColumnesTable`.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'LINE_CHART',
                tipusDades: 'VARIS_INDICADORS',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('columnes-table-indicadorsInfo')).toBeInTheDocument();
        expect(screen.getByTestId('color-palette-selector')).toBeInTheDocument();
    });

    it('EstadisticaGraficWidgetForm_quanNoHiHaColorsPaletaPropia_noEnviaCapValorPerDefecteALaPrevisualitzacio', () => {
        // La previsualització ha de poder aplicar els colors de la plantilla: si aquí s'enviàs un
        // valor per defecte, resolveWidgetStyles el consideraria una sobreescriptura i mai es veurien
        // els colors de la plantilla al gràfic (bug reportat: "no mostra correctament els colors").
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, tipusGrafic: 'BAR_CHART' },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('widget-preview')).toHaveAttribute('data-colors-paleta', '');
    });

    it('EstadisticaGraficWidgetForm_quanEsUnIndicadorAmbDescomposicio_ordenaCampsEn3FilesIMarcaElsObligatoris', () => {
        // Reprodueix l'ordre demanat: 1a fila (tipus gràfic, tipus dades), 2a fila (indicador, títol,
        // agregació, unitat), 3a fila (temps agrupació, checkbox, dimensió de descomposició). A més,
        // els camps que el backend només valida via el validador de creuament de camps (no @NotNull al
        // model) han de mostrar-se igualment com a obligatoris quan calgui.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'LINE_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { container } = render(<EstadisticaGraficWidgetForm />);

        const relevantTestIds = new Set([
            'field-tipusGrafic',
            'field-tipusDades',
            'advanced-search-indicador',
            'field-titolIndicador',
            'field-agregacio',
            'field-unitatAgregacio',
            'field-tempsAgrupacio',
            'field-agruparPerDimensioDescomposicio',
            'field-descomposicioDimensio',
        ]);
        const order = Array.from(container.querySelectorAll('[data-testid]'))
            .map(el => el.getAttribute('data-testid'))
            .filter((id): id is string => !!id && relevantTestIds.has(id));
        expect(order).toEqual([
            'field-tipusGrafic',
            'field-tipusDades',
            'advanced-search-indicador',
            'field-titolIndicador',
            'field-agregacio',
            'field-unitatAgregacio',
            'field-tempsAgrupacio',
            'field-agruparPerDimensioDescomposicio',
            'field-descomposicioDimensio',
        ]);

        expect(screen.getByTestId('field-tipusGrafic')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('field-tipusDades')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('advanced-search-indicador')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('field-titolIndicador')).toHaveAttribute('data-required', 'false');
        expect(screen.getByTestId('field-agregacio')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute('data-required', 'false');
        expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('field-descomposicioDimensio')).toHaveAttribute('data-required', 'true');
    });

    it('EstadisticaGraficWidgetForm_quanSActivaAgruparPerDimensio_tempsAgrupacioDeixaDeSerObligatoriIUnitatSiEsAverage', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'LINE_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agregacio: 'AVERAGE',
                agruparPerDimensioDescomposicio: true,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute('data-required', 'true');
        expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-required', 'false');
        expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-disabled', 'true');
    });

    it('EstadisticaGraficWidgetForm_quanEsGaugeChartAmbDosIndicadors_mostraElsCampsDelIndicadorMaxIElSelectorTipusValors', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                agregacio: 'SUM',
                agregacioMax: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('advanced-search-indicador')).toBeInTheDocument();
        expect(screen.getByTestId('advanced-search-indicadorMax')).toBeInTheDocument();
        expect(screen.getByTestId('field-titolIndicadorMax')).toBeInTheDocument();
        expect(screen.getByTestId('field-agregacioMax')).toBeInTheDocument();
        expect(screen.getByTestId('field-unitatAgregacioMax')).toBeInTheDocument();
        expect(screen.getByTestId('field-tipusValors')).toBeInTheDocument();
        expect(screen.queryByTestId('field-gaugeMax')).not.toBeInTheDocument();
    });

    it('EstadisticaGraficWidgetForm_quanEsGaugeChartAmbUnIndicador_mostraGaugeMaxIAmagaCampsDeDosIndicadors', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'UN_INDICADOR',
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('field-gaugeMax')).toBeInTheDocument();
        expect(screen.queryByTestId('advanced-search-indicadorMax')).not.toBeInTheDocument();
        expect(screen.queryByTestId('field-tipusValors')).not.toBeInTheDocument();
    });

    it('EstadisticaGraficWidgetForm_amagaTipusGraficNoSuportats', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 } },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('field-tipusGrafic')).toHaveAttribute(
            'data-hidden-enum-values',
            'SCATTER_CHART,HEATMAP_CHART'
        );
    });

    it('EstadisticaGraficWidgetForm_quanEsPieOGauge_amagaDifferenceAAgregacionsITaula', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'PIE_CHART',
                tipusDades: 'VARIS_INDICADORS',
                tempsAgrupacio: 'DIA',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('columnes-table-indicadorsInfo')).toHaveAttribute(
            'data-hidden-agregacio-values',
            'FIRST_SEEN,LAST_SEEN,DIFFERENCE'
        );
        expect(screen.getByTestId('columnes-table-indicadorsInfo')).toHaveAttribute(
            'data-hidden-unitat-values',
            ''
        );
        unmount();

        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                agregacio: 'AVERAGE',
                agregacioMax: 'MAX',
                tempsAgrupacio: 'DIA',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount: unmountGauge } = render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('field-agregacio')).toHaveAttribute(
            'data-hidden-enum-values',
            'FIRST_SEEN,LAST_SEEN,DIFFERENCE,PERCENTAGE'
        );
        expect(screen.getByTestId('field-agregacioMax')).toHaveAttribute(
            'data-hidden-enum-values',
            'FIRST_SEEN,LAST_SEEN,DIFFERENCE,PERCENTAGE'
        );
        expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute(
            'data-hidden-enum-values',
            ''
        );
        expect(screen.getByTestId('field-unitatAgregacioMax')).toHaveAttribute(
            'data-hidden-enum-values',
            ''
        );
        unmountGauge();

        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'VARIS_INDICADORS',
                tempsAgrupacio: 'DIA',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('columnes-table-indicadorsInfo')).toHaveAttribute(
            'data-hidden-unitat-values',
            'SETMANA,MES,TRIMESTRE,ANY'
        );
    });

    it('EstadisticaGraficWidgetForm_quanSActivaAgruparPerDimensio_noAmagaCapUnitatAgregacio', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agregacio: 'AVERAGE',
                tempsAgrupacio: 'DIA',
                agruparPerDimensioDescomposicio: true,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute('data-hidden-enum-values', '');
    });

    it('EstadisticaGraficWidgetForm_ambVarisIndicadorsIAgruparPerDimensioObsolet_mantéTempsAgrupacioHabilitatIObligatori', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'VARIS_INDICADORS',
                agruparPerDimensioDescomposicio: true,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);

        expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-disabled', 'false');
        expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-required', 'true');
    });

    it('EstadisticaGraficWidgetForm_enCanviarTipusDadesForaDeDescomposicio_netejaAgruparPerDimensio', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agruparPerDimensioDescomposicio: true,
                descomposicioDimensio: { id: 9, nom: 'Departament' },
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusDades?.('VARIS_INDICADORS');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agruparPerDimensioDescomposicio', false);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('descomposicioDimensio', null);
        unmount();

        // Canviar de BAR_CHART (UN_INDICADOR_AMB_DESCOMPOSICIO) a GAUGE_CHART també neteja descomposicioDimensio
        mocks.setFieldValueMock.mockClear();
        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusGrafic?.('GAUGE_CHART');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tipusDades', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agruparPerDimensioDescomposicio', false);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('descomposicioDimensio', null);
    });

    it('EstadisticaGraficWidgetForm_enCanviarDePieAGauge_netejaTipusDadesIAgregacionsIncompatibles', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'PIE_CHART',
                tipusDades: 'VARIS_INDICADORS',
                indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'DIFFERENCE' }],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusGrafic?.('GAUGE_CHART');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tipusDades', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('indicadorsInfo', [{ indicador: { id: 1 }, titol: 'A' }]);
    });

    it('EstadisticaGraficWidgetForm_enCanviarDeBarAGaugeAmbUnIndicadorPercentage_netejaAgregacio', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR',
                agregacio: 'PERCENTAGE',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusGrafic?.('GAUGE_CHART');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agregacio', null);
    });

    it('EstadisticaGraficWidgetForm_perGaugeIPie_deshabilitaTempsAgrupacioINoRestringeixUnitatAgregacio', () => {
        for (const [tipusGrafic, tipusDades] of [
            ['GAUGE_CHART', 'UN_INDICADOR'],
            ['PIE_CHART', 'UN_INDICADOR_AMB_DESCOMPOSICIO'],
        ] as const) {
            mocks.useFormContextMock.mockReturnValue({
                data: {
                    aplicacio: { id: 7 },
                    tipusGrafic,
                    tipusDades,
                    agregacio: 'MAX',
                    tempsAgrupacio: 'DIA',
                },
                apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            });

            const { unmount } = render(<EstadisticaGraficWidgetForm />);

            expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-disabled', 'true');
            expect(screen.getByTestId('field-tempsAgrupacio')).toHaveAttribute('data-required', 'false');
            expect(screen.getByTestId('field-unitatAgregacio')).toHaveAttribute('data-hidden-enum-values', '');
            unmount();
        }
    });

    it('EstadisticaGraficWidgetForm_enReduirTempsAgrupacio_netejaUnitatsMesGruixudes', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR',
                agregacio: 'AVERAGE',
                unitatAgregacio: 'MES',
                tempsAgrupacio: 'ANY',
                indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'AVERAGE', unitatAgregacio: 'TRIMESTRE' }],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tempsAgrupacio?.('DIA');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('unitatAgregacio', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('indicadorsInfo', [
            { indicador: { id: 1 }, titol: 'A', agregacio: 'AVERAGE' },
        ]);
    });

    it('EstadisticaGraficWidgetForm_quanTempsAgrupacioEsDia_amagaINetejaDifference', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR',
                agregacio: 'DIFFERENCE',
                tempsAgrupacio: 'DIA',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('field-agregacio')).toHaveAttribute(
            'data-hidden-enum-values',
            'FIRST_SEEN,LAST_SEEN,DIFFERENCE'
        );

        mocks.fieldOnChanges.tempsAgrupacio?.('DIA');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agregacio', null);
    });

    it('EstadisticaGraficWidgetForm_enCanviarTempsAgrupacioADiaAmbDifferenceIUnitatGruixuda_netejaAmbdosEnUnaSolaCrida', () => {
        // Regressió: dues crides separades a setFieldValue('indicadorsInfo', ...) sobre la mateixa clausura
        // sobreescrivien la primera i feien ressuscitar agregacio: 'DIFFERENCE' a la fila 0.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'VARIS_INDICADORS',
                tempsAgrupacio: 'ANY',
                indicadorsInfo: [
                    { indicador: { id: 1 }, titol: 'Diff', agregacio: 'DIFFERENCE' },
                    { indicador: { id: 2 }, titol: 'Mitjana', agregacio: 'AVERAGE', unitatAgregacio: 'MES' },
                    { indicador: { id: 3 }, titol: 'Legacy', agregacio: 'DIFFERENCE', unitatAgregacio: 'MES' },
                    { indicador: { id: 4 }, titol: 'Vàlida', agregacio: 'AVERAGE', unitatAgregacio: 'DIA' },
                ],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.setFieldValueMock.mockClear();

        mocks.fieldOnChanges.tempsAgrupacio?.('DIA');

        const indicadorsCalls = mocks.setFieldValueMock.mock.calls.filter(([field]) => field === 'indicadorsInfo');
        expect(indicadorsCalls).toHaveLength(1);
        expect(indicadorsCalls[0][1]).toEqual([
            { indicador: { id: 1 }, titol: 'Diff' },
            { indicador: { id: 2 }, titol: 'Mitjana', agregacio: 'AVERAGE' },
            { indicador: { id: 3 }, titol: 'Legacy' },
            { indicador: { id: 4 }, titol: 'Vàlida', agregacio: 'AVERAGE', unitatAgregacio: 'DIA' },
        ]);
    });

    it('EstadisticaGraficWidgetForm_enSortirDeDosIndicadors_netejaTipusValorsResidual', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                tipusValors: 'PERCENTAGE',
                agregacio: 'SUM',
                agregacioMax: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusDades?.('UN_INDICADOR');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tipusValors', null);
        unmount();

        mocks.setFieldValueMock.mockClear();
        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusGrafic?.('BAR_CHART');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tipusDades', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tipusValors', null);
    });

    it('EstadisticaGraficWidgetForm_quanAplicaTempsPassaAFalsACert_netejaUnitatsGruixudes', () => {
        // 1. De GAUGE_CHART (sense tempsAgrupacio efectiu, però amb tempsAgrupacio='DIA' legacy) a BAR_CHART
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'UN_INDICADOR',
                tempsAgrupacio: 'DIA',
                agregacio: 'MAX',
                unitatAgregacio: 'MES',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusGrafic?.('BAR_CHART');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('unitatAgregacio', null);
        unmount();

        // 2. De UN_INDICADOR_AMB_DESCOMPOSICIO (agrupar=true + tempsAgrupacio='DIA' legacy) a VARIS_INDICADORS
        mocks.setFieldValueMock.mockClear();
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agruparPerDimensioDescomposicio: true,
                tempsAgrupacio: 'DIA',
                indicadorsInfo: [{ indicador: { id: 1 }, titol: 'A', agregacio: 'AVERAGE', unitatAgregacio: 'MES' }],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.tipusDades?.('VARIS_INDICADORS');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agruparPerDimensioDescomposicio', false);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('indicadorsInfo', [
            { indicador: { id: 1 }, titol: 'A', agregacio: 'AVERAGE' },
        ]);
    });

    it('EstadisticaGraficWidgetForm_enDesmarcarAgruparPerDimensio_netejaDifferenceIUnitatGruixuda', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agruparPerDimensioDescomposicio: true,
                tempsAgrupacio: 'DIA',
                agregacio: 'DIFFERENCE',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.agruparPerDimensioDescomposicio?.(false);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agregacio', null);
        unmount();

        mocks.setFieldValueMock.mockClear();
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agruparPerDimensioDescomposicio: true,
                tempsAgrupacio: 'DIA',
                agregacio: 'AVERAGE',
                unitatAgregacio: 'MES',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.fieldOnChanges.agruparPerDimensioDescomposicio?.(false);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('unitatAgregacio', null);
    });

    it('EstadisticaGraficWidgetForm_deshabilitaAgruparEnPieIAmagaGaugeMinEnDosIndicadorsPercentatge', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'PIE_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('field-agruparPerDimensioDescomposicio')).toHaveAttribute('data-disabled', 'true');
        expect(screen.getByTestId('field-agruparPerDimensioDescomposicio')).toHaveAttribute('data-checked', 'true');
        unmount();

        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                tipusValors: 'PERCENTAGE',
                agregacio: 'SUM',
                agregacioMax: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount: unmountPct } = render(<EstadisticaGraficWidgetForm />);
        expect(screen.queryByTestId('field-gaugeMin')).not.toBeInTheDocument();
        unmountPct();

        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'GAUGE_CHART',
                tipusDades: 'DOS_INDICADORS',
                tipusValors: 'NUMERIC',
                agregacio: 'SUM',
                agregacioMax: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        expect(screen.getByTestId('field-gaugeMin')).toBeInTheDocument();
    });

    it('EstadisticaGraficWidgetForm_enPassarAPieAmbDescomposicio_forcaAgruparPerDimensioACert', () => {
        // 1. Canviant de BAR_CHART (amb agruparPerDimensioDescomposicio=false) a PIE_CHART
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'BAR_CHART',
                tipusDades: 'UN_INDICADOR_AMB_DESCOMPOSICIO',
                agruparPerDimensioDescomposicio: false,
                tempsAgrupacio: 'MES',
                agregacio: 'SUM',
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        const { unmount } = render(<EstadisticaGraficWidgetForm />);
        mocks.setFieldValueMock.mockClear();
        mocks.fieldOnChanges.tipusGrafic?.('PIE_CHART');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agruparPerDimensioDescomposicio', true);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('tempsAgrupacio', null);
        unmount();

        // 2. Seleccionant UN_INDICADOR_AMB_DESCOMPOSICIO amb PIE_CHART ja seleccionat
        mocks.setFieldValueMock.mockClear();
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                tipusGrafic: 'PIE_CHART',
                tipusDades: 'VARIS_INDICADORS',
                agruparPerDimensioDescomposicio: false,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaGraficWidgetForm />);
        mocks.setFieldValueMock.mockClear();
        mocks.fieldOnChanges.tipusDades?.('UN_INDICADOR_AMB_DESCOMPOSICIO');

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('agruparPerDimensioDescomposicio', true);
    });
});
