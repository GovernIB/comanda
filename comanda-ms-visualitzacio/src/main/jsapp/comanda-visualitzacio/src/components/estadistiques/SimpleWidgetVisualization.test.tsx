import { fireEvent, render, screen } from '@testing-library/react';
import { ThemeProvider, createTheme } from '@mui/material/styles';
import { afterEach, describe, expect, it, vi } from 'vitest';
import SimpleWidgetVisualization from './SimpleWidgetVisualization';

const mocks = vi.hoisted(() => ({
    useBaseAppContextMock: vi.fn(),
    numberFormatMock: vi.fn((value: number, _options: object, _language?: string) => `fmt:${value}`),
}));

vi.mock('reactlib', () => ({
    useBaseAppContext: () => mocks.useBaseAppContextMock(),
    numberFormat: (value: number, options: object, language?: string) =>
        mocks.numberFormatMock(value, options, language),
}));

vi.mock('../salut/SalutErrorBoundaryFallback', () => ({
    SalutErrorBoundaryFallback: (props: { error?: { message?: string; stack?: string } }) => (
        <div data-testid="salut-error-boundary-fallback" data-error={JSON.stringify(props.error ?? null)} />
    ),
}));

const renderComponent = (ui: React.ReactElement) =>
    render(<ThemeProvider theme={createTheme()}>{ui}</ThemeProvider>);

describe('SimpleWidgetVisualization', () => {
    afterEach(() => {
        vi.clearAllMocks();
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });
    });

    it('SimpleWidgetVisualization_quanEsRenderitzaSenseError_mostraValorDescripcioIIcona', () => {
        // Comprova que el component mostra les dades principals i formata els valors numèrics.
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                entornCodi="PRO"
                valor={42}
                unitat="ms"
                descripcio="Latència mitjana"
                canviPercentual="12"
                icona="CheckCircle"
            />
        );

        expect(screen.getByText('Peticions')).toBeInTheDocument();
        expect(screen.getByText('PRO')).toBeInTheDocument();
        expect(screen.getByText('fmt:42')).toBeInTheDocument();
        expect(screen.getByText('Latència mitjana')).toBeInTheDocument();
        expect(screen.getByText('12%')).toBeInTheDocument();
        expect(screen.getByText('check_circle')).toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanHiHaError_mostraLEstatDerror', () => {
        // Verifica que el component substitueix el contingut normal pel bloc d'error genèric.
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                error={true}
                errorMsg="No s'han pogut carregar les dades"
                errorTrace="Traça tècnica"
            />
        );

        const fallback = screen.getByTestId('salut-error-boundary-fallback');
        expect(JSON.parse(fallback.getAttribute('data-error') || 'null')).toEqual({
            message: "No s'han pogut carregar les dades",
            stack: 'Traça tècnica',
        });
    });

    it('SimpleWidgetVisualization_quanRepOnClick_invocaElCallbackEnClicar', () => {
        // Comprova que el contenidor principal propaga el clic quan rep una acció.
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });
        const onClick = vi.fn();

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor={7}
                onClick={onClick}
            />
        );

        fireEvent.click(screen.getByText('Peticions'));

        expect(onClick).toHaveBeenCalledTimes(1);
    });

    it('SimpleWidgetVisualization_quanEstaEnModeLoading_mostraSkeletons', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor={42}
                unitat="ms"
                loading={true}
            />
        );

        expect(screen.queryByText('fmt:42')).not.toBeInTheDocument();
        expect(screen.queryByText('ms')).not.toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanNoHiHaIcona_noRenderitzaLElementIcon', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor={42}
            />
        );

        expect(screen.getByText('fmt:42')).toBeInTheDocument();

        const icons = screen.queryAllByRole('img');
        expect(icons.length).toBe(0);
    });

    it('SimpleWidgetVisualization_quanValorEsInvalid_mostraElValorOriginal', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor="invalid"
                unitat="ms"
            />
        );

        expect(screen.getByText('invalid')).toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanValorEsUndefined_mostraGuioIAmagaUnitat', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                unitat="ms"
            />
        );

        expect(screen.getByText('—')).toBeInTheDocument();
        expect(mocks.numberFormatMock).not.toHaveBeenCalled();
        expect(screen.queryByText('fmt:0')).not.toBeInTheDocument();
        expect(screen.queryByText('ms')).not.toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanValorEsNullOBuit_mostraGuioIAmagaUnitat', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        const { rerender } = renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor={null}
                unitat="ms"
            />
        );

        expect(screen.getByText('—')).toBeInTheDocument();
        expect(mocks.numberFormatMock).not.toHaveBeenCalled();
        expect(screen.queryByText('ms')).not.toBeInTheDocument();

        rerender(
            <ThemeProvider theme={createTheme()}>
                <SimpleWidgetVisualization
                    titol="Peticions"
                    valor="   "
                    unitat="ms"
                />
            </ThemeProvider>
        );

        expect(screen.getByText('—')).toBeInTheDocument();
        expect(mocks.numberFormatMock).not.toHaveBeenCalled();
        expect(screen.queryByText('ms')).not.toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanValorEsZero_mostraZeroIUnitat', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        renderComponent(
            <SimpleWidgetVisualization
                titol="Peticions"
                valor={0}
                unitat="u"
            />
        );

        expect(screen.getByText('fmt:0')).toBeInTheDocument();
        expect(screen.getByText('u')).toBeInTheDocument();
    });

    it('SimpleWidgetVisualization_quanValorEsNaNOInfinit_mostraGuioIAmagaUnitat', () => {
        mocks.useBaseAppContextMock.mockReturnValue({
            currentLanguage: 'ca',
        });

        for (const nonFinite of [Number.NaN, Number.POSITIVE_INFINITY, Number.NEGATIVE_INFINITY]) {
            const { unmount } = renderComponent(
                <SimpleWidgetVisualization
                    titol="Peticions"
                    valor={nonFinite}
                    unitat="ms"
                />
            );
            expect(screen.getByText('—')).toBeInTheDocument();
            expect(mocks.numberFormatMock).not.toHaveBeenCalled();
            expect(screen.queryByText('ms')).not.toBeInTheDocument();
            unmount();
        }
    });

});
