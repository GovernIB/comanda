package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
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
public class ValidGraficWidgetValidatorTest {

    @Mock
    private MessageSource messageSource;

    @Mock
    private ConstraintValidatorContext context;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder builder;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder.NodeBuilderDefinedContext nodeBuilder;

    private ValidGraficWidgetValidator validator;

    @BeforeEach
    void setUp() {
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                new org.springframework.web.context.request.ServletRequestAttributes(request));

        validator = new ValidGraficWidgetValidator(messageSource);
        validator.initialize(null);

        lenient().when(context.buildConstraintViolationWithTemplate(anyString())).thenReturn(builder);
        lenient().when(builder.addNode(anyString())).thenReturn(nodeBuilder);
        lenient().when(nodeBuilder.addConstraintViolation()).thenReturn(context);

        lenient().when(messageSource.getMessage(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenThrow(new org.springframework.context.NoSuchMessageException("mock"));
    }

    @Test
    void testValidPercentageNotMixed() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.PERCENTAGE);

        IndicadorTaula ind2 = new IndicadorTaula();
        ind2.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.PERCENTAGE);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidPercentageMixedWithSum() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.PERCENTAGE);

        IndicadorTaula ind2 = new IndicadorTaula();
        ind2.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.SUM);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testValidSumNotMixed() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.SUM);

        IndicadorTaula ind2 = new IndicadorTaula();
        ind2.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.SUM);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidSecondIndicadorMissing() {
        // El segon indicador sense indicador seleccionat ha de fallar la validació
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.SUM);

        IndicadorTaula ind2 = new IndicadorTaula();
        // ind2 sense indicador -> hauria de fallar
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.SUM);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDosIndicadorsSenseIndicadorMax() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testValidDosIndicadorsAmbTotsElsCamps() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.SUM);

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDosIndicadorsPercentatgeMesclat() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.PERCENTAGE);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testValidDosIndicadorsUnitatsDiferents() {
        // FetRepositoryDialect suporta diferents unitats d'agregació mitjançant UNION ALL.
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.AVERAGE);
        widget.setUnitatAgregacio(PeriodeUnitat.DIA);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.AVERAGE);
        widget.setUnitatAgregacioMax(PeriodeUnitat.MES);

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidVarisIndicadorsAverageUnitatsDiferents() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.AVERAGE);
        ind1.setUnitatAgregacio(PeriodeUnitat.DIA);

        IndicadorTaula ind2 = new IndicadorTaula();
        ind2.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        ind2.setTitol("Sessions");
        ind2.setAgregacio(TableColumnsEnum.AVERAGE);
        ind2.setUnitatAgregacio(PeriodeUnitat.MES);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testValidVarisIndicadorsMaxMinUnitatsDiferents() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Màxim per defecte");
        ind1.setAgregacio(TableColumnsEnum.MAX);

        IndicadorTaula ind2 = new IndicadorTaula();
        ind2.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        ind2.setTitol("Màxim diari");
        ind2.setAgregacio(TableColumnsEnum.MAX);
        ind2.setUnitatAgregacio(PeriodeUnitat.DIA);

        IndicadorTaula ind3 = new IndicadorTaula();
        ind3.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(3L));
        ind3.setTitol("Mínim mensual");
        ind3.setAgregacio(TableColumnsEnum.MIN);
        ind3.setUnitatAgregacio(PeriodeUnitat.MES);

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2, ind3));

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidVarisIndicadorsAverageSenseUnitat() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind1.setTitol("Visites");
        ind1.setAgregacio(TableColumnsEnum.AVERAGE);

        widget.setIndicadorsInfo(Arrays.asList(ind1));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidFirstSeenLastSeenEnGrafic() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.LINE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.FIRST_SEEN);

        assertFalse(validator.isValid(widget, context));

        widget.setAgregacio(TableColumnsEnum.LAST_SEEN);
        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDifferenceEnPieIGauge() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.DIFFERENCE);

        assertFalse(validator.isValid(widget, context));

        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        assertFalse(validator.isValid(widget, context));

        widget.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDosIndicadorsAmbdosPercentage() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.PERCENTAGE);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.PERCENTAGE);

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidUnitatAgregacioSuperiorATempsAgrupacio() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.MAX);
        widget.setUnitatAgregacio(PeriodeUnitat.MES);

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidTipusGraficNoSuportat() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.SCATTER_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));

        widget.setTipusGrafic(TipusGraficEnum.HEATMAP_CHART);
        assertFalse(validator.isValid(widget, context));
    }
}
