import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import ColumnesTable from './ColumnesTable';

const mocks = vi.hoisted(() => ({
    useFormContextMock: vi.fn(),
    tMock: vi.fn((selector: any) =>
        selector({
            page: {
                widget: {
                    taula: {
                        columna: {
                            indicador: 'Indicador',
                            titolIndicador: 'Títol',
                            tipusIndicador: 'Tipus',
                            periodeIndicador: 'Període',
                            arrossega: 'Arrossega',
                        },
                    },
                    action: {
                        addIndicador: {
                            label: 'Afegir indicador',
                        },
                    },
                },
            },
            generic: {
                tipus: 'Tipus',
                periode: 'Període',
            },
        })
    ),
    setFieldValueMock: vi.fn(),
    onChangeMock: vi.fn(),
}));

vi.mock('../../../lib/components/form/FormContext', () => ({
    useFormContext: () => mocks.useFormContextMock(),
}));

vi.mock('react-i18next', () => ({
    useTranslation: () => ({
        t: mocks.tMock,
    }),
}));

vi.mock('reactlib', () => ({
    FormField: ({
        name,
        value,
        disabled,
        required,
        hiddenEnumValues,
        fieldError,
        onChange,
        componentProps,
    }: {
        name: string;
        value?: unknown;
        disabled?: boolean;
        required?: boolean;
        hiddenEnumValues?: string[];
        fieldError?: { code?: string } | undefined;
        onChange?: (value: unknown) => void;
        componentProps?: { onBlur?: () => void };
    }) => (
        <div data-testid={`field-${name}`} data-hidden-enum-values={(hiddenEnumValues ?? []).join(',')}>
            <div>{String(value ?? '')}</div>
            <div data-testid={`disabled-${name}`}>{disabled ? 'true' : 'false'}</div>
            <div data-testid={`required-${name}`}>{required ? 'true' : 'false'}</div>
            <div data-testid={`error-${name}`}>{fieldError?.code ?? ''}</div>
            <button type="button" onClick={() => onChange?.(`changed:${name}`)}>
                {`change:${name}`}
            </button>
            <button type="button" onClick={() => onChange?.('SUM')}>
                {`set-sum:${name}`}
            </button>
            <button type="button" onClick={() => onChange?.('MAX')}>
                {`set-max:${name}`}
            </button>
            <button type="button" onClick={() => componentProps?.onBlur?.()}>
                {`blur:${name}`}
            </button>
        </div>
    ),
}));

