import {fireEvent, render, screen} from '@testing-library/react';
import {createTheme, ThemeProvider} from '@mui/material/styles';
import {describe, expect, it, vi} from 'vitest';
import GraficWidgetVisualization from './GraficWidgetVisualization';

type MockAxis = { scaleType?: string; tickLabelInterval?: (value: unknown, index: number) => boolean };

vi.mock('@mui/x-charts', () => ({
    BarChart: ({margin, xAxis, yAxis, layout, series}: { margin?: { bottom?: number }; xAxis?: MockAxis[]; yAxis?: MockAxis[]; layout?: string; series?: { data: (number | null)[] }[] }) => {
        const bandAxis = xAxis?.find((axis) => axis.scaleType === 'band');
        return (
            <div
                data-testid="bar-chart"
                data-layout={layout}
                data-series={JSON.stringify(series?.map((serie) => serie.data))}
                data-x-scale-type={xAxis?.[0]?.scaleType}
                data-y-scale-type={yAxis?.[0]?.scaleType}
                data-margin-bottom={margin?.bottom}
                data-band-tick-label-interval={bandAxis ? String(bandAxis.tickLabelInterval?.('x', 0)) : undefined}
            >
                BarChart
            </div>
        );
    },
    LineChart: ({margin, xAxis, series}: { margin?: { bottom?: number }; xAxis?: MockAxis[]; series?: { data: (number | null)[] }[] }) => {
        const bandAxis = xAxis?.find((axis) => axis.scaleType === 'band');
        return (
            <div
                data-testid="line-chart"
                data-series={JSON.stringify(series?.map((serie) => serie.data))}
                data-margin-bottom={margin?.bottom}
                data-band-tick-label-interval={bandAxis ? String(bandAxis.tickLabelInterval?.('x', 0)) : undefined}
            >
                LineChart
            </div>
        );
    },
    PieChart: () => <div data-testid="pie-chart">PieChart</div>,
    ChartsTooltip: () => <div data-testid="charts-tooltip">Tooltip</div>,
    ChartsLegend: () => <div data-testid="charts-legend">Legend</div>,
    SparkLineChart: ({data}: { data?: number[] }) => <div data-testid="spark-line-chart" data-data={JSON.stringify(data)}>SparkLine</div>,
    Gauge: ({value, valueMin, valueMax, text, sx}: { value?: number; valueMin?: number; valueMax?: number; text?: (params: { value: number | null }) => string; sx?: () => Record<string, { fill?: string }> }) => {
        const style = sx ? sx() : undefined;
        const arcFill = style?.['& .valueArc']?.fill;
        return (
            <div data-testid="gauge-chart" data-value={value} data-value-min={valueMin} data-value-max={valueMax} data-text={text ? text({ value: value ?? null }) : undefined} data-value-arc-fill={arcFill}>Gauge</div>
        );
    },
    XAxis: () => null,
    YAxis: () => null,
    LineSeries: () => null,
    gaugeClasses: {valueArc: 'valueArc', referenceArc: 'referenceArc'},
}));

vi.mock('../salut/SalutErrorBoundaryFallback', () => ({
    SalutErrorBoundaryFallback: (props: { error?: { message?: string; stack?: string } }) => (
        <div data-testid="salut-error-boundary-fallback" data-error={JSON.stringify(props.error ?? null)} />
    ),
}));

const renderComponent = (ui: React.ReactElement) =>
    render(<ThemeProvider theme={createTheme()}>{ui}</ThemeProvider>);

