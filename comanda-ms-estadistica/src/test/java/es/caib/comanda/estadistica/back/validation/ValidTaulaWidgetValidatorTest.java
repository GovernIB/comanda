package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaTaulaWidget;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;

import javax.validation.ConstraintValidatorContext;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
public class ValidTaulaWidgetValidatorTest {

    @Mock
    private MessageSource messageSource;

    @Mock
    private ConstraintValidatorContext context;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder builder;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder.NodeBuilderDefinedContext nodeBuilder;

    private ValidTaulaWidgetValidator validator;

    @BeforeEach
    void setUp() {
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                new org.springframework.web.context.request.ServletRequestAttributes(request));

        validator = new ValidTaulaWidgetValidator(messageSource);
        validator.initialize(null);

        lenient().when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(builder);
        lenient().when(builder.addNode(anyString())).thenReturn(nodeBuilder);
        lenient().when(nodeBuilder.addConstraintViolation()).thenReturn(context);

        lenient().when(messageSource.getMessage(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenThrow(new org.springframework.context.NoSuchMessageException("mock"));
    }

    private static EstadisticaTaulaWidget newWidget() {
        EstadisticaTaulaWidget widget = new EstadisticaTaulaWidget();
        // dimensioAgrupacio és obligatori (validateDimensioAgrupacio); es fixa aquí perquè cada test
        // només exerciti la particularitat que li pertoca comprovar.
        widget.setDimensioAgrupacio(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        return widget;
    }

    private static IndicadorTaula newColumna(long indicadorId, String titol, TableColumnsEnum agregacio) {
        IndicadorTaula ind = new IndicadorTaula();
        ind.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(indicadorId));
        ind.setTitol(titol);
        ind.setAgregacio(agregacio);
        return ind;
    }

    @Test
    void testValidPercentageNotMixed() {
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.PERCENTAGE);
        IndicadorTaula ind2 = newColumna(2L, "Sessions", TableColumnsEnum.PERCENTAGE);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidPercentageMixedWithSumOfDifferentIndicador() {
        // Percentatge i suma d'indicadors diferents no interfereixen entre si: cada columna es calcula
        // de manera independent (veure FetRepositoryCustomImpl.processPercentages/calculatePercentages).
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.PERCENTAGE);
        IndicadorTaula ind2 = newColumna(2L, "Sessions", TableColumnsEnum.SUM);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidPercentageCombinedWithSumOfSameIndicador() {
        // Percentatge que deriva d'una columna base numèrica (SUM) del mateix indicador: vàlid, ja que
        // FetRepositoryCustomImpl.calculateDependentPercentages pot parsejar el valor base com a número.
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.PERCENTAGE);
        IndicadorTaula ind2 = newColumna(1L, "Visites (total)", TableColumnsEnum.SUM);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidPercentageCombinedWithFirstSeenOfSameIndicador() {
        // Des que FetRepositoryCustomImpl només deriva PERCENTAGE d'una columna SUM, combinar PERCENTAGE
        // amb FIRST_SEEN del mateix indicador executa PERCENTAGE de manera autònoma (via SUM SQL) i és vàlid.
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.PERCENTAGE);
        IndicadorTaula ind2 = newColumna(1L, "Primera visita", TableColumnsEnum.FIRST_SEEN);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidPercentageCombinedWithLastSeenOfSameIndicador() {
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.PERCENTAGE);
        IndicadorTaula ind2 = newColumna(1L, "Darrera visita", TableColumnsEnum.LAST_SEEN);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidSumNotMixed() {
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.SUM);
        IndicadorTaula ind2 = newColumna(2L, "Sessions", TableColumnsEnum.SUM);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidDifferentUnits() {
        // FetRepositoryDialect suporta diferents unitats d'agregació mitjançant UNION ALL.
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.AVERAGE);
        ind1.setUnitatAgregacio(PeriodeUnitat.DIA);

        IndicadorTaula ind2 = newColumna(2L, "Sessions", TableColumnsEnum.AVERAGE);
        ind2.setUnitatAgregacio(PeriodeUnitat.MES);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidMaxMinDifferentUnitsAndNullUnit() {
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Màxim per defecte", TableColumnsEnum.MAX);
        IndicadorTaula ind2 = newColumna(2L, "Mínim mensual", TableColumnsEnum.MIN);
        ind2.setUnitatAgregacio(PeriodeUnitat.MES);
        IndicadorTaula ind3 = newColumna(3L, "Mitjana diària", TableColumnsEnum.AVERAGE);
        ind3.setUnitatAgregacio(PeriodeUnitat.DIA);

        widget.setColumnes(Arrays.asList(ind1, ind2, ind3));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidAverageWithoutUnit() {
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.AVERAGE);

        widget.setColumnes(Arrays.asList(ind1));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidSecondIndicadorMissing() {
        // La segona columna sense indicador seleccionat ha de fallar la validació
        EstadisticaTaulaWidget widget = newWidget();

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.SUM);

        IndicadorTaula ind2 = new IndicadorTaula();
        // ind2 sense indicador -> hauria de fallar
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.SUM);

        widget.setColumnes(Arrays.asList(ind1, ind2));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidMissingDimensioAgrupacio() {
        EstadisticaTaulaWidget widget = new EstadisticaTaulaWidget();
        widget.setDimensioAgrupacio(null);

        IndicadorTaula ind1 = newColumna(1L, "Visites", TableColumnsEnum.SUM);
        widget.setColumnes(Arrays.asList(ind1));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidIndicadorAmbIdNull_noLlancaNpe() {
        EstadisticaTaulaWidget widget = newWidget();
        IndicadorTaula ind = new IndicadorTaula();
        ind.setIndicador(new es.caib.comanda.ms.logic.intf.model.ResourceReference<>());
        ind.setTitol("Sense ID");
        ind.setAgregacio(TableColumnsEnum.SUM);
        widget.setColumnes(Arrays.asList(ind));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidColumnaOrdenacioForaDeRangILimitNoPositiu() {
        EstadisticaTaulaWidget widget = newWidget();
        widget.setColumnes(Arrays.asList(newColumna(1L, "Visites", TableColumnsEnum.SUM)));

        widget.setColumnaOrdenacio(1); // fora de rang (només hi ha índex 0)
        assertFalse(validator.isValid(widget, context));

        widget.setColumnaOrdenacio(-1);
        assertFalse(validator.isValid(widget, context));

        widget.setColumnaOrdenacio(0);
        widget.setLimitResultats(0);
        assertFalse(validator.isValid(widget, context));

        widget.setLimitResultats(10);
        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidColumnesAmbElementNull_noLlancaNpe() {
        EstadisticaTaulaWidget widget = newWidget();
        widget.setColumnes(Arrays.asList(null, newColumna(1L, "Visites", TableColumnsEnum.SUM)));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDimensioAgrupacioAmbIdNull() {
        EstadisticaTaulaWidget widget = new EstadisticaTaulaWidget();
        widget.setDimensioAgrupacio(new es.caib.comanda.ms.logic.intf.model.ResourceReference<>());
        widget.setColumnes(Arrays.asList(newColumna(1L, "Visites", TableColumnsEnum.SUM)));

        assertFalse(validator.isValid(widget, context));
    }
}
