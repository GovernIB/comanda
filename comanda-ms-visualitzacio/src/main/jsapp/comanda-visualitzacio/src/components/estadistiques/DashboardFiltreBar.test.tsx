import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { LocalizationProvider } from '@mui/x-date-pickers/LocalizationProvider';
import { AdapterDayjs } from '@mui/x-date-pickers/AdapterDayjs';
import { describe, expect, it, vi, beforeEach } from 'vitest';
import DashboardFiltreBar from './DashboardFiltreBar';
import { DashboardFiltre } from '../../types/dashboardFiltre.model.ts';

const mocks = vi.hoisted(() => ({
    findMock: vi.fn().mockResolvedValue({ rows: [] }),
}));

vi.mock('reactlib', () => ({
    useResourceApiService: () => ({
        isReady: true,
        find: mocks.findMock,
    }),
}));

const renderComponent = (ui: React.ReactElement) =>
    render(<LocalizationProvider dateAdapter={AdapterDayjs}>{ui}</LocalizationProvider>);

const dimensioFiltre: DashboardFiltre = {
    id: 1,
    tipus: 'DIMENSIO',
    dimensioCodi: 'ORG',
    ordre: 1,
};

const periodeFiltre: DashboardFiltre = {
    id: 2,
    tipus: 'PERIODE',
    titol: 'Període',
    ordre: 2,
};