describe('ColumnesTable', () => {
    afterEach(() => {
        vi.clearAllMocks();
    });

    it('ColumnesTable_quanNoRepValor_inicialitzaUnaFilaBuidaIDeshabilitaEliminar', () => {
        // Comprova que el component crea una fila buida inicial i no permet esborrar-la si és l'única.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(<ColumnesTable name="columnes" mostrarUnitat={true} onChange={mocks.onChangeMock} />);

        expect(screen.getByTestId('field-columnes.0.indicador')).toBeInTheDocument();
        expect(screen.getAllByLabelText('delete')[0]).toBeDisabled();
    });

    it('ColumnesTable_quanEsPremAfegir_creaUnaNovaFilaINotificaElFormulari', () => {
        // Verifica que afegir una columna nova actualitza tant el formulari com el callback extern.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(<ColumnesTable name="columnes" mostrarUnitat={true} onChange={mocks.onChangeMock} />);

        fireEvent.click(screen.getByRole('button', { name: 'Afegir indicador' }));

        expect(screen.getByTestId('field-columnes.1.indicador')).toBeInTheDocument();
        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnes', [
            { indicador: null, titol: '' },
            { indicador: null, titol: '' },
        ]);
        expect(mocks.onChangeMock).toHaveBeenCalledWith([
            { indicador: null, titol: '' },
            { indicador: null, titol: '' },
        ]);
    });

    it('ColumnesTable_quanHiHaDuesFiles_iSEliminaUna_actualitzaLaColleccio', () => {
        // Comprova que eliminar una fila existent deixa la resta de columnes i ho propaga al formulari.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                columnes: [{ agregacio: 'SUM' }, { agregacio: 'SUM' }],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(
            <ColumnesTable
                name="columnes"
                mostrarUnitat={true}
                onChange={mocks.onChangeMock}
                value={[
                    { indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'SUM' },
                    { indicador: { id: 2 }, titol: 'Columna 2', agregacio: 'SUM' },
                ]}
            />
        );

        fireEvent.click(screen.getAllByLabelText('delete')[0]);

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnes', [
            { indicador: { id: 2 }, titol: 'Columna 2', agregacio: 'SUM' },
        ]);
        expect(mocks.onChangeMock).toHaveBeenCalledWith([
            { indicador: { id: 2 }, titol: 'Columna 2', agregacio: 'SUM' },
        ]);
    });

    it('ColumnesTable_quanCanviaUnCamp_actualitzaLaFilaIControlaLestatDeLaUnitat', () => {
        // Verifica que els canvis de camp es propaguen i que la unitat només queda habilitada amb agregació AVERAGE.
        mocks.useFormContextMock.mockReturnValue({
            data: {
                aplicacio: { id: 7 },
                columnes: [{ agregacio: 'SUM' }],
            },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(
            <ColumnesTable
                name="columnes"
                mostrarUnitat={true}
                onChange={mocks.onChangeMock}
                value={[{ indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'SUM' }]}
            />
        );

        expect(screen.getByTestId('disabled-columnes.0.unitatAgregacio')).toHaveTextContent('true');

        fireEvent.click(screen.getByRole('button', { name: 'change:columnes.0.titol' }));

        expect(mocks.setFieldValueMock).toHaveBeenCalledWith('columnes', [
            { indicador: { id: 1 }, titol: 'changed:columnes.0.titol', agregacio: 'SUM' },
        ]);
    });

    it.each([
        ['MAX', 'false', 'false'],
        ['MIN', 'false', 'false'],
        ['AVERAGE', 'false', 'true'],
        ['FINAL', 'true', 'false'],
    ])('ColumnesTable_ambAgregacio%s_unitatDisabled%s_required%s', (agregacio, disabled, required) => {
        // La unitat d'agregació s'habilita per AVERAGE, MAX i MIN, però només és obligatòria per AVERAGE.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [{ agregacio }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });
        render(
            <ColumnesTable
                name="columnes"
                mostrarUnitat={true}
                onChange={mocks.onChangeMock}
                value={[{ indicador: { id: 1 }, titol: 'Columna 1', agregacio }]}
            />
        );
        expect(screen.getByTestId('disabled-columnes.0.unitatAgregacio')).toHaveTextContent(disabled);
        expect(screen.getByTestId('required-columnes.0.unitatAgregacio')).toHaveTextContent(required);
    });

    it('ColumnesTable_quanSurtsDelIndicadorSenseValor_mostraErrorREQUIRED', () => {
        // Quan el camp indicador es toca i es deixa buit, el component ha de generar un error REQUIRED.
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(<ColumnesTable name="columnes" mostrarUnitat={false} onChange={mocks.onChangeMock} />);

        // Simular blur sense seleccionar cap indicador
        fireEvent.click(screen.getByRole('button', { name: 'blur:columnes.0.indicador' }));

        // L'error REQUIRED ha d'aparèixer al camp indicador
        expect(screen.getByTestId('error-columnes.0.indicador')).toHaveTextContent('REQUIRED');
    });

    it('ColumnesTable_ambHiddenUnitatValues_elPassaAlCampUnitatAgregacio', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [{ agregacio: 'AVERAGE' }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(
            <ColumnesTable
                name="columnes"
                mostrarUnitat={true}
                hiddenUnitatValues={['MES', 'TRIMESTRE', 'ANY']}
                onChange={mocks.onChangeMock}
                value={[{ indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'AVERAGE' }]}
            />
        );

        expect(screen.getByTestId('field-columnes.0.unitatAgregacio')).toHaveAttribute(
            'data-hidden-enum-values',
            'MES,TRIMESTRE,ANY'
        );
    });

    it('ColumnesTable_enCanviarAgregacioSenseUnitat_netejaUnitatAgregacioResidual', () => {
        mocks.useFormContextMock.mockReturnValue({
            data: { aplicacio: { id: 7 }, columnes: [{ agregacio: 'AVERAGE', unitatAgregacio: 'MES' }] },
            apiRef: { current: { setFieldValue: mocks.setFieldValueMock } },
            fields: [],
            fieldErrors: [],
        });

        render(
            <ColumnesTable
                name="columnes"
                mostrarUnitat={true}
                onChange={mocks.onChangeMock}
                value={[{ indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'AVERAGE', unitatAgregacio: 'MES' }]}
            />
        );

        // Canviar d'AVERAGE a MAX (admet unitat) conserva unitatAgregacio
        fireEvent.click(screen.getByRole('button', { name: 'set-max:columnes.0.agregacio' }));
        expect(mocks.setFieldValueMock).toHaveBeenLastCalledWith('columnes', [
            { indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'MAX', unitatAgregacio: 'MES' },
        ]);

        // Canviar de MAX a SUM (no admet unitat) elimina unitatAgregacio residual
        fireEvent.click(screen.getByRole('button', { name: 'set-sum:columnes.0.agregacio' }));
        expect(mocks.setFieldValueMock).toHaveBeenLastCalledWith('columnes', [
            { indicador: { id: 1 }, titol: 'Columna 1', agregacio: 'SUM' },
        ]);
    });
});
