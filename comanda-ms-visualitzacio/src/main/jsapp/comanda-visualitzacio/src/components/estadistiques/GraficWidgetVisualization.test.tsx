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
    PieChart: ({series}: { series?: { data?: { label?: string; value?: number }[] }[] }) => (
        <div
            data-testid="pie-chart"
            data-series={JSON.stringify(series?.[0]?.data?.map((d) => ({label: d.label, value: d.value})))}
        >
            PieChart
        </div>
    ),
    ChartsTooltip: () => <div data-testid="charts-tooltip">Tooltip</div>,
    ChartsLegend: () => <div data-testid="charts-legend">Legend</div>,
    SparkLineChart: ({data, xAxis}: { data?: (number | null)[]; xAxis?: { data?: unknown[] } }) => (
        <div
            data-testid="spark-line-chart"
            data-data={JSON.stringify(data)}
            data-xaxis={JSON.stringify(xAxis?.data)}
        >
            SparkLine
        </div>
    ),
    Gauge: ({value, valueMin, valueMax, text, sx}: { value?: number | null; valueMin?: number; valueMax?: number; text?: (params: { value: number | null }) => string; sx?: () => Record<string, { fill?: string }> }) => {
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

    it('GraficWidgetVisualization_quanEsGaugePercentatgeSenseMaxim_noDividiuPerZeroIMostraSenseDades', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusDades="DOS_INDICADORS"
                tipusValors="PERCENTAGE"
                dades={[{ value: 40 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).not.toHaveAttribute('data-value');
        expect(gauge).toHaveAttribute('data-text', '—');
    });

    it('GraficWidgetVisualization_quanEsGaugeNumericDosIndicadorsSenseMaxim_noCauAGaugeMaxIMostraSenseDades', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusDades="DOS_INDICADORS"
                tipusValors="NUMERIC"
                gaugeMax={100}
                dades={[{ value: 40, max: null }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).not.toHaveAttribute('data-value');
        expect(gauge).toHaveAttribute('data-text', '—');
    });

    it('GraficWidgetVisualization_quanEsGaugeBuit_mostraSenseDadesIDistingeixDeZeroReal', () => {
        const { unmount } = renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge buit"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                dades={[]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gaugeBuit = screen.getByTestId('gauge-chart');
        expect(gaugeBuit).not.toHaveAttribute('data-value');
        expect(gaugeBuit).toHaveAttribute('data-text', '—');
        unmount();

        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge zero real"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                dades={[{ value: 0 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const gaugeZero = screen.getByTestId('gauge-chart');
        expect(gaugeZero).toHaveAttribute('data-value', '0');
        expect(gaugeZero).toHaveAttribute('data-text', '0');
    });

    it('GraficWidgetVisualization_quanEsGaugeUnIndicadorAmbTipusValorsNullOResidual_usaGaugeMaxINoTractaComDosIndicadors', () => {
        for (const tipusValors of [null, 'NUMERIC', 'PERCENTAGE'] as const) {
            const {unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge 1 indicador"
                    tipusGrafic="GAUGE_CHART"
                    tipusDades="UN_INDICADOR"
                    tipusValors={tipusValors}
                    gaugeMin={0}
                    gaugeMax={100}
                    dades={[{value: 42}]}
                    mostrarVora={false}
                    ampleVora={1}
                />
            );
            const gauge = screen.getByTestId('gauge-chart');
            expect(gauge).toHaveAttribute('data-value', '42');
            expect(gauge).toHaveAttribute('data-value-max', '100');
            expect(gauge).toHaveAttribute('data-text', '42');
            unmount();
        }
    });

    it('GraficWidgetVisualization_quanEsGaugeDosIndicadorsAmbMaximZeroONegatiu_evitaNaNIIndicaSenseDades', () => {
        for (const dades of [
            [{ value: 0, max: 0 }],
            [{ value: 10, max: 0 }],
            [{ value: 10, max: -5 }],
        ]) {
            const { unmount } = renderComponent(
                <GraficWidgetVisualization
                    titol="Gràfic gauge"
                    tipusGrafic="GAUGE_CHART"
                    tipusValors="NUMERIC"
                    dades={dades}
                    mostrarVora={false}
                    ampleVora={1}
                />
            );
            const gauge = screen.getByTestId('gauge-chart');
            expect(gauge).not.toHaveAttribute('data-value');
            expect(Number(gauge.getAttribute('data-value-max'))).toBeGreaterThan(Number(gauge.getAttribute('data-value-min')));
            expect(gauge).toHaveAttribute('data-text', '—');
            unmount();
        }
    });

    it('GraficWidgetVisualization_quanEsGaugePercentatgeAmbMaximZeroONegatiu_noCalculaPercentatgeNegatiuNiDivisioPerZero', () => {
        for (const dades of [
            [{ value: 0, max: 0 }],
            [{ value: 10, max: 0 }],
            [{ value: 10, max: -2 }],
        ]) {
            const { unmount } = renderComponent(
                <GraficWidgetVisualization
                    titol="Gràfic gauge"
                    tipusGrafic="GAUGE_CHART"
                    tipusValors="PERCENTAGE"
                    dades={dades}
                    mostrarVora={false}
                    ampleVora={1}
                />
            );
            const gauge = screen.getByTestId('gauge-chart');
            expect(gauge).not.toHaveAttribute('data-value');
            expect(gauge).toHaveAttribute('data-value-min', '0');
            expect(gauge).toHaveAttribute('data-value-max', '100');
            expect(gauge).toHaveAttribute('data-text', '—');
            unmount();
        }
    });

    it('GraficWidgetVisualization_quanEsGaugeNumericAmbMaximInferiorAGaugeMin_evitaArcInvertit', () => {
        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic gauge"
                tipusGrafic="GAUGE_CHART"
                tipusValors="NUMERIC"
                gaugeMin={50}
                dades={[{ value: 30, max: 40 }]}
                mostrarVora={false}
                ampleVora={1}
            />
        );
        const gauge = screen.getByTestId('gauge-chart');
        expect(gauge).not.toHaveAttribute('data-value');
        expect(Number(gauge.getAttribute('data-value-max'))).toBeGreaterThan(50);
        expect(gauge).toHaveAttribute('data-text', '—');
    });

    it('GraficWidgetVisualization_quanEsGaugeAmbValorInferiorAlMinim_acotaArcAlMinimIMostraValorRealAlText', () => {
        // 1. Valor negatiu en NUMERIC (DOS_INDICADORS): arc acotat a valueMin (0), text conserva -5
        const {unmount: u1} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge negatiu numeric"
                tipusGrafic="GAUGE_CHART"
                tipusDades="DOS_INDICADORS"
                tipusValors="NUMERIC"
                gaugeMin={0}
                dades={[{value: -5, max: 100}]}
            />
        );
        const g1 = screen.getByTestId('gauge-chart');
        expect(g1).toHaveAttribute('data-value', '0');
        expect(g1).toHaveAttribute('data-text', '-5');
        u1();

        // 2. Valor negatiu en PERCENTAGE (<= -100%): arc acotat a 0, text conserva -150%
        const {unmount: u2} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge negatiu pct"
                tipusGrafic="GAUGE_CHART"
                tipusDades="DOS_INDICADORS"
                tipusValors="PERCENTAGE"
                dades={[{value: -150, max: 100}]}
            />
        );
        const g2 = screen.getByTestId('gauge-chart');
        expect(g2).toHaveAttribute('data-value', '0');
        expect(g2).toHaveAttribute('data-text', '-150%');
        u2();

        // 3. Previsualització amb gaugeMin > 35: arc acotat a 50, text conserva 35
        renderComponent(
            <GraficWidgetVisualization
                titol="Gauge preview min alt"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                gaugeMin={50}
                gaugeMax={100}
                preview={true}
            />
        );
        const g3 = screen.getByTestId('gauge-chart');
        expect(g3).toHaveAttribute('data-value', '50');
        expect(g3).toHaveAttribute('data-text', '35');
    });

    it('GraficWidgetVisualization_barLinePie_tractaValorsNoFinitsSeguramentIGaugeRangsIgnoraComaFinal', () => {
        const {unmount: uBar} = renderComponent(
            <GraficWidgetVisualization
                titol="Bar no finit"
                tipusGrafic="BAR_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '2026/01', v: 10},
                    {agrupacio: '2026/02', v: Number.NaN},
                    {agrupacio: '2026/03', v: Number.POSITIVE_INFINITY},
                ]}
            />
        );
        expect(screen.getByTestId('bar-chart')).toHaveAttribute(
            'data-series',
            JSON.stringify([[10, null, null]])
        );
        uBar();

        const {unmount: uLine} = renderComponent(
            <GraficWidgetVisualization
                titol="Line no finit"
                tipusGrafic="LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '2026/01', v: 5},
                    {agrupacio: '2026/02', v: Number.NEGATIVE_INFINITY},
                ]}
            />
        );
        expect(screen.getByTestId('line-chart')).toHaveAttribute(
            'data-series',
            JSON.stringify([[5, null]])
        );
        uLine();

        const {unmount: uPie} = renderComponent(
            <GraficWidgetVisualization
                titol="Pie no finit"
                tipusGrafic="PIE_CHART"
                dades={[
                    {label: 'A', value: 12},
                    {label: 'B', value: Number.NaN},
                    {label: 'C', value: Number.POSITIVE_INFINITY},
                ]}
            />
        );
        expect(screen.getByTestId('pie-chart')).toHaveAttribute(
            'data-series',
            JSON.stringify([{label: 'A', value: 12}, {label: 'B', value: 0}, {label: 'C', value: 0}])
        );
        uPie();
    });

    it('GraficWidgetVisualization_quanEsGaugeRepGaugeMinIGaugeMaxComCadenaONullOBuit_converteixOAplicaDefectes', () => {
        // FormFieldNumber emet cadenes numèriques ("200") o null/"" quan s'esborra el camp.
        const {unmount: u1} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge preview cadena"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                gaugeMin="10"
                gaugeMax="200"
                preview={true}
            />
        );
        const g1 = screen.getByTestId('gauge-chart');
        expect(g1).toHaveAttribute('data-value', '35');
        expect(g1).toHaveAttribute('data-value-min', '10');
        expect(g1).toHaveAttribute('data-value-max', '200');
        expect(g1).toHaveAttribute('data-text', '35');
        u1();

        for (const emptyVal of [null, '', '   '] as const) {
            const {unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge preview esborrat"
                    tipusGrafic="GAUGE_CHART"
                    tipusDades="UN_INDICADOR"
                    gaugeMin={emptyVal}
                    gaugeMax={emptyVal}
                    preview={true}
                />
            );
            const g = screen.getByTestId('gauge-chart');
            expect(g).toHaveAttribute('data-value', '35');
            expect(g).toHaveAttribute('data-value-min', '0');
            expect(g).toHaveAttribute('data-value-max', '100');
            expect(g).toHaveAttribute('data-text', '35');
            unmount();
        }
    });

    it('GraficWidgetVisualization_quanEsGaugeRepLimitsNoNumericsONoFinits_rebutjaIMostraSenseDades', () => {
        for (const [gaugeMin, gaugeMax] of [
            [0, 'abc'],
            [0, Number.NaN],
            [0, Number.POSITIVE_INFINITY],
            ['abc', 100],
            [Number.NaN, 100],
            [Number.NEGATIVE_INFINITY, 100],
        ] as const) {
            const {unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge límits invàlids"
                    tipusGrafic="GAUGE_CHART"
                    tipusDades="UN_INDICADOR"
                    gaugeMin={gaugeMin}
                    gaugeMax={gaugeMax}
                    dades={[{value: 35}]}
                />
            );
            const gauge = screen.getByTestId('gauge-chart');
            expect(gauge).not.toHaveAttribute('data-value');
            expect(gauge).toHaveAttribute('data-text', '—');
            unmount();
        }
    });

    it('GraficWidgetVisualization_quanEsGaugeRepCadenaBuidaEnDades_tractaComMancantINoComZero', () => {
        for (const [tipusDades, tipusValors, dades] of [
            ['UN_INDICADOR', null, [{value: ''}]],
            ['UN_INDICADOR', null, [{value: '   '}]],
            ['DOS_INDICADORS', 'NUMERIC', [{value: 40, max: ''}]],
            ['DOS_INDICADORS', 'PERCENTAGE', [{value: '', max: 100}]],
            ['DOS_INDICADORS', 'PERCENTAGE', [{value: 40, max: '   '}]],
        ] as const) {
            const {unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge dades buides"
                    tipusGrafic="GAUGE_CHART"
                    tipusDades={tipusDades}
                    tipusValors={tipusValors}
                    dades={[...dades]}
                />
            );
            const gauge = screen.getByTestId('gauge-chart');
            expect(gauge).not.toHaveAttribute('data-value');
            expect(gauge).toHaveAttribute('data-text', '—');
            unmount();
        }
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

    it('GraficWidgetVisualization_quanSparkLineTeValorsBuits_preservaPosicionsNulesIEscalaTemporal', () => {
        // Un període sense dades (null) manté la seva posició a l'eix temporal sense convertir-se en 0 ni col·lapsar el buit;
        // un "0" real segueix sent 0.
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

        const spark = screen.getByTestId('spark-line-chart');
        expect(spark).toHaveAttribute('data-data', JSON.stringify([5, null, 0, 3]));
        expect(spark).toHaveAttribute('data-xaxis', JSON.stringify(['1/1/2026', '2/1/2026', '3/1/2026', '4/1/2026']));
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

        expect(screen.getByTestId('spark-line-chart')).toHaveAttribute('data-data', JSON.stringify([null, 5, 0]));
    });

    it('GraficWidgetVisualization_quanSparkLineNoTeDades_mostraGuioPlaceholder', () => {
        const {unmount} = renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic sparkline buit"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.queryByTestId('spark-line-chart')).not.toBeInTheDocument();
        expect(screen.getByText('—')).toBeInTheDocument();
        unmount();

        renderComponent(
            <GraficWidgetVisualization
                titol="Gràfic sparkline tot null"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '1/1/2026', v: null},
                    {agrupacio: '2/1/2026', v: null},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.queryByTestId('spark-line-chart')).not.toBeInTheDocument();
        expect(screen.getByText('—')).toBeInTheDocument();
    });

    it('GraficWidgetVisualization_quanSparkLineTeCadenesBuides_tractaComNullINoComZero', () => {
        const {unmount} = renderComponent(
            <GraficWidgetVisualization
                titol="Sparkline cadenes buides"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '1/1/2026', v: '10'},
                    {agrupacio: '2/1/2026', v: ''},
                    {agrupacio: '3/1/2026', v: '   '},
                    {agrupacio: '4/1/2026', v: '0'},
                    {agrupacio: '5/1/2026', v: 20},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.getByTestId('spark-line-chart')).toHaveAttribute('data-data', JSON.stringify([10, null, null, 0, 20]));
        unmount();

        renderComponent(
            <GraficWidgetVisualization
                titol="Sparkline tot cadena buida"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[{agrupacio: '1/1/2026', v: ''}, {agrupacio: '2/1/2026', v: '   '}]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(screen.queryByTestId('spark-line-chart')).not.toBeInTheDocument();
        expect(screen.getByText('—')).toBeInTheDocument();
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
