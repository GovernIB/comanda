import {render} from '@testing-library/react';
import {createTheme, ThemeProvider} from '@mui/material/styles';
import {afterAll, beforeAll, describe, expect, it} from 'vitest';
import GraficWidgetVisualization from './GraficWidgetVisualization';

const originalMatchMedia = window.matchMedia;

// Activa prefers-reduced-motion perquè MUI X Charts (useAnimate) salti l'animació i renderitzi
// l'angle final real de l'arc SVG de manera síncrona, permetent verificar la geometria real.
beforeAll(() => {
    Object.defineProperty(window, 'matchMedia', {
        writable: true,
        configurable: true,
        value: (query: string) => ({
            matches: query.includes('prefers-reduced-motion'),
            media: query,
            onchange: null,
            addListener: () => {},
            removeListener: () => {},
            addEventListener: () => {},
            removeEventListener: () => {},
            dispatchEvent: () => false,
        }),
    });
});

afterAll(() => {
    Object.defineProperty(window, 'matchMedia', {
        writable: true,
        configurable: true,
        value: originalMatchMedia,
    });
});

const renderComponent = (ui: React.ReactElement) =>
    render(<ThemeProvider theme={createTheme()}>{ui}</ThemeProvider>);

const assertNoInvalidSvgPaths = (container: HTMLElement) => {
    const paths = container.querySelectorAll('svg path');
    expect(paths.length).toBeGreaterThan(0);
    paths.forEach((path) => {
        const d = path.getAttribute('d') ?? '';
        expect(d).not.toContain('NaN');
        expect(d).not.toContain('Infinity');
    });
};

