import {render} from '@testing-library/react';
import {createTheme, ThemeProvider} from '@mui/material/styles';
import {describe, expect, it} from 'vitest';
import GraficWidgetVisualization from './GraficWidgetVisualization';

const renderComponent = (ui: React.ReactElement) =>
    render(<ThemeProvider theme={createTheme()}>{ui}</ThemeProvider>);

describe('GraficWidgetVisualization (MUI SparkLineChart real)', () => {
    it('renderitza buits temporals sense NaN ni col·lapsar l\'eix X quan hi ha valors null', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Sparkline real amb buits"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '2026/01', v: 10},
                    {agrupacio: '2026/02', v: 20},
                    {agrupacio: '2026/03', v: null},
                    {agrupacio: '2026/04', v: null},
                    {agrupacio: '2026/05', v: 40},
                    {agrupacio: '2026/06', v: 50},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const linePaths = container.querySelectorAll('svg path.MuiLineElement-root');
        expect(linePaths.length).toBeGreaterThan(0);
        const d = linePaths[0].getAttribute('d') ?? '';
        expect(d).not.toContain('NaN');
        expect(d).not.toContain('Infinity');
        // Dos segments separats (dos comandaments 'M') perquè els dos nulls trenquen la línia preservant el buit
        expect((d.match(/M/g) ?? []).length).toBe(2);
    });

    it('mostra guio placeholder quan totes les dades son buides o nul·les', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Sparkline buit real"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[{agrupacio: '2026/01', v: null}]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        expect(container.querySelector('svg path.MuiLineElement-root')).toBeNull();
        expect(container.textContent).toContain('—');
    });

    it('tracta cadenes buides com a buit temporal (no com a zero) a SparkLineChart real', () => {
        const {container} = renderComponent(
            <GraficWidgetVisualization
                titol="Sparkline real amb cadenes buides"
                tipusGrafic="SPARK_LINE_CHART"
                columnaAgregacio="agrupacio"
                dades={[
                    {agrupacio: '2026/01', v: 10},
                    {agrupacio: '2026/02', v: 20},
                    {agrupacio: '2026/03', v: ''},
                    {agrupacio: '2026/04', v: '   '},
                    {agrupacio: '2026/05', v: 40},
                    {agrupacio: '2026/06', v: 50},
                ]}
                mostrarVora={false}
                ampleVora={1}
            />
        );

        const linePaths = container.querySelectorAll('svg path.MuiLineElement-root');
        expect(linePaths.length).toBeGreaterThan(0);
        const d = linePaths[0].getAttribute('d') ?? '';
        expect(d).not.toContain('NaN');
        expect(d).not.toContain('Infinity');
        expect((d.match(/M/g) ?? []).length).toBe(2);
    });
});