describe('GraficWidgetVisualization', () => {
    it('GraficWidgetVisualization_quanEsRenderitzaEnModeBar_mostraElGraficIElTextBase', () => {
        // Comprova que el component mostra el gràfic corresponent i les dades textuals bàsiques.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic principal"
                descripcio="Descripció resum"
                entornCodi="PRO"
                tipusGrafic="BAR_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByText('Gràfic principal')).toBeInTheDocument();
        expect(screen.getByText('PRO')).toBeInTheDocument();
        expect(screen.getByTestId('bar-chart')).toBeInTheDocument();
        expect(screen.getByText('Descripció resum')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_enModeBar_reservaProuMarInferiorPerEtiquetesDeCategoriaIEixTitol', () => {
        // Regressió: amb poc marge inferior, MUI X-Charts amaga les etiquetes de categoria de l'eix X
        // (només queda visible el títol genèric de l'eix), tot i que les dades de cada categoria s'hi passen.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic principal"
                tipusGrafic="BAR_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const marginBottom = Number(screen.getByTestId('bar-chart').getAttribute('data-margin-bottom'));
        expect(marginBottom).toBeGreaterThanOrEqual(20);
    });

    it('GraficWidgetVisualization_enModeLine_reservaProuMarInferiorPerEtiquetesDeCategoriaIEixTitol', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic línia"
                tipusGrafic="LINE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const marginBottom = Number(screen.getByTestId('line-chart').getAttribute('data-margin-bottom'));
        expect(marginBottom).toBeGreaterThanOrEqual(20);
    });

    it('GraficWidgetVisualization_enModeBar_forcaMostrarTotesLesEtiquetesDeCategoria', () => {
        // Regressió: per defecte MUI X-Charts amaga (tickLabelInterval: 'auto') les etiquetes que calcula que
        // se solaparien amb l'anterior — amb moltes categories (p. ex. un any de mesos) això acaba amagant-les
        // TOTES en comptes de només les que no hi caben. S'ha de forçar que es mostrin totes.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic principal"
                tipusGrafic="BAR_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('bar-chart').getAttribute('data-band-tick-label-interval')).toBe('true');
    });

    it.each([
        [false, 'vertical', 'band', 'linear'],
        [true, 'horizontal', 'linear', 'band'],
    ])('GraficWidgetVisualization_enModeBarAmbBarHorizontal%s_assignaLEixBandALEixDeLaBase', (barHorizontal, layout, xScaleType, yScaleType) => {
        // Regressió: MUI X-Charts llança "should be of type band" si l'eix de categories no és el de la base
        // de les barres (X en vertical, Y en horitzontal), i això tombava la pantalla de disseny en blanc.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic principal"
                tipusGrafic="BAR_CHART"
                barHorizontal={barHorizontal}
            />
        );

        const chart = screen.getByTestId('bar-chart');
        expect(chart.getAttribute('data-layout')).toBe(layout);
        expect(chart.getAttribute('data-x-scale-type')).toBe(xScaleType);
        expect(chart.getAttribute('data-y-scale-type')).toBe(yScaleType);
    });

    it.each<['BAR_CHART' | 'LINE_CHART', string]>([['BAR_CHART', 'bar-chart'], ['LINE_CHART', 'line-chart']])(
        'GraficWidgetVisualization_ambFilaNull_%s_passaNullISeguixPassantZeroPerAZero',
        (tipusGrafic, testId) => {
            // Un període sense dades (null) ha de ser un buit; un "0" real segueix sent 0.
            renderComponent(
                <GraficWidgetVisualization
                    titol="Gràfic"
                    tipusGrafic={tipusGrafic}
                    columnaAgregacio="agregacio"
                    dades={[
                        {agregacio: 'a', v: null},
                        {agregacio: 'b', v: '0'},
                        {agregacio: 'c', v: '5'},
                    ]}
                />
            );

            expect(JSON.parse(screen.getByTestId(testId).getAttribute('data-series') || 'null')).toEqual([[null, 0, 5]]);
        }
    );

    it.each<['BAR_CHART' | 'LINE_CHART', string]>([['BAR_CHART', 'bar-chart'], ['LINE_CHART', 'line-chart']])(
        'GraficWidgetVisualization_ambPrimeraFilaSenseClauDeSerie_%s_recullClausDeTotesLesFiles',
        (tipusGrafic, testId) => {
            // Jackson `non_null` omet propietats null del mapa, deixant la primera fila només amb la clau d'agrupació.
            renderComponent(
                <GraficWidgetVisualization
                    titol="Gràfic"
                    tipusGrafic={tipusGrafic}
                    columnaAgregacio="agregacio"
                    dades={[
                        {agregacio: 'a'},
                        {agregacio: 'b', v: '0'},
                        {agregacio: 'c', v: '5'},
                    ]}
                />
            );

            expect(JSON.parse(screen.getByTestId(testId).getAttribute('data-series') || 'null')).toEqual([[null, 0, 5]]);
        }
    );

    it.each<['BAR_CHART' | 'LINE_CHART', string]>([['BAR_CHART', 'bar-chart'], ['LINE_CHART', 'line-chart']])(
        'GraficWidgetVisualization_ambMultiSerieSenseSegonaSerieALaPrimeraFila_%s_recullTotesLesSeries',
        (tipusGrafic, testId) => {
            renderComponent(
                <GraficWidgetVisualization
                    titol="Gràfic"
                    tipusGrafic={tipusGrafic}
                    columnaAgregacio="agregacio"
                    dades={[
                        {agregacio: 'a', v1: 10},
                        {agregacio: 'b', v1: 20, v2: 5},
                    ]}
                />
            );

            expect(JSON.parse(screen.getByTestId(testId).getAttribute('data-series') || 'null')).toEqual([
                [10, 20],
                [null, 5],
            ]);
        }
    );

    it('GraficWidgetVisualization_enModeLine_forcaMostrarTotesLesEtiquetesDeCategoria', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic línia"
                tipusGrafic="LINE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('line-chart').getAttribute('data-band-tick-label-interval')).toBe('true');
    });

    it('GraficWidgetVisualization_quanCanviaElTipus_renderitzaElComponentDeGraficEsperat', () => {
        // Verifica que el component selecciona el render correcte segons el tipus de gràfic.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic línia"
                tipusGrafic="LINE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('line-chart')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanHiHaError_mostraLEstatDerror', () => {
        // Comprova que el component substitueix el gràfic pel bloc d'error quan la càrrega falla.
        renderComponent(
            <GraficWidgetVisualization
                error={true}
                errorMsg="Error del gràfic"
                errorTrace="Traça del gràfic"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const fallback = screen.getByTestId('salut-error-boundary-fallback');
        expect(JSON.parse(fallback.getAttribute('data-error') || 'null')).toEqual({
            message: 'Error del gràfic',
            stack: 'Traça del gràfic',
        });
    });

    it('GraficWidgetVisualization_quanRepOnClick_invocaElCallbackEnClicar', () => {
        // Verifica que el contenidor principal permet reaccionar a clics externs.
        const onClick = vi.fn();
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic clicable"
                tipusGrafic="PIE_CHART"
                onClick={onClick}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        fireEvent.click(screen.getByText('Gràfic clicable'));

        expect(onClick).toHaveBeenCalledTimes(1);
    });

    it('GraficWidgetVisualization_quanEsRenderitzaEnModePie_mostraElPieChart', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic circular"
                tipusGrafic="PIE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('pie-chart')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanEsRenderitzaEnModeGauge_mostraElGauge', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('gauge-chart')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanEsGaugeSenseDadesIAmbRangsPerDefecte_usaElPrimerColorDeLaPaleta', () => {
        // El valor de mostra (75) coincidia exactament amb el segon llindar per defecte de
        // gaugeRangs ('50,75,100'), fent que getColor saltés sempre al tercer color de la
        // paleta i el primer (i el segon) mai es mostressin a la previsualització.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).toHaveAttribute('data-value-arc-fill', '#1f77b4');
    });

    it('GraficWidgetVisualization_quanEsGaugeAmbDosIndicadorsIModeNumeric_elMaximVeDelSegonIndicador', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusValors="NUMERIC"
                dades={[{ value: 40, max: 200 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).toHaveAttribute('data-value', '40');
        expect(gauge).toHaveAttribute('data-value-max', '200');
    });

    it('GraficWidgetVisualization_quanEsGaugeAmbDosIndicadorsIModePercentatge_calculaElPercentatge', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusValors="PERCENTAGE"
                dades={[{ value: 40, max: 200 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).toHaveAttribute('data-value', '20');
        expect(gauge).toHaveAttribute('data-value-min', '0');
        expect(gauge).toHaveAttribute('data-value-max', '100');
    });

    it('GraficWidgetVisualization_quanEsGaugePercentatgeSenseMaxim_noDividiuPerZeroIMostraZero', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusValors="PERCENTAGE"
                dades={[{ value: 40 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).toHaveAttribute('data-value', '0');
    });

    it('GraficWidgetVisualization_quanEsRenderitzaEnModeSparkLine_mostraElSparkLine', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic sparkline"
                tipusGrafic="SPARK_LINE_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('spark-line-chart')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanSparkLineTeValorsBuits_noElsMostraCom0', () => {
        // Un període sense dades (null) no s'ha de pintar com a 0; un "0" real segueix sent 0.
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic sparkline"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '1/1/2026', v: 5},
                    {agrupacio: '2/1/2026', v: null},
                    {agrupacio: '3/1/2026', v: 0},
                    {agrupacio: '4/1/2026', v: 3},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('spark-line-chart')).toHaveAttribute('data-data', JSON.stringify([5, 0, 3]));
    });

    it('GraficWidgetVisualization_quanSparkLinePrimeraFilaOmetLaClau_recullClauDeFilesPosteriors', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic sparkline"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '1/1/2026'},
                    {agrupacio: '2/1/2026', v: 5},
                    {agrupacio: '3/1/2026', v: 0},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('spark-line-chart')).toHaveAttribute('data-data', JSON.stringify([5, 0]));
    });

    it('GraficWidgetVisualization_quanEsRenderitzaEnModeScatter_mostraMissatgePendent', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic scatter"
                tipusGrafic="SCATTER_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByText(/Scatter Chart \(Pendent d'implementació\)/)).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanEsRenderitzaEnModeHeatmap_mostraMissatgePendent', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic heatmap"
                tipusGrafic="HEATMAP_CHART"
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByText(/Heatmap Chart \(Pendent d'implementació\)/)).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanEstaEnModeLoading_mostraSkeleton', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic carregant"
                tipusGrafic="BAR_CHART"
                loading={true}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.queryByText('Gràfic carregant')).not.toBeInTheDocument();
        expect(screen.queryByTestId('bar-chart')).not.toBeInTheDocument();
    });

});