describe('GraficWidgetVisualization (MUI Gauge real)', () => {
    it.each([
        ['NUMERIC {value: 0, max: 0}', 'NUMERIC' as const, [{value: 0, max: 0}], 0],
        ['NUMERIC {value: 10, max: 0}', 'NUMERIC' as const, [{value: 10, max: 0}], 0],
        ['NUMERIC {value: 10, max: -5}', 'NUMERIC' as const, [{value: 10, max: -5}], 0],
        ['NUMERIC max < gaugeMin', 'NUMERIC' as const, [{value: 20, max: 30}], 50],
        ['PERCENTAGE {value: 0, max: 0}', 'PERCENTAGE' as const, [{value: 0, max: 0}], 0],
        ['PERCENTAGE {value: 10, max: -5}', 'PERCENTAGE' as const, [{value: 10, max: -5}], 0],
        ['NUMERIC empty []', 'NUMERIC' as const, [], 0],
        ['PERCENTAGE empty []', 'PERCENTAGE' as const, [], 0],
        ['NUMERIC missing max {value: 40, max: null}', 'NUMERIC' as const, [{value: 40, max: null}], 0],
        ['PERCENTAGE missing max {value: 40, max: null}', 'PERCENTAGE' as const, [{value: 40, max: null}], 0],
    ])('renderitza sense paths NaN ni Infinity i mostra guio per a %s', (_label, tipusValors, dades, gaugeMin) => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge real"
                tipusGrafic="GAUGE_CHART"
                tipusDades="DOS_INDICADORS"
                tipusValors={tipusValors}
                gaugeMin={gaugeMin}
                dades={dades}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        assertNoInvalidSvgPaths(container);
        expect(container.querySelector('.MuiGauge-valueArc')).toBeNull();
        expect(container.textContent).toContain('—');
    });

    it('renderitza arc valid sense NaN per a DOS_INDICADORS valid en NUMERIC i PERCENTAGE', () => {
        for (const [tipusValors, expectedText] of [
            ['NUMERIC', '40'],
            ['PERCENTAGE', '20%'],
        ] as const) {
            const {container, unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge real vàlid"
                    tipusGrafic="GAUGE_CHART"
                    tipusValors={tipusValors}
                    dades={[{value: 40, max: 200}]}
                    mostrarVora={false}
                    ampleVora={1}
                />
            );

            assertNoInvalidSvgPaths(container);
            const valueArc = container.querySelector('.MuiGauge-valueArc');
            expect(valueArc).not.toBeNull();
            // Verifica que l'animació s'ha saltat i l'arc final real té geometria d'arc ('A')
            expect(valueArc?.getAttribute('d') ?? '').toContain('A');
            expect(container.textContent).toContain(expectedText);
            unmount();
        }
    });

    it('renderitza UN_INDICADOR valid amb tipusValors null o residual del backend sense caure en estat buit', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge 1 indicador real"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                tipusValors={null}
                gaugeMin={0}
                gaugeMax={100}
                dades={[{value: 42}]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        assertNoInvalidSvgPaths(container);
        expect(container.querySelector('.MuiGauge-valueArc')).not.toBeNull();
        expect(container.textContent).toContain('42');
    });

    it.each([
        ['cadenes numèriques ("10", "200")', '10', '200'],
        ['valors null (camp esborrat)', null, null],
        ['cadenes buides ("", "")', '', ''],
    ])('renderitza previsualitzacio Gauge real amb gaugeMin/gaugeMax com a %s', (_label, gaugeMin, gaugeMax) => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge preview real"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                gaugeMin={gaugeMin}
                gaugeMax={gaugeMax}
                preview={true}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        assertNoInvalidSvgPaths(container);
        expect(container.querySelector('.MuiGauge-valueArc')).not.toBeNull();
        expect(container.textContent).toContain('35');
        expect(container.textContent).not.toContain('—');
    });

    it('tracta cadena buida a dades de Gauge real com a estat buit (no com a zero)', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge buit cadena"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                dades={[{value: ''}]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        assertNoInvalidSvgPaths(container);
        expect(container.querySelector('.MuiGauge-valueArc')).toBeNull();
        expect(container.textContent).toContain('—');
    });

    it('renderitza arc acotat sense gir antihorari ni anell complet invertit per valors inferiors al mínim', () => {
        for (const [tipusDades, tipusValors, gaugeMin, gaugeMax, dades, expectedText] of [
            ['DOS_INDICADORS', 'NUMERIC', 0, 100, [{value: -5, max: 100}], '-5'],
            ['DOS_INDICADORS', 'PERCENTAGE', 0, 100, [{value: -150, max: 100}], '-150%'],
            ['UN_INDICADOR', null, 50, 100, [{value: 35}], '35'],
        ] as const) {
            const {container, unmount} = renderComponent(
                <GraficWidgetVisualization
                    titol="Gauge valor sota mínim"
                    tipusGrafic="GAUGE_CHART"
                    tipusDades={tipusDades}
                    tipusValors={tipusValors}
                    gaugeMin={gaugeMin}
                    gaugeMax={gaugeMax}
                    dades={[...dades]}
                    mostrarVora={false}
                    ampleVora={1}
                />
            );

            assertNoInvalidSvgPaths(container);
            const valueArc = container.querySelector('.MuiGauge-valueArc');
            expect(valueArc).not.toBeNull();
            // Acotat a valueMin => angle 0° (sense segments d'arc 'A' antihoraris ni anell 360°)
            expect(valueArc?.getAttribute('d') ?? '').not.toContain('A');
            expect(container.textContent).toContain(expectedText);
            unmount();
        }
    });

    it('ignora comes finals i espais buits a gaugeRangs sense injectar llindar 0', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Gauge rangs coma final"
                tipusGrafic="GAUGE_CHART"
                tipusDades="UN_INDICADOR"
                colorsPaleta="#ff0000,#00ff00"
                gaugeRangs="50, "
                dades={[{value: 20}]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        assertNoInvalidSvgPaths(container);
        const valueArc = container.querySelector('.MuiGauge-valueArc');
        expect(valueArc).not.toBeNull();
        // 20 < 50 -> primer color (#ff0000), sense que la coma final injecti un llindar 0 espuri
        expect(window.getComputedStyle(valueArc!).fill).toMatch(/#ff0000|rgb\(255,\s*0,\s*0\)/i);
    });
});
