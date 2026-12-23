import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import EstadisticaSimpleWidgetForm, { hasVisualOverrides } from './EstadisticaSimpleWidgetForm';

const mocks = vi.hoisted(() => ({
    useFormContextMock: vi.fn(),
    setFieldValueMock: vi.fn(),
    unitatDebounceDisabled: undefined as boolean | undefined,
    tipusIndicadorOnChange: undefined as ((value: any) => void) | undefined,
    tMock: vi.fn((selector: any) =>
        selector({
            page: {
                widget: {
                    form: {
                        simple: 'Widget simple',
                        configVisual: 'Configuració visual',
                        preview: 'Previsualització',
                        configGeneral: 'Configuració general',
                        configFont: 'Configuració de fonts',
                        help: {
                            tipusIndicador: 'Ajuda tipus indicador',
                            periodeIndicador: 'Ajuda període indicador',
                        },
                    },
                    atributsVisuals: {
                        colorText: 'Color text',
                        colorFons: 'Color fons',
                        icona: 'Icona',
                        colorIcona: 'Color icona',
                        colorFonsIcona: 'Color fons icona',
                        colorTextDestacat: 'Color destacat',
                        mostrarVora: 'Mostrar vora',
                        colorVora: 'Color vora',
                        ampleVora: 'Ample vora',
                        midaFontTitol: 'Mida títol',
                        midaFontDescripcio: 'Mida descripció',
                        midaFontValor: 'Mida valor',
                        midaFontUnitats: 'Mida unitats',
                        midaFontCanviPercentual: 'Mida canvi',
                    },
                },
                plantilla: {
                    sample: {
                        simpleTitle: 'Títol',
                        unitDefault: 'u',
                        simpleDescription: 'Descripció',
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
        debounceDisabled,
        onChange,
    }: {
        name: string;
        disabled?: boolean;
        required?: boolean;
        debounceDisabled?: boolean;
        onChange?: (value: unknown) => void;
    }) => {
        if (name === 'unitat') {
            mocks.unitatDebounceDisabled = debounceDisabled;
        }
        if (name === 'tipusIndicador') {
            mocks.tipusIndicadorOnChange = onChange;
        }
        return (
            <div
                data-testid={`field-${name}`}
                data-disabled={disabled ? 'true' : 'false'}
                data-required={required ? 'true' : 'false'}
            >
                {name}
                {onChange && (
                    <button type="button" onClick={() => onChange('FIRST_SEEN')}>
                        {`setFirstSeen:${name}`}
                    </button>
                )}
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
        <div data-testid="widget-preview">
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

vi.mock('../IconAutocompleteSelect', () => ({
    default: ({ name }: { name: string }) => <div data-testid={`icon-select-${name}`}>{name}</div>,
}));

vi.mock('../FormFieldCustomAdvancedSearch', () => ({
    default: ({ name }: { name: string }) => <div data-testid={`advanced-search-${name}`}>{name}</div>,
}));

describe('EstadisticaSimpleWidgetForm', () => {
    afterEach(() => {
        mocks.unitatDebounceDisabled = undefined;
        mocks.tipusIndicadorOnChange = undefined;
        vi.clearAllMocks();
    });

    it('EstadisticaSimpleWidgetForm_quanEsRenderitza_mostraElsBlocsPrincipalsIElPreview', () => {
        // Comprova que el formulari simple renderitza el bloc de camps i la previsualització lateral.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, titol: 'Resum principal', tipusIndicador: 'SUM' },
        });

        render(<EstadisticaSimpleWidgetForm />);

        expect(screen.getByTestId('widget-form-fields')).toBeInTheDocument();
        expect(screen.getByText('Widget simple')).toBeInTheDocument();
        expect(screen.getByTestId('advanced-search-indicador')).toBeInTheDocument();
        expect(screen.getByTestId('widget-preview')).toHaveTextContent('SIMPLE - Resum principal');
        expect(screen.getByTestId('visual-panel')).toBeInTheDocument();
    });

    it('EstadisticaSimpleWidgetForm_quanHiHaIconaIVora_mostraElsCampsCondicionals', () => {
        // Verifica que amb icona i vora activades apareixen els camps visuals addicionals.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                icona: 'Add',
                mostrarVora: true,
                tipusIndicador: 'AVERAGE',
            },
        });

        render(<EstadisticaSimpleWidgetForm />);

        expect(screen.getByTestId('field-colorIcona')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorFonsIcona')).toBeInTheDocument();
        expect(screen.getByTestId('field-colorVora')).toBeInTheDocument();
        expect(screen.getByTestId('field-ampleVora')).toBeInTheDocument();
        expect(screen.getByTestId('field-periodeIndicador')).toHaveAttribute('data-disabled', 'false');
    });

    it.each([
        ['AVERAGE', 'false', 'true', 'false'],
        ['MAX', 'false', 'false', 'false'],
        ['MIN', 'false', 'false', 'false'],
        ['SUM', 'true', 'false', 'false'],
        ['FIRST_SEEN', 'true', 'false', 'true'],
        ['LAST_SEEN', 'true', 'false', 'true'],
    ])('EstadisticaSimpleWidgetForm_ambTipus%s_controlaPeriodeIComparacio', (tipusIndicador, periodeDisabled, periodeRequired, compararDisabled) => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, tipusIndicador },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaSimpleWidgetForm />);

        expect(screen.getByTestId('field-periodeIndicador')).toHaveAttribute('data-disabled', periodeDisabled);
        expect(screen.getByTestId('field-periodeIndicador')).toHaveAttribute('data-required', periodeRequired);
        expect(screen.getByTestId('field-compararPeriodeAnterior')).toHaveAttribute('data-disabled', compararDisabled);
    });

    it('EstadisticaSimpleWidgetForm_enCanviarAFIRST_SEEN_desactivaCompararPeriodeAnterior', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, tipusIndicador: 'SUM', compararPeriodeAnterior: true },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaSimpleWidgetForm />);
        fireEvent.click(screen.getByRole('button', { name: 'setFirstSeen:tipusIndicador' }));

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('compararPeriodeAnterior', false);
    });

    it('EstadisticaSimpleWidgetForm_unitatDesactivaDebounce_iCanviarASumNetejaPeriodeIndicador', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, tipusIndicador: 'AVERAGE', periodeIndicador: 'MES' },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
        });

        render(<EstadisticaSimpleWidgetForm />);
        expect(mocks.unitatDebounceDisabled).toBe(true);

        mocks.tipusIndicadorOnChange?.('SUM');
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('periodeIndicador', null);
    });
});

describe('hasVisualOverrides', () => {
    it('hasVisualOverrides_quanNoHiHaCapCampVisualEmplenat_retornaFals', () => {
        // Reprodueix el bug reportat: sense cap camp visual emplenat, no s'ha de considerar personalitzat.
        expect(hasVisualOverrides({ aplicacio: { id: 7 }, titol: 'Resum', indicador: { id: 1 } })).toBe(false);
    });

    it('hasVisualOverrides_quanEsSeleccionaUnaIcona_retornaCert', () => {
        // Triar una icona s'ha de considerar una personalització del widget.
        expect(hasVisualOverrides({ icona: 'Add' })).toBe(true);
    });

    it('hasVisualOverrides_quanHiHaUnColorEmplenat_retornaCert', () => {
        expect(hasVisualOverrides({ colorText: '#ff0000' })).toBe(true);
    });
});
