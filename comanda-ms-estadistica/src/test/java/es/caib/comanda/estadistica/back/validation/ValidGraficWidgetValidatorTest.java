package es.caib.comanda.estadistica.back.validation;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum;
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
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusValors(GraficValueTypeEnum.NUMERIC);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.SUM);

        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testInvalidDosIndicadorsSenseTipusValors() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.SUM);

        assertFalse(validator.isValid(widget, context));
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
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusValors(GraficValueTypeEnum.PERCENTAGE);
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
    void testInvalidGaugeChartUnIndicadorPercentage() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.PERCENTAGE);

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

    @Test
    void testInvalidCombinacionsTipusGraficITipusDades() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        widget.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        widget.setAgregacioMax(TableColumnsEnum.SUM);
        widget.setTipusValors(GraficValueTypeEnum.NUMERIC);
        widget.setDescomposicioDimensio(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(3L));
        IndicadorTaula ind = new IndicadorTaula();
        ind.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind.setTitol("A");
        ind.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorsInfo(Arrays.asList(ind));

        // GAUGE_CHART no admet VARIS_INDICADORS ni UN_INDICADOR_AMB_DESCOMPOSICIO
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        assertFalse(validator.isValid(widget, context));
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        assertFalse(validator.isValid(widget, context));

        // BAR_CHART / LINE_CHART / PIE_CHART no admeten DOS_INDICADORS
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        assertFalse(validator.isValid(widget, context));
        widget.setTipusGrafic(TipusGraficEnum.LINE_CHART);
        assertFalse(validator.isValid(widget, context));
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        assertFalse(validator.isValid(widget, context));

        // PIE_CHART no admet UN_INDICADOR
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        assertFalse(validator.isValid(widget, context));

        // SPARK_LINE_CHART només admet UN_INDICADOR
        widget.setTipusGrafic(TipusGraficEnum.SPARK_LINE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        assertFalse(validator.isValid(widget, context));
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        assertTrue(validator.isValid(widget, context));
    }

    @Test
    void testGaugeIPieNoExigeixenTempsAgrupacioNiRestringeixenUnitatAgregacio() {
        // GAUGE_CHART + UN_INDICADOR sense tempsAgrupacio i amb unitatAgregacio=MES
        EstadisticaGraficWidget gaugeUn = new EstadisticaGraficWidget();
        gaugeUn.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        gaugeUn.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        gaugeUn.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        gaugeUn.setAgregacio(TableColumnsEnum.MAX);
        gaugeUn.setUnitatAgregacio(PeriodeUnitat.MES);
        assertTrue(validator.isValid(gaugeUn, context));

        // GAUGE_CHART + DOS_INDICADORS amb tempsAgrupacio=DIA (residual) però unitatAgregacioMax=MES
        EstadisticaGraficWidget gaugeDos = new EstadisticaGraficWidget();
        gaugeDos.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        gaugeDos.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        gaugeDos.setTipusValors(GraficValueTypeEnum.NUMERIC);
        gaugeDos.setTempsAgrupacio(PeriodeUnitat.DIA);
        gaugeDos.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        gaugeDos.setAgregacio(TableColumnsEnum.AVERAGE);
        gaugeDos.setUnitatAgregacio(PeriodeUnitat.MES);
        gaugeDos.setIndicadorMax(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(2L));
        gaugeDos.setAgregacioMax(TableColumnsEnum.MAX);
        gaugeDos.setUnitatAgregacioMax(PeriodeUnitat.ANY);
        assertTrue(validator.isValid(gaugeDos, context));

        // PIE_CHART + VARIS_INDICADORS sense tempsAgrupacio i amb unitatAgregacio=MES
        EstadisticaGraficWidget pieVaris = new EstadisticaGraficWidget();
        pieVaris.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        pieVaris.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        IndicadorTaula ind = new IndicadorTaula();
        ind.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind.setTitol("Visites");
        ind.setAgregacio(TableColumnsEnum.MAX);
        ind.setUnitatAgregacio(PeriodeUnitat.MES);
        pieVaris.setIndicadorsInfo(Arrays.asList(ind));
        assertTrue(validator.isValid(pieVaris, context));

        // PIE_CHART + UN_INDICADOR_AMB_DESCOMPOSICIO sense tempsAgrupacio
        EstadisticaGraficWidget pieDesc = new EstadisticaGraficWidget();
        pieDesc.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        pieDesc.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        pieDesc.setDescomposicioDimensio(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(5L));
        pieDesc.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        pieDesc.setAgregacio(TableColumnsEnum.AVERAGE);
        pieDesc.setUnitatAgregacio(PeriodeUnitat.MES);
        assertTrue(validator.isValid(pieDesc, context));
    }

    @Test
    void testInvalidDifferenceAmbTempsAgrupacioDiaIPermesQuanAgrupaPerDimensio() {
        EstadisticaGraficWidget barDia = new EstadisticaGraficWidget();
        barDia.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        barDia.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        barDia.setTempsAgrupacio(PeriodeUnitat.DIA);
        barDia.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        barDia.setAgregacio(TableColumnsEnum.DIFFERENCE);
        assertFalse(validator.isValid(barDia, context));

        barDia.setTempsAgrupacio(PeriodeUnitat.SETMANA);
        assertTrue(validator.isValid(barDia, context));

        // VARIS_INDICADORS amb DIFFERENCE i tempsAgrupacio=DIA també es rebutja
        EstadisticaGraficWidget barVarisDia = new EstadisticaGraficWidget();
        barVarisDia.setTipusGrafic(TipusGraficEnum.LINE_CHART);
        barVarisDia.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        barVarisDia.setTempsAgrupacio(PeriodeUnitat.DIA);
        IndicadorTaula diffInd = new IndicadorTaula();
        diffInd.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        diffInd.setTitol("Diff");
        diffInd.setAgregacio(TableColumnsEnum.DIFFERENCE);
        barVarisDia.setIndicadorsInfo(Arrays.asList(diffInd));
        assertFalse(validator.isValid(barVarisDia, context));

        // UN_INDICADOR_AMB_DESCOMPOSICIO amb agruparPerDimensioDescomposicio=true NO aplica tempsAgrupacio -> permès
        EstadisticaGraficWidget barDesc = new EstadisticaGraficWidget();
        barDesc.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        barDesc.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        barDesc.setDescomposicioDimensio(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(5L));
        barDesc.setAgruparPerDimensioDescomposicio(true);
        barDesc.setTempsAgrupacio(PeriodeUnitat.DIA);
        barDesc.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        barDesc.setAgregacio(TableColumnsEnum.DIFFERENCE);
        assertTrue(validator.isValid(barDesc, context));
    }

    @Test
    void testInvalidIndicadorsInfoAmbElementNull_noLlancaNpe() {
        EstadisticaGraficWidget widget = new EstadisticaGraficWidget();
        widget.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        IndicadorTaula ind = new IndicadorTaula();
        ind.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        ind.setTitol("Visites");
        ind.setAgregacio(TableColumnsEnum.SUM);
        widget.setIndicadorsInfo(Arrays.asList(null, ind));

        assertFalse(validator.isValid(widget, context));
    }

    @Test
    void testInvalidResourceReferenceSenseIdIPresetCountIRangPeriodeEspecific() {
        // 1. ResourceReference buida ({id: null}) a indicador, indicadorMax o descomposicioDimensio
        EstadisticaGraficWidget emptyRef = new EstadisticaGraficWidget();
        emptyRef.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        emptyRef.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        emptyRef.setTipusValors(GraficValueTypeEnum.NUMERIC);
        emptyRef.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        emptyRef.setAgregacio(TableColumnsEnum.SUM);
        emptyRef.setIndicadorMax(new es.caib.comanda.ms.logic.intf.model.ResourceReference<>());
        emptyRef.setAgregacioMax(TableColumnsEnum.SUM);
        assertFalse(validator.isValid(emptyRef, context));

        EstadisticaGraficWidget emptyDesc = new EstadisticaGraficWidget();
        emptyDesc.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        emptyDesc.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        emptyDesc.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        emptyDesc.setAgregacio(TableColumnsEnum.SUM);
        emptyDesc.setDescomposicioDimensio(new es.caib.comanda.ms.logic.intf.model.ResourceReference<>());
        assertFalse(validator.isValid(emptyDesc, context));

        // 2. PRESET DARRERS_N_DIES sense presetCount o <= 0
        EstadisticaGraficWidget presetN = new EstadisticaGraficWidget();
        presetN.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        presetN.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        presetN.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        presetN.setAgregacio(TableColumnsEnum.SUM);
        presetN.setPeriodeMode(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.PRESET);
        presetN.setPresetPeriode(es.caib.comanda.estadistica.logic.intf.model.periode.PresetPeriode.DARRERS_N_DIES);
        assertFalse(validator.isValid(presetN, context));
        presetN.setPresetCount(0);
        assertFalse(validator.isValid(presetN, context));
        presetN.setPresetCount(7);
        assertTrue(validator.isValid(presetN, context));

        // 3. SPECIFIC_PERIOD_OF_YEAR fora de rang (mes 15, trimestre 5, inici > fi)
        EstadisticaGraficWidget specPeriod = new EstadisticaGraficWidget();
        specPeriod.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        specPeriod.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        specPeriod.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        specPeriod.setAgregacio(TableColumnsEnum.SUM);
        specPeriod.setPeriodeMode(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.ABSOLUT);
        specPeriod.setAbsolutTipus(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR);
        specPeriod.setAbsolutAnyReferencia(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeEspecificAny.CURRENT_YEAR);
        specPeriod.setAbsolutPeriodeUnitat(PeriodeUnitat.MES);
        specPeriod.setAbsolutPeriodeInici(1);
        specPeriod.setAbsolutPeriodeFi(15);
        assertFalse(validator.isValid(specPeriod, context));

        specPeriod.setAbsolutPeriodeUnitat(PeriodeUnitat.TRIMESTRE);
        specPeriod.setAbsolutPeriodeInici(3);
        specPeriod.setAbsolutPeriodeFi(2);
        assertFalse(validator.isValid(specPeriod, context));

        specPeriod.setAbsolutPeriodeFi(4);
        assertTrue(validator.isValid(specPeriod, context));

        // 4. DATE_RANGE invertit (absolutDataInici > absolutDataFi) rebutjat; igual, posterior o obert acceptat
        EstadisticaGraficWidget dateRange = new EstadisticaGraficWidget();
        dateRange.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        dateRange.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        dateRange.setIndicador(es.caib.comanda.ms.logic.intf.model.ResourceReference.toResourceReference(1L));
        dateRange.setAgregacio(TableColumnsEnum.SUM);
        dateRange.setPeriodeMode(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.ABSOLUT);
        dateRange.setAbsolutTipus(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus.DATE_RANGE);
        dateRange.setAbsolutDataInici(java.time.LocalDate.of(2026, 6, 15));
        dateRange.setAbsolutDataFi(java.time.LocalDate.of(2026, 6, 1));
        assertFalse(validator.isValid(dateRange, context));

        dateRange.setAbsolutDataFi(java.time.LocalDate.of(2026, 6, 15));
        assertTrue(validator.isValid(dateRange, context));
        dateRange.setAbsolutDataFi(null);
        assertTrue(validator.isValid(dateRange, context));

        // 5. SPECIFIC_PERIOD_OF_YEAR amb SETMANA 53: rebutjat per a SPECIFIC_YEAR de 52 setmanes (2025),
        // acceptat per a SPECIFIC_YEAR de 53 setmanes (2026) i per a CURRENT_YEAR
        specPeriod.setAbsolutPeriodeUnitat(PeriodeUnitat.SETMANA);
        specPeriod.setAbsolutAnyReferencia(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeEspecificAny.SPECIFIC_YEAR);
        specPeriod.setAbsolutAnyValor(2025);
        specPeriod.setAbsolutPeriodeInici(1);
        specPeriod.setAbsolutPeriodeFi(53);
        assertFalse(validator.isValid(specPeriod, context));

        specPeriod.setAbsolutPeriodeFi(52);
        assertTrue(validator.isValid(specPeriod, context));

        specPeriod.setAbsolutAnyValor(2026);
        specPeriod.setAbsolutPeriodeFi(53);
        assertTrue(validator.isValid(specPeriod, context));

        specPeriod.setAbsolutAnyReferencia(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeEspecificAny.CURRENT_YEAR);
        specPeriod.setAbsolutAnyValor(null);
        specPeriod.setAbsolutPeriodeFi(53);
        assertTrue(validator.isValid(specPeriod, context));
    }
}
