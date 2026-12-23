import { fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import EstadisticaTaulaWidgetForm, { TAULA_OVERRIDE_FIELDS, hasVisualOverrides } from './EstadisticaTaulaWidgetForm';

const mocks = vi.hoisted(() => ({
    useFormContextMock: vi.fn(),
    setFieldValueMock: vi.fn(),
    columnesOnChange: undefined as undefined | ((value: any[]) => void),
    limitResultatsProps: undefined as undefined | {
        allowNegative?: boolean;
        decimalScale?: number;
        debounceDisabled?: boolean;
        validator?: (value: any) => any;
    },
    tMock: vi.fn((selector: any) =>
        selector({
            page: {
                widget: {
                    form: {
                        taula: 'Widget taula',
                        configVisual: 'Configuració visual',
                        preview: 'Previsualització',
                        configGeneral: 'Configuració general',
                        configTaula: 'Configuració de taula',
                        help: {
                            dimensioAgrupacio: 'Ajuda agrupació',
                        },
                    },
                    taula: {
                        tableCols: 'Columnes de taula',
                        amagarFilesZero: 'Amagar files a zero',
                        senseOrdenacio: 'Sense ordenacio',
                        direccioOrdenacio: 'Direccio',
                        limitResultats: 'Limit resultats',
                        limitResultatsInvalid: 'El límit de resultats ha de ser major que 0',
                    },
                    atributsVisuals: {
                        colorText: 'Color text',
                        colorFons: 'Color fons',
                        mostrarVora: 'Mostrar vora',
                        colorVora: 'Color vora',
                        ampleVora: 'Ample vora',
                        colorTextTaula: 'Color text taula',
                        colorFonsTaula: 'Color fons taula',
                        mostrarCapcalera: 'Mostrar capçalera',
                        colorCapcalera: 'Color capçalera',
                        colorFonsCapcalera: 'Color fons capçalera',
                        mostrarAlternancia: 'Mostrar alternança',
                        colorAlternancia: 'Color alternança',
                        mostrarVoraTaula: 'Mostrar vora taula',
                        colorVoraTaula: 'Color vora taula',
                        ampleVoraTaula: 'Ample vora taula',
                        compacte: 'Taula compacta',
                        midaFontTitol: 'Mida títol',
                        midaFontDescripcio: 'Mida descripció',
                        midaFontTaula: 'Mida font taula',
                    },
                },
                plantilla: {
                    sample: {
                        tableDescription: 'Descripcio de la taula',
                    },
                },
            },
        })
    ),
}));

vi.mock('reactlib', () => ({
    FormField: ({
        name,
        allowNegative,
        decimalScale,
        debounceDisabled,
        validator,
    }: {
        name: string;
        allowNegative?: boolean;
        decimalScale?: number;
        debounceDisabled?: boolean;
        validator?: (value: any) => any;
    }) => {
        if (name === 'limitResultats') {
            mocks.limitResultatsProps = { allowNegative, decimalScale, debounceDisabled, validator };
        }
        return <div data-testid={`field-${name}`}>{name}</div>;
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
        <div data-testid="widget-preview">
            {widgetType} - {widgetData.descripcio}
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

vi.mock('./ColumnesTable', () => ({
    default: ({ name, onChange }: { name: string; onChange?: (value: any[]) => void }) => {
        mocks.columnesOnChange = onChange;
        return <div data-testid={`columnes-table-${name}`}>{name}</div>;
    },
}));

describe('EstadisticaTaulaWidgetForm', () => {
    afterEach(() => {
        mocks.columnesOnChange = undefined;
        mocks.limitResultatsProps = undefined;
        vi.clearAllMocks();
    });

    it('EstadisticaTaulaWidgetForm_quanEsMuntaSenseDefaults_estableixElsCheckboxosInicials', () => {
        // Comprova que el formulari inicialitza els defaults de capçalera i separador horitzontal.
        mocks.useFormContextMock.mockReturnValue({
            data: {},
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('mostrarCapcalera', true);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('mostrarSeparadorHoritzontal', true);
    });

    it('EstadisticaTaulaWidgetForm_quanEsRenderitza_mostraLaTaulaDeColumnesIElPreview', () => {
        // Verifica que el formulari de taula renderitza el configurador de columnes i la previsualització lateral.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [{ titol: 'Columna 1' }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByText('Widget taula')).toBeInTheDocument();
        expect(screen.getByTestId('columnes-table-columnes')).toBeInTheDocument();
        expect(screen.getByTestId('widget-preview')).toHaveTextContent('TAULA - Descripcio de la taula');
        expect(screen.getByTestId('visual-panel')).toBeInTheDocument();
    });

    it('EstadisticaTaulaWidgetForm_quanHiHaOpcionsActivades_mostraElsCampsVisualsCondicionals', () => {
        // Comprova que amb les opcions activades apareixen els camps condicionals de capçalera, alternança i vores.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                mostrarVora: true,
                mostrarCapcalera: true,
                mostrarAlternancia: true,
                mostrarVoraTaula: true,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByTestId('field-colorVora')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorCapcalera')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorAlternancia')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorVoraTaula')).toBeInTheDocument();
    });

    it('EstadisticaTaulaWidgetForm_senseColumnaOrdenacio_noMostraDireccioNiLimit', () => {
        // Sense cap columna d'ordenació triada, els camps de direcció i límit no s'han de mostrar.
        mocks.useFormContextMock.mockReturnValue({
            data: { columnes: [{ titol: 'Visites' }, { titol: 'Sessions' }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByText('Sense ordenacio')).toBeInTheDocument();
        expect(screen.queryByTestId('field-direccioOrdenacio')).not.toBeInTheDocument();
        expect(screen.queryByTestId('field-limitResultats')).not.toBeInTheDocument();
    });

    it('EstadisticaTaulaWidgetForm_enTriarUnaColumnaDOrdenacio_mostraDireccioILimitIEstableixDescPerDefecte', () => {
        // En triar una columna per ordenar, apareixen direcció i límit, i la direcció es fixa a DESC si no n'hi havia cap.
        mocks.useFormContextMock.mockReturnValue({
            data: { columnes: [{ titol: 'Visites' }, { titol: 'Sessions' }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        fireEvent.mouseDown(screen.getByRole('combobox'));
        const listbox = screen.getByRole('listbox');
        fireEvent.click(within(listbox).getByText('Sessions'));

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnaOrdenacio', 1);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('direccioOrdenacio', 'DESC');
    });

    it('EstadisticaTaulaWidgetForm_ambColumnaOrdenacioTriada_mostraDireccioILimit', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { columnes: [{ titol: 'Visites' }], columnaOrdenacio: 0, direccioOrdenacio: 'ASC' },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByTestId('field-direccioOrdenacio')).toBeInTheDocument();
        expect(screen.getByTestId('field-limitResultats')).toBeInTheDocument();
    });

    it('EstadisticaTaulaWidgetForm_enTreureLaColumnaDOrdenacio_esbrraDireccioILimit', () => {
        // En tornar a "Sense ordenació" s'han de netejar direcció i límit, ja que sense columna no tenen sentit.
        mocks.useFormContextMock.mockReturnValue({
            data: { columnes: [{ titol: 'Visites' }], columnaOrdenacio: 0, direccioOrdenacio: 'ASC', limitResultats: 5 },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        fireEvent.mouseDown(screen.getByRole('combobox'));
        const listbox = screen.getByRole('listbox');
        fireEvent.click(within(listbox).getByText('Sense ordenacio'));

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnaOrdenacio', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('direccioOrdenacio', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('limitResultats', null);
    });

    it('EstadisticaTaulaWidgetForm_quanEsRenderitza_mostraElCampCompacte', () => {
        // El selector de densitat (estàndard/compacte) ha d'estar sempre present al formulari de taula.
        mocks.useFormContextMock.mockReturnValue({
            data: {},
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByTestId('field-compacte')).toBeInTheDocument();
    });

    it('TAULA_OVERRIDE_FIELDS_inclouCompacte_iHasVisualOverridesElDetecta', () => {
        // "compacte" ha de comptar com a sobreescriptura de la plantilla (mostra l'indicador de "personalitzat").
        expect(TAULA_OVERRIDE_FIELDS).toContain('compacte');
        expect(hasVisualOverrides({ compacte: true })).toBe(true);
        expect(hasVisualOverrides({})).toBe(false);
    });

    it('EstadisticaTaulaWidgetForm_quanEsRenderitza_mostraElCampMidaFontTaula', () => {
        // El camp de mida de font de la taula ha d'estar sempre present al formulari.
        mocks.useFormContextMock.mockReturnValue({
            data: {},
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(screen.getByTestId('field-midaFontTaula')).toBeInTheDocument();
    });

    it('TAULA_OVERRIDE_FIELDS_inclouMidaFontTaula_iHasVisualOverridesElDetecta', () => {
        expect(TAULA_OVERRIDE_FIELDS).toContain('midaFontTaula');
        expect(hasVisualOverrides({ midaFontTaula: 18 })).toBe(true);
    });

    it('EstadisticaTaulaWidgetForm_enEliminarColumnaOrdenada_netejaOrdenacioILimit', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: {
                columnes: [{ titol: 'Visites' }, { titol: 'Sessions' }],
                columnaOrdenacio: 1,
                direccioOrdenacio: 'DESC',
                limitResultats: 5,
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);
        mocks.columnesOnChange?.([{ titol: 'Visites' }]);

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnes', [{ titol: 'Visites' }]);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnaOrdenacio', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('direccioOrdenacio', null);
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('limitResultats', null);
    });

    it('EstadisticaTaulaWidgetForm_limitResultatsConfiguraNoNegatiuIValidaMajorQueZero', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { columnes: [{ titol: 'Visites' }], columnaOrdenacio: 0, direccioOrdenacio: 'ASC' },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaTaulaWidgetForm />);

        expect(mocks.limitResultatsProps?.allowNegative).toBe(false);
        expect(mocks.limitResultatsProps?.decimalScale).toBe(0);
        expect(mocks.limitResultatsProps?.debounceDisabled).toBe(true);
        expect(mocks.limitResultatsProps?.validator?.('')).toBeUndefined();
        expect(mocks.limitResultatsProps?.validator?.(null)).toBeUndefined();
        expect(mocks.limitResultatsProps?.validator?.(10)).toBeUndefined();
        expect(mocks.limitResultatsProps?.validator?.(0)).toEqual([
            { field: 'limitResultats', message: 'El límit de resultats ha de ser major que 0' },
        ]);
        expect(mocks.limitResultatsProps?.validator?.(-5)).toEqual([
            { field: 'limitResultats', message: 'El límit de resultats ha de ser major que 0' },
        ]);
    });
});