describe('DashboardFiltreBar', () => {
    beforeEach(() => {
        mocks.findMock.mockResolvedValue({ rows: [] });
    });

    it('DashboardFiltreBar_ambAplicacioId_escalaLaCercaDeValorsPerFilterByAppGroupByValor', async () => {
        renderComponent(
            <DashboardFiltreBar
                filtres={[dimensioFiltre]}
                value={{}}
                onChange={vi.fn()}
                aplicacioId={42}
            />
        );

        await waitFor(() => expect(mocks.findMock).toHaveBeenCalledTimes(1));
        expect(mocks.findMock).toHaveBeenCalledWith(
            expect.objectContaining({ namedQueries: ['filterByAppGroupByValor:42'] })
        );
    });

    it('DashboardFiltreBar_senseAplicacioId_noCercaValorsDeDimensio', async () => {
        renderComponent(
            <DashboardFiltreBar
                filtres={[dimensioFiltre]}
                value={{}}
                onChange={vi.fn()}
                aplicacioId={undefined}
            />
        );

        await new Promise((resolve) => setTimeout(resolve, 0));
        expect(mocks.findMock).not.toHaveBeenCalled();
    });
    it('DashboardFiltreBar_aplicaLaPropietatWrapAlContenidor', () => {
        const { container } = renderComponent(
            <DashboardFiltreBar
                filtres={[dimensioFiltre]}
                value={{}}
                onChange={vi.fn()}
                aplicacioId={undefined}
                wrap="nowrap"
            />
        );

        const flexBox = container.firstChild as HTMLElement;
        expect(flexBox).toHaveStyle({ flexWrap: 'nowrap' });
    });

    it('DashboardFiltreBar_periode_teclejarDataIncompletaNoPropagaInvalidDateINomesEmetDataValida', async () => {
        const user = userEvent.setup();
        const onChange = vi.fn();
        renderComponent(
            <DashboardFiltreBar
                filtres={[periodeFiltre]}
                value={{}}
                onChange={onChange}
                aplicacioId={1}
            />
        );

        const startGroup = screen.getByRole('group', { name: 'Període' });
        const monthSpin = startGroup.querySelector('[aria-label="Month"]') as HTMLElement;

        // Tecleig parcial (mes i dia sense any -> data invàlida): mai no ha de propagar "Invalid Date"
        await user.click(monthSpin);
        await user.keyboard('0620');
        expect(onChange).not.toHaveBeenCalled();

        // Tecleig parcial d'any ("202" -> any 0202 fora de rang minDate): tampoc no ha de propagar
        await user.keyboard('202');
        expect(onChange).not.toHaveBeenCalled();

        // Completar l'any (2025): ara sí que ha d'emetre la data ISO vàlida
        await user.keyboard('5');
        expect(onChange).toHaveBeenCalledTimes(1);
        expect(onChange).toHaveBeenCalledWith({
            periode: {
                periodeMode: 'ABSOLUT',
                absolutTipus: 'DATE_RANGE',
                absolutDataInici: '2025-06-20',
            },
        });
    });

    it('DashboardFiltreBar_periode_netejarDataValidaEliminaElCampIElPeriodeSiQuedaBuit', async () => {
        const user = userEvent.setup();
        const onChange = vi.fn();
        renderComponent(
            <DashboardFiltreBar
                filtres={[periodeFiltre]}
                value={{
                    periode: {
                        periodeMode: 'ABSOLUT',
                        absolutTipus: 'DATE_RANGE',
                        absolutDataInici: '2025-06-20',
                    },
                }}
                onChange={onChange}
                aplicacioId={1}
            />
        );

        const startGroup = screen.getByRole('group', { name: 'Període' });
        const sections = Array.from(startGroup.querySelectorAll('[role="spinbutton"]')) as HTMLElement[];
        for (const section of sections) {
            await user.click(section);
            await user.keyboard('{Backspace}');
        }

        expect(onChange).toHaveBeenCalledTimes(1);
        expect(onChange).toHaveBeenCalledWith({ periode: undefined });
    });

    it('DashboardFiltreBar_periode_predefinitDespresDEntradaInvalidaRestauraEstatLocal', async () => {
        const user = userEvent.setup();
        const onChange = vi.fn();
        renderComponent(
            <DashboardFiltreBar
                filtres={[periodeFiltre]}
                value={{}}
                onChange={onChange}
                aplicacioId={1}
            />
        );

        // Escrivim entrada parcial invàlida al camp d'inici
        const startGroup = screen.getByRole('group', { name: 'Període' });
        const monthSpin = startGroup.querySelector('[aria-label="Month"]') as HTMLElement;
        await user.click(monthSpin);
        await user.keyboard('0620');
        expect(onChange).not.toHaveBeenCalled();

        // Seleccionam un període predefinit ("Darrer mes")
        await user.click(screen.getByRole('button', { name: 'Períodes predefinits' }));
        await user.click(screen.getByRole('menuitem', { name: 'Darrer mes' }));

        expect(onChange).toHaveBeenCalledTimes(1);
        const emitted = onChange.mock.calls[0][0].periode;
        expect(emitted.periodeMode).toBe('ABSOLUT');
        expect(emitted.absolutTipus).toBe('DATE_RANGE');
        expect(emitted.absolutDataInici).toMatch(/^\d{4}-\d{2}-01$/);
        expect(emitted.absolutDataFi).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    });

    it('DashboardFiltreBar_periode_netejarDespresDEntradaParcialBuidaElsBuffersVisualsDeMUI', async () => {
        const user = userEvent.setup();
        const onChange = vi.fn();
        renderComponent(
            <DashboardFiltreBar
                filtres={[periodeFiltre]}
                value={{}}
                onChange={onChange}
                aplicacioId={1}
            />
        );

        // Escrivim dígits parcials a "Fins a" quan comença buit (null) -> MUI manté seccions internes 05/07/YYYY
        const endGroupBefore = screen.getByRole('group', { name: 'Fins a' });
        const endMonthSpinBefore = endGroupBefore.querySelector('[aria-label="Month"]') as HTMLElement;
        await user.click(endMonthSpinBefore);
        await user.keyboard('0507');
        expect(onChange).not.toHaveBeenCalled();
        expect(endGroupBefore.querySelector('[aria-label="Month"]')?.textContent).toBe('05');
        expect(endGroupBefore.querySelector('[aria-label="Day"]')?.textContent).toBe('07');

        // També escrivim dígits parcials (incloent un dígit d'any fora de rang) a "Període" ("Des de")
        const startGroupBefore = screen.getByRole('group', { name: 'Període' });
        const startMonthSpinBefore = startGroupBefore.querySelector('[aria-label="Month"]') as HTMLElement;
        await user.click(startMonthSpinBefore);
        await user.keyboard('06202');
        expect(onChange).not.toHaveBeenCalled();
        expect(startGroupBefore.querySelector('[aria-label="Month"]')?.textContent).toBe('06');

        // En clicar "Netejar", tots dos DatePicker s'han de remuntar i buidar visualment els seus buffers
        await user.click(screen.getByRole('button', { name: 'Períodes predefinits' }));
        await user.click(screen.getByRole('menuitem', { name: /Netejar/i }));

        expect(onChange).toHaveBeenCalledTimes(1);
        expect(onChange).toHaveBeenCalledWith({ periode: undefined });

        const endGroupAfter = screen.getByRole('group', { name: 'Fins a' });
        expect(endGroupAfter.querySelector('[aria-label="Month"]')?.textContent).toBe('MM');
        expect(endGroupAfter.querySelector('[aria-label="Day"]')?.textContent).toBe('DD');
        expect(endGroupAfter.querySelector('[aria-label="Year"]')?.textContent).toBe('YYYY');

        const startGroupAfter = screen.getByRole('group', { name: 'Període' });
        expect(startGroupAfter.querySelector('[aria-label="Month"]')?.textContent).toBe('MM');
        expect(startGroupAfter.querySelector('[aria-label="Day"]')?.textContent).toBe('DD');
        expect(startGroupAfter.querySelector('[aria-label="Year"]')?.textContent).toBe('YYYY');
    });
});
