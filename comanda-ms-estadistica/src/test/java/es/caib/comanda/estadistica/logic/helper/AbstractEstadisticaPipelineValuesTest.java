package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.client.model.Entorn;
import es.caib.comanda.client.model.EntornApp;
import es.caib.comanda.client.model.EntornRef;
import es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator;
import es.caib.comanda.estadistica.back.validation.ValidSimpleWidgetValidator;
import es.caib.comanda.estadistica.back.validation.ValidTaulaWidgetValidator;
import es.caib.comanda.estadistica.logic.intf.model.consulta.DashboardFiltreSeleccio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetGraficItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetSimpleItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetTaulaItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatDadesResultat;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatFiltreSql;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAlineacio;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAnchor;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaTaulaWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.DashboardItemRepository;
import es.caib.comanda.estadistica.persist.repository.DimensioRepository;
import es.caib.comanda.estadistica.persist.repository.FetRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorFormulaTermeRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorRepository;
import es.caib.comanda.estadistica.persist.repository.UnitatOrganitzativaRepository;
import es.caib.comanda.estadistica.persist.repository.dialect.TestEntityManagerFactoryHelper;
import es.caib.comanda.ms.logic.helper.AuthenticationHelper;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Answers;
import org.springframework.context.ApplicationContext;
import org.springframework.context.MessageSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import javax.validation.ConstraintValidatorContext;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static es.caib.comanda.estadistica.logic.helper.EstadisticaPipelineTestFixture.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Suite compartida end-to-end del càlcul d'estadístiques:
 * {@code Testcontainers (PostgreSQL 15 / Oracle) -> FetRepositoryDialect -> FetRepositoryCustomImpl -> ConsultaEstadisticaHelper.getDadesWidget(...)}.
 *
 * <p>Sense Spring Boot, Liquibase, Hazelcast ni frontend: només el repositori SQL real i stubs mínims per a
 * col·laboradors no relacionats amb el càlcul.</p>
 */
public abstract class AbstractEstadisticaPipelineValuesTest {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    protected abstract TestEntityManagerFactoryHelper.Handle emfHandle();

    protected abstract NamedParameterJdbcTemplate jdbc();

    protected ConsultaEstadisticaHelper helper;
    protected DashboardSeguretatHelper dashboardSeguretatHelper;
    protected Map<Long, DashboardItemEntity> itemsById;

    protected IndicadorEntity indVisites;
    protected IndicadorEntity indRebutjats;
    protected IndicadorEntity indSessions;
    protected IndicadorEntity indLong;
    protected IndicadorEntity indFormulaNetes;
    protected IndicadorEntity indFormulaBuida;

    protected DimensioEntity dimDepartament;
    protected DimensioEntity dimCanal;

    private ValidSimpleWidgetValidator simpleValidator;
    private ValidGraficWidgetValidator graficValidator;
    private ValidTaulaWidgetValidator taulaValidator;

    @BeforeEach
    void setUpPipeline() {
        seedData(jdbc());
        itemsById = new HashMap<>();

        indVisites = indicadorSimple(1L, IND_VISITES, "Visites");
        indRebutjats = indicadorSimple(2L, IND_REBUTJATS, "Rebutjats");
        indSessions = indicadorSimple(3L, IND_SESSIONS, "Sessions");
        indLong = indicadorSimple(4L, IND_LONG_CODE, "Indicador llarg");
        indFormulaNetes = indicadorFormula(5L, IND_FORMULA_NETES, "Visites netes");
        indFormulaBuida = indicadorFormula(6L, IND_FORMULA_BUIDA, "Formula buida");

        dimDepartament = dimensio(10L, DIM_DEPARTAMENT, "Departament");
        dimCanal = dimensio(11L, DIM_CANAL, "Canal");

        List<IndicadorFormulaTermeEntity> termesNetes = Arrays.asList(
                terme(101L, indFormulaNetes, indVisites, OperadorFormulaEnum.SUMA, 1),
                terme(102L, indFormulaNetes, indRebutjats, OperadorFormulaEnum.RESTA, 2));

        helper = buildHelper(emfHandle(), itemsById,
                Arrays.asList(indVisites, indRebutjats, indSessions, indLong, indFormulaNetes, indFormulaBuida),
                Map.of(indFormulaNetes.getId(), termesNetes, indFormulaBuida.getId(), Collections.emptyList()),
                Arrays.asList(dimDepartament, dimCanal));

        MessageSource messageSource = mock(MessageSource.class);
        lenient().when(messageSource.getMessage(anyString(), any(), any())).thenAnswer(inv -> inv.getArgument(0));
        simpleValidator = new ValidSimpleWidgetValidator(messageSource);
        graficValidator = new ValidGraficWidgetValidator(messageSource);
        taulaValidator = new ValidTaulaWidgetValidator(messageSource);
    }

    @AfterEach
    void tearDownPipeline() {
        cleanData(jdbc());
    }

    protected ConsultaEstadisticaHelper buildHelper(TestEntityManagerFactoryHelper.Handle handle,
                                                    Map<Long, DashboardItemEntity> itemStore,
                                                    List<IndicadorEntity> indicadors,
                                                    Map<Long, List<IndicadorFormulaTermeEntity>> termesPerFormulaId,
                                                    List<DimensioEntity> dimensions) {
        FetRepository fetRepositoryProxy = createFetRepositoryProxy(handle.repository());

        DashboardItemRepository dashboardItemRepo = mock(DashboardItemRepository.class);
        lenient().when(dashboardItemRepo.findById(anyLong()))
                .thenAnswer(inv -> Optional.ofNullable(itemStore.get(inv.getArgument(0))));

        IndicadorRepository indicadorRepo = mock(IndicadorRepository.class);
        lenient().when(indicadorRepo.findByCodiAndEntornAppId(anyString(), anyLong()))
                .thenAnswer(inv -> {
                    String codi = inv.getArgument(0);
                    Long env = inv.getArgument(1);
                    return indicadors.stream()
                            .filter(i -> i.getCodi().equals(codi) && i.getEntornAppId().equals(env))
                            .findFirst();
                });

        IndicadorFormulaTermeRepository termeRepo = mock(IndicadorFormulaTermeRepository.class);
        lenient().when(termeRepo.findByIndicadorFormulaIdOrderByOrdreAsc(anyLong()))
                .thenAnswer(inv -> termesPerFormulaId.getOrDefault(inv.getArgument(0), Collections.emptyList()));

        DimensioRepository dimensioRepo = mock(DimensioRepository.class);
        lenient().when(dimensioRepo.findByCodiAndEntornAppId(anyString(), anyLong()))
                .thenAnswer(inv -> {
                    String codi = inv.getArgument(0);
                    Long env = inv.getArgument(1);
                    return dimensions.stream()
                            .filter(d -> d.getCodi().equals(codi) && d.getEntornAppId().equals(env))
                            .findFirst();
                });

        UnitatOrganitzativaRepository uoRepo = mock(UnitatOrganitzativaRepository.class);
        AtributsVisualsHelper atributsVisualsHelper = mock(AtributsVisualsHelper.class);
        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(DashboardItemEntity.class))).thenReturn(null);
        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(EstadisticaWidgetEntity.class))).thenReturn(null);

        DashboardStyleResolverHelper styleResolver = mock(DashboardStyleResolverHelper.class);
        EstadisticaClientHelper clientHelper = mock(EstadisticaClientHelper.class);
        EntornApp entornApp = new EntornApp();
        entornApp.setId(ENTORN_APP_ID);
        entornApp.setEntorn(EntornRef.builder().id(ENTORN_ID).nom(ENTORN_CODI).build());
        Entorn entorn = Entorn.builder().id(ENTORN_ID).codi(ENTORN_CODI).nom(ENTORN_CODI).build();
        lenient().when(clientHelper.entornAppFindByAppAndEntorn(APP_ID, ENTORN_ID)).thenReturn(entornApp);
        lenient().when(clientHelper.entornById(ENTORN_ID)).thenReturn(entorn);

        DashboardSeguretatHelper seguretatHelper = mock(DashboardSeguretatHelper.class);
        lenient().when(seguretatHelper.resoldre(anyLong()))
                .thenReturn(SeguretatDadesResultat.builder().exempt(true).build());
        this.dashboardSeguretatHelper = seguretatHelper;

        OrganitzativaTreeHelper orgTreeHelper = mock(OrganitzativaTreeHelper.class);
        AuthenticationHelper authHelper = mock(AuthenticationHelper.class);

        ApplicationContext appCtx = mock(ApplicationContext.class);
        I18nUtil i18nUtil = mock(I18nUtil.class);
        ReflectionTestUtils.setField(I18nUtil.class, "applicationContext", appCtx);
        lenient().when(appCtx.getBean(I18nUtil.class)).thenReturn(i18nUtil);
        lenient().when(i18nUtil.getI18nMessage(anyString())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(any(), any())).thenAnswer(inv -> inv.getArgument(0));

        return new ConsultaEstadisticaHelper(
                fetRepositoryProxy,
                dashboardItemRepo,
                uoRepo,
                dimensioRepo,
                indicadorRepo,
                termeRepo,
                atributsVisualsHelper,
                styleResolver,
                clientHelper,
                seguretatHelper,
                orgTreeHelper,
                authHelper);
    }

    protected InformeWidgetItem execute(EstadisticaWidgetEntity<?> widget) {
        return execute(widget, null);
    }

    protected InformeWidgetItem execute(EstadisticaWidgetEntity<?> widget, DashboardFiltreSeleccio filtre) {
        DashboardItemEntity item = dashboardItem(widget);
        itemsById.put(item.getId(), item);
        return helper.getDadesWidget(item, false, filtre);
    }

    private InformeWidgetSimpleItem executeSimple(EstadisticaSimpleWidgetEntity widget, DashboardFiltreSeleccio filtre) {
        InformeWidgetItem result = execute(widget, filtre);
        assertThat(result).isInstanceOf(InformeWidgetSimpleItem.class);
        assertThat(result.isError()).isFalse();
        assertThat(result.getTipus()).isEqualTo(WidgetTipus.SIMPLE);
        return (InformeWidgetSimpleItem) result;
    }

    private InformeWidgetGraficItem executeGrafic(EstadisticaGraficWidgetEntity widget, DashboardFiltreSeleccio filtre) {
        InformeWidgetItem result = execute(widget, filtre);
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
        assertThat(result.isError()).isFalse();
        assertThat(result.getTipus()).isEqualTo(WidgetTipus.GRAFIC);
        return (InformeWidgetGraficItem) result;
    }

    private InformeWidgetTaulaItem executeTaula(EstadisticaTaulaWidgetEntity widget, DashboardFiltreSeleccio filtre) {
        InformeWidgetItem result = execute(widget, filtre);
        assertThat(result).isInstanceOf(InformeWidgetTaulaItem.class);
        assertThat(result.isError()).isFalse();
        assertThat(result.getTipus()).isEqualTo(WidgetTipus.TAULA);
        return (InformeWidgetTaulaItem) result;
    }

    // =========================================================================
    // PART A.1 — SIMPLE WIDGETS
    // =========================================================================

    @Test
    void simple_allNineAllowedAggregations_exactDtoValues() {
        assertThat(executeSimple(simpleWidget("S-SUM", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("181");
        assertThat(executeSimple(simpleWidget("S-AVG-MES", indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.MES, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("45.25");
        assertThat(Double.parseDouble(executeSimple(simpleWidget("S-AVG-DIA", indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA, MAIN_START, MAIN_END), null).getValor()))
                .isCloseTo(22.625, within(0.01));
        assertThat(executeSimple(simpleWidget("S-MAX", indVisites, TableColumnsEnum.MAX, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("114");
        assertThat(executeSimple(simpleWidget("S-MIN", indVisites, TableColumnsEnum.MIN, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("0");
        assertThat(executeSimple(simpleWidget("S-INITIAL", indVisites, TableColumnsEnum.INITIAL, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("0");
        assertThat(executeSimple(simpleWidget("S-FINAL", indVisites, TableColumnsEnum.FINAL, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("7");
        assertThat(executeSimple(simpleWidget("S-DIFF", indVisites, TableColumnsEnum.DIFFERENCE, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("7");
        assertThat(executeSimple(simpleWidget("S-FIRST", indVisites, TableColumnsEnum.FIRST_SEEN, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("08/01/2024");
        assertThat(executeSimple(simpleWidget("S-LAST", indVisites, TableColumnsEnum.LAST_SEEN, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("05/04/2024");
    }

    @Test
    void simple_firstSeenLastSeen_countsExplicitZeroDay() {
        assertThat(executeSimple(simpleWidget("Z-FIRST", indVisites, TableColumnsEnum.FIRST_SEEN, null, ZERO_DATE_START, ZERO_DATE_END), null).getValor())
                .isEqualTo("18/11/2024");
        assertThat(executeSimple(simpleWidget("Z-LAST", indVisites, TableColumnsEnum.LAST_SEEN, null, ZERO_DATE_START, ZERO_DATE_END), null).getValor())
                .isEqualTo("22/11/2024");
    }

    @Test
    void simple_decimalTinyNegativeAndLongHyphenatedIndicator() {
        assertThat(executeSimple(simpleWidget("DEC", indVisites, TableColumnsEnum.SUM, null, DECIMAL_START, DECIMAL_END), null).getValor())
                .isEqualTo("12.5");
        assertThat(executeSimple(simpleWidget("TINY", indVisites, TableColumnsEnum.SUM, null, TINY_NEG_START, TINY_NEG_END), null).getValor())
                .isEqualTo("0");
        assertThat(executeSimple(simpleWidget("LONG", indLong, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("20");
    }

    @Test
    void simple_compararPeriodeAnterior_positiveNegativeZeroAndDateNull() {
        EstadisticaSimpleWidgetEntity pos = simpleWidget("C-POS", indVisites, TableColumnsEnum.SUM, null, CMP_POS_START, CMP_POS_END);
        pos.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem posItem = executeSimple(pos, null);
        assertThat(posItem.getValor()).isEqualTo("30");
        assertThat(posItem.getCanviPercentual()).isEqualTo("50.00");

        EstadisticaSimpleWidgetEntity prevZero = simpleWidget("C-PZ", indVisites, TableColumnsEnum.SUM, null, CMP_PREV_ZERO_START, CMP_PREV_ZERO_END);
        prevZero.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem pzItem = executeSimple(prevZero, null);
        assertThat(pzItem.getValor()).isEqualTo("15");
        assertThat(pzItem.getCanviPercentual()).isEqualTo("100.00");

        EstadisticaSimpleWidgetEntity neg = simpleWidget("C-NEG", indVisites, TableColumnsEnum.SUM, null, CMP_NEG_START, CMP_NEG_END);
        neg.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem negItem = executeSimple(neg, null);
        assertThat(negItem.getValor()).isEqualTo("0");
        assertThat(negItem.getCanviPercentual()).isEqualTo("-100.00");

        EstadisticaSimpleWidgetEntity bothZero = simpleWidget("C-BZ", indVisites, TableColumnsEnum.SUM, null, CMP_BOTH_ZERO_START, CMP_BOTH_ZERO_END);
        bothZero.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem bzItem = executeSimple(bothZero, null);
        assertThat(bzItem.getValor()).isEqualTo("0");
        assertThat(bzItem.getCanviPercentual()).isEqualTo("0.00");

        EstadisticaSimpleWidgetEntity firstSeen = simpleWidget("C-FS", indVisites, TableColumnsEnum.FIRST_SEEN, null, MAIN_START, MAIN_END);
        firstSeen.setCompararPeriodeAnterior(true);
        assertThat(executeSimple(firstSeen, null).getCanviPercentual()).isNull();

        EstadisticaSimpleWidgetEntity lastSeen = simpleWidget("C-LS", indVisites, TableColumnsEnum.LAST_SEEN, null, MAIN_START, MAIN_END);
        lastSeen.setCompararPeriodeAnterior(true);
        assertThat(executeSimple(lastSeen, null).getCanviPercentual()).isNull();
    }

    @Test
    void simple_compararPeriodeAnterior_catalanDefaultLocaleUsesDotDecimal() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("ca", "ES"));
            EstadisticaSimpleWidgetEntity pos = simpleWidget("C-LOC", indVisites, TableColumnsEnum.SUM, null, CMP_POS_START, CMP_POS_END);
            pos.setCompararPeriodeAnterior(true);
            assertThat(executeSimple(pos, null).getCanviPercentual()).isEqualTo("50.00");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    void simple_relatiuWithFixedFilter_clampedAndShiftedPreviousPeriodAreSymmetric() {
        // Clamped: 30-day relative widget constrained to 10-day filter [2024-09-11..2024-09-20]
        // -> previous period shifts back by effective 10 days [2024-09-01..2024-09-10] (value 20) -> +50.00%
        EstadisticaSimpleWidgetEntity clamped = simpleWidget("R-CLAMP", indVisites, TableColumnsEnum.SUM, null, null, null);
        setRelatiuPeriode(clamped, PeriodeAnchor.ARA, 30, PeriodeUnitat.DIA, PeriodeAlineacio.ROLLING);
        clamped.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem clampedItem = executeSimple(clamped, filtreDates(CMP_POS_START, CMP_POS_END));
        assertThat(clampedItem.getValor()).isEqualTo("30");
        assertThat(clampedItem.getCanviPercentual()).isEqualTo("50.00");

        // Unclamped shifted: 10-day relative widget anchored at filter end [2024-09-01..2024-09-20]
        // -> current [2024-09-10..2024-09-20] (30), previous [2024-08-31..2024-09-09] (20) -> +50.00%
        EstadisticaSimpleWidgetEntity shifted = simpleWidget("R-SHIFT", indVisites, TableColumnsEnum.SUM, null, null, null);
        setRelatiuPeriode(shifted, PeriodeAnchor.ARA, 10, PeriodeUnitat.DIA, PeriodeAlineacio.ROLLING);
        shifted.setCompararPeriodeAnterior(true);
        InformeWidgetSimpleItem shiftedItem = executeSimple(shifted, filtreDates(LocalDate.of(2024, 9, 1), CMP_POS_END));
        assertThat(shiftedItem.getValor()).isEqualTo("30");
        assertThat(shiftedItem.getCanviPercentual()).isEqualTo("50.00");
    }

    @Test
    void simple_formulaPartialNullAllNullAndEmptyTermsFallback() {
        // Window 6: 2024-08-02 (10 - 4 = 6), 2024-08-04 (10 - COALESCE(null,0) = 10), 2024-08-06 (sessions=7 -> NULL)
        assertThat(executeSimple(simpleWidget("F-SUM", indFormulaNetes, TableColumnsEnum.SUM, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("16");
        assertThat(executeSimple(simpleWidget("F-MAX", indFormulaNetes, TableColumnsEnum.MAX, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("10");
        assertThat(executeSimple(simpleWidget("F-MIN", indFormulaNetes, TableColumnsEnum.MIN, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("6");
        assertThat(executeSimple(simpleWidget("F-FIRST", indFormulaNetes, TableColumnsEnum.FIRST_SEEN, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("02/08/2024");
        assertThat(executeSimple(simpleWidget("F-LAST", indFormulaNetes, TableColumnsEnum.LAST_SEEN, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("04/08/2024");

        // Window 7: only sessions=9 -> formula evaluates to NULL for all rows
        assertThat(executeSimple(simpleWidget("FN-SUM", indFormulaNetes, TableColumnsEnum.SUM, null, FORMULA_NULL_START, FORMULA_NULL_END), null).getValor())
                .isEqualTo("0");
        assertThat(executeSimple(simpleWidget("FN-MAX", indFormulaNetes, TableColumnsEnum.MAX, null, FORMULA_NULL_START, FORMULA_NULL_END), null).getValor())
                .isNull();

        // Empty-terms formula falls back cleanly to JSON lookup
        assertThat(executeSimple(simpleWidget("FB-SUM", indFormulaBuida, TableColumnsEnum.SUM, null, FORMULA_START, FORMULA_END), null).getValor())
                .isEqualTo("0");
        assertThat(executeSimple(simpleWidget("FB-MAX", indFormulaBuida, TableColumnsEnum.MAX, null, FORMULA_START, FORMULA_END), null).getValor())
                .isNull();
    }

    @Test
    void simple_dimensionEscapingAndOver1000ValuesChunking() {
        assertThat(executeSimple(simpleWidget("D-QUOTE", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END),
                filtreDimension(DIM_DEPARTAMENT, Collections.singletonList("O'Higgins"))).getValor())
                .isEqualTo("100");
        assertThat(executeSimple(simpleWidget("D-ACC", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END),
                filtreDimension(DIM_DEPARTAMENT, Collections.singletonList("Educació"))).getValor())
                .isEqualTo("15");

        List<String> bigList = new ArrayList<>();
        bigList.add("O'Higgins");
        IntStream.range(0, 1049).forEach(i -> bigList.add("dummy_dept_" + i));
        assertThat(executeSimple(simpleWidget("D-1050", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END),
                filtreDimension(DIM_DEPARTAMENT, bigList)).getValor())
                .isEqualTo("100");

        when(dashboardSeguretatHelper.resoldre(ENTORN_APP_ID)).thenReturn(
                SeguretatDadesResultat.builder()
                        .exempt(false)
                        .filtreSql(SeguretatFiltreSql.builder()
                                .dimensioEntitatCodi(DIM_DEPARTAMENT)
                                .valorsEntitatPermesos(bigList)
                                .build())
                        .build());
        assertThat(executeSimple(simpleWidget("S-1050", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END), null).getValor())
                .isEqualTo("100");
    }

    @Test
    void simple_sensePermisos_returnsSenseAccesDadesTrue() {
        when(dashboardSeguretatHelper.resoldre(ENTORN_APP_ID))
                .thenReturn(SeguretatDadesResultat.builder().sensePermisos(true).build());
        InformeWidgetItem result = execute(simpleWidget("NO-PERM", indVisites, TableColumnsEnum.SUM, null, MAIN_START, MAIN_END));
        assertThat(result.isSenseAccesDades()).isTrue();
        assertThat(result.isError()).isFalse();
        assertThat(result.getTipus()).isEqualTo(WidgetTipus.SIMPLE);
    }

    // =========================================================================
    // PART A.2 — CHART WIDGETS
    // =========================================================================

    @Test
    void grafic_unIndicador_temporalGroupingsAndCrossMonthWeek() {
        // SETMANA across Jan 30 (8) and Feb 2 (12): must merge into one week bucket "2024/05" = 20.0
        EstadisticaGraficWidgetEntity week = graficWidget("G-WEEK", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.SETMANA, CROSS_MONTH_WEEK_START, CROSS_MONTH_WEEK_END);
        week.getIndicadorsInfo().add(indTaula(week, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        InformeWidgetGraficItem weekItem = executeGrafic(week, null);
        assertThat(weekItem.getDades()).hasSize(1);
        assertThat(weekItem.getDades().get(0).get("agrupacio")).isEqualTo("2024/05");
        assertThat(asDouble(weekItem.getDades().get(0).get(IND_VISITES))).isCloseTo(20.0, within(0.01));

        // DIA missing-day behavior: SUM zero-fills, MAX keeps null
        LocalDate dStart = LocalDate.of(2024, 1, 8);
        LocalDate dEnd = LocalDate.of(2024, 1, 12);
        EstadisticaGraficWidgetEntity daySum = graficWidget("G-DAY-SUM", TipusGraficEnum.LINE_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.DIA, dStart, dEnd);
        daySum.getIndicadorsInfo().add(indTaula(daySum, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        InformeWidgetGraficItem daySumItem = executeGrafic(daySum, null);
        assertThat(daySumItem.getDades()).hasSize(5);
        assertThat(asDouble(daySumItem.getDades().get(1).get(IND_VISITES))).isCloseTo(0.0, within(0.01));
        assertThat(asDouble(daySumItem.getDades().get(2).get(IND_VISITES))).isCloseTo(114.0, within(0.01));

        EstadisticaGraficWidgetEntity dayMax = graficWidget("G-DAY-MAX", TipusGraficEnum.SPARK_LINE_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.DIA, dStart, dEnd);
        dayMax.getIndicadorsInfo().add(indTaula(dayMax, indVisites, TableColumnsEnum.MAX, null, "Visites", null));
        InformeWidgetGraficItem dayMaxItem = executeGrafic(dayMax, null);
        assertThat(dayMaxItem.getDades()).hasSize(5);
        assertThat(dayMaxItem.getDades().get(1).get(IND_VISITES)).isNull();
        assertThat(asDouble(dayMaxItem.getDades().get(2).get(IND_VISITES))).isCloseTo(114.0, within(0.01));

        // MES
        EstadisticaGraficWidgetEntity month = graficWidget("G-MES", TipusGraficEnum.LINE_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        month.getIndicadorsInfo().add(indTaula(month, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        Map<String, Double> byMonth = seriesToMap(executeGrafic(month, null), IND_VISITES);
        assertThat(byMonth).containsEntry("2024/01", 142.0)
                .containsEntry("2024/02", 17.0)
                .containsEntry("2024/03", 15.0)
                .containsEntry("2024/04", 7.0);

        // TRIMESTRE
        EstadisticaGraficWidgetEntity quarter = graficWidget("G-TRIM", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.TRIMESTRE, MAIN_START, MAIN_END);
        quarter.getIndicadorsInfo().add(indTaula(quarter, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        Map<String, Double> byQuarter = seriesToMap(executeGrafic(quarter, null), IND_VISITES);
        assertThat(byQuarter).containsEntry("2024/1", 174.0).containsEntry("2024/2", 7.0);

        // ANY
        EstadisticaGraficWidgetEntity year = graficWidget("G-ANY", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.ANY, MAIN_START, YEAR_2025_END);
        year.getIndicadorsInfo().add(indTaula(year, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        Map<String, Double> byYear = seriesToMap(executeGrafic(year, null), IND_VISITES);
        assertThat(byYear.get("2024")).isCloseTo(303.5, within(0.01));
        assertThat(byYear.get("2025")).isCloseTo(50.0, within(0.01));
    }

    @Test
    void grafic_unIndicador_unitatLowerAndHigherThanTempsAgrupacio() {
        // unitat (DIA) < temps (MES)
        EstadisticaGraficWidgetEntity maxDiaMes = graficWidget("G-MAX-DM", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        maxDiaMes.getIndicadorsInfo().add(indTaula(maxDiaMes, indVisites, TableColumnsEnum.MAX, PeriodeUnitat.DIA, "Visites", null));
        Map<String, Double> byMonth = seriesToMap(executeGrafic(maxDiaMes, null), IND_VISITES);
        assertThat(byMonth).containsEntry("2024/01", 114.0)
                .containsEntry("2024/02", 12.0)
                .containsEntry("2024/03", 15.0)
                .containsEntry("2024/04", 7.0);

        // AVERAGE(DIA) grouped by MES uses active days only (consistent with Simple/Table/Pie/Gauge):
        // 2024-01-08..2024-01-12 has active days 01-08 (visites=0) and 01-10 (visites=114) -> (0 + 114) / 2 = 57.0
        LocalDate avgStart = LocalDate.of(2024, 1, 8);
        LocalDate avgEnd = LocalDate.of(2024, 1, 12);
        EstadisticaGraficWidgetEntity avgDiaMes = graficWidget("G-AVG-DM", TipusGraficEnum.LINE_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.MES, avgStart, avgEnd);
        avgDiaMes.getIndicadorsInfo().add(indTaula(avgDiaMes, indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA, "Visites", null));
        double simpleAvg = Double.parseDouble(executeSimple(
                simpleWidget("S-AVG-DM", indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA, avgStart, avgEnd), null).getValor());
        assertThat(simpleAvg).isCloseTo(57.0, within(0.01));
        assertThat(asDouble(executeGrafic(avgDiaMes, null).getDades().get(0).get(IND_VISITES)))
                .isCloseTo(simpleAvg, within(0.01));

        // unitat (MES) > temps (DIA) for MAX/MIN/AVERAGE clamps unitat to DIA while preserving null semantics on empty days
        for (TableColumnsEnum ag : Arrays.asList(TableColumnsEnum.MAX, TableColumnsEnum.MIN, TableColumnsEnum.AVERAGE)) {
            EstadisticaGraficWidgetEntity clamped = graficWidget("G-CLAMP-" + ag, TipusGraficEnum.BAR_CHART,
                    TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.DIA, LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 10));
            clamped.getIndicadorsInfo().add(indTaula(clamped, indVisites, ag, PeriodeUnitat.MES, "Visites", null));
            InformeWidgetGraficItem item = executeGrafic(clamped, null);
            assertThat(item.getDades()).hasSize(3);
            assertThat(asDouble(item.getDades().get(0).get(IND_VISITES))).isCloseTo(0.0, within(0.01));
            assertThat(item.getDades().get(1).get(IND_VISITES)).isNull();
            assertThat(asDouble(item.getDades().get(2).get(IND_VISITES))).isCloseTo(114.0, within(0.01));
        }
    }

    @Test
    void grafic_unIndicadorAmbDescomposicio_temporalNoNullPhantomAndEscaping() {
        for (TableColumnsEnum ag : Arrays.asList(TableColumnsEnum.SUM, TableColumnsEnum.AVERAGE, TableColumnsEnum.MAX,
                TableColumnsEnum.MIN, TableColumnsEnum.INITIAL, TableColumnsEnum.FINAL, TableColumnsEnum.DIFFERENCE)) {
            EstadisticaGraficWidgetEntity g = graficWidget("GD-" + ag, TipusGraficEnum.BAR_CHART,
                    TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, PeriodeUnitat.MES, MAIN_START, MAIN_END);
            g.setDescomposicioDimensio(dimDepartament);
            g.setAgruparPerDimensioDescomposicio(false);
            g.getIndicadorsInfo().add(indTaula(g, indVisites, ag,
                    TableColumnsEnum.AVERAGE.equals(ag) ? PeriodeUnitat.DIA : null, "Visites", null));

            InformeWidgetGraficItem item = executeGrafic(g, null);
            assertThat(item.getDades()).isNotEmpty();
            for (Map<String, Object> row : item.getDades()) {
                assertThat(row.keySet()).doesNotContain(null, "null");
            }
            if (TableColumnsEnum.SUM.equals(ag)) {
                Map<String, Object> jan = item.getDades().stream()
                        .filter(r -> "2024/01".equals(r.get("agrupacio")))
                        .findFirst().orElseThrow();
                assertThat(asDouble(jan.get("O'Higgins"))).isCloseTo(100.0, within(0.01));
                Map<String, Object> mar = item.getDades().stream()
                        .filter(r -> "2024/03".equals(r.get("agrupacio")))
                        .findFirst().orElseThrow();
                assertThat(asDouble(mar.get("Educació"))).isCloseTo(15.0, within(0.01));
                // SUM omple amb 0.0 les categories inactives d'un període (no null) per mantenir continuïtat
                assertThat(asDouble(mar.get("O'Higgins"))).isCloseTo(0.0, within(0.01));
            } else if (TableColumnsEnum.MAX.equals(ag)) {
                Map<String, Object> mar = item.getDades().stream()
                        .filter(r -> "2024/03".equals(r.get("agrupacio")))
                        .findFirst().orElseThrow();
                assertThat(mar).doesNotContainKey("O'Higgins");
            }
        }
    }

    @Test
    void grafic_unIndicadorAmbDescomposicio_wholePeriodAndPieNegativeOmission() {
        // PIE_CHART omits negative slice IT (-5) and keeps RRHH (20) & Educació (10)
        EstadisticaGraficWidgetEntity pie = graficWidget("GD-PIE", TipusGraficEnum.PIE_CHART,
                TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, null, MIXED_NEG_START, MIXED_NEG_END);
        pie.setDescomposicioDimensio(dimDepartament);
        pie.getIndicadorsInfo().add(indTaula(pie, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        Map<String, Double> slices = pieToMap(executeGrafic(pie, null));
        assertThat(slices).containsEntry("RRHH", 20.0)
                .containsEntry("Educació", 10.0)
                .doesNotContainKey("IT");

        // Whole-period non-additive aggregations with agruparPerDimensioDescomposicio = true
        for (TableColumnsEnum ag : Arrays.asList(TableColumnsEnum.AVERAGE, TableColumnsEnum.MAX,
                TableColumnsEnum.MIN, TableColumnsEnum.DIFFERENCE, TableColumnsEnum.FIRST_SEEN, TableColumnsEnum.LAST_SEEN)) {
            EstadisticaGraficWidgetEntity bar = graficWidget("GD-WP-" + ag, TipusGraficEnum.BAR_CHART,
                    TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, null, MAIN_START, MAIN_END);
            bar.setDescomposicioDimensio(dimDepartament);
            bar.setAgruparPerDimensioDescomposicio(true);
            bar.getIndicadorsInfo().add(indTaula(bar, indVisites, ag,
                    TableColumnsEnum.AVERAGE.equals(ag) ? PeriodeUnitat.DIA : null, "Visites", null));

            InformeWidgetGraficItem item = executeGrafic(bar, null);
            assertThat(item.getDades()).isNotEmpty();
            // Map.of NPE guard check: null tempsAgrupacio is handled
            assertThat(item.getLabels()).isNotEmpty();
        }
    }

    @Test
    void grafic_varisIndicadors_unionAllDuplicateAliasAndOrderPreservation() {
        // 3-branch UNION ALL mixing SUM(null), MAX(MES), FINAL(null)
        EstadisticaGraficWidgetEntity union = graficWidget("GV-UNION", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        union.getIndicadorsInfo().add(indTaula(union, indVisites, TableColumnsEnum.SUM, null, "Sum visites", null));
        union.getIndicadorsInfo().add(indTaula(union, indRebutjats, TableColumnsEnum.MAX, PeriodeUnitat.MES, "Max rebutjats mes", null));
        union.getIndicadorsInfo().add(indTaula(union, indSessions, TableColumnsEnum.FINAL, null, "Final sessions", null));
        InformeWidgetGraficItem unionItem = executeGrafic(union, null);
        assertThat(unionItem.getDades()).hasSize(4);
        Map<String, Object> jan = unionItem.getDades().get(0);
        assertThat(jan.get("agrupacio")).isEqualTo("2024/01");
        assertThat(asDouble(jan.get("col1"))).isCloseTo(142.0, within(0.01));
        assertThat(asDouble(jan.get("col2"))).isCloseTo(17.0, within(0.01));
        assertThat(asDouble(jan.get("col3"))).isCloseTo(1.0, within(0.01));

        // Duplicate alias collision: MAX(null) vs MAX(DIA) on same indicator
        EstadisticaGraficWidgetEntity dup = graficWidget("GV-DUP", TipusGraficEnum.LINE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        dup.getIndicadorsInfo().add(indTaula(dup, indVisites, TableColumnsEnum.MAX, null, "Max null", null));
        dup.getIndicadorsInfo().add(indTaula(dup, indVisites, TableColumnsEnum.MAX, PeriodeUnitat.DIA, "Max dia", null));
        InformeWidgetGraficItem dupItem = executeGrafic(dup, null);
        assertThat(dupItem.getDades()).hasSize(4);
        assertThat(asDouble(dupItem.getDades().get(0).get("col1"))).isCloseTo(114.0, within(0.01));
        assertThat(asDouble(dupItem.getDades().get(0).get("col2"))).isCloseTo(114.0, within(0.01));

        // [PERCENTAGE, SUM] order preservation (col1 = pct, col2 = sum)
        EstadisticaGraficWidgetEntity pctOrder = graficWidget("GV-PCT", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        pctOrder.getIndicadorsInfo().add(indTaula(pctOrder, indVisites, TableColumnsEnum.PERCENTAGE, null, "Pct", null));
        pctOrder.getIndicadorsInfo().add(indTaula(pctOrder, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        InformeWidgetGraficItem pctItem = executeGrafic(pctOrder, null);
        Map<String, Object> pctJan = pctItem.getDades().get(0);
        assertThat(asDouble(pctJan.get("col1"))).isCloseTo(142.0 / 181.0 * 100.0, within(0.1));
        assertThat(asDouble(pctJan.get("col2"))).isCloseTo(142.0, within(0.01));
    }

    @Test
    void grafic_varisIndicadors_pieWholePeriodAndGaugeRouting() {
        // PIE_CHART with 1 indicator slices by indicator (not time)
        EstadisticaGraficWidgetEntity pieOne = graficWidget("GV-PIE1", TipusGraficEnum.PIE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        pieOne.getIndicadorsInfo().add(indTaula(pieOne, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        Map<String, Double> oneSlices = pieToMap(executeGrafic(pieOne, null));
        assertThat(oneSlices).hasSize(1);
        assertThat(oneSlices.get("col1")).isCloseTo(181.0, within(0.01));

        // PIE_CHART with 1-row DIFFERENCE preserves 0.0 cleanly (no crash / null)
        EstadisticaGraficWidgetEntity pieDiff1 = graficWidget("GV-PIED1", TipusGraficEnum.PIE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, SINGLE_ROW_START, SINGLE_ROW_END);
        pieDiff1.getIndicadorsInfo().add(indTaula(pieDiff1, indVisites, TableColumnsEnum.DIFFERENCE, null, "Diff", null));
        Map<String, Double> diffSlices = pieToMap(executeGrafic(pieDiff1, null));
        assertThat(diffSlices.get("col1")).isCloseTo(0.0, within(0.01));

        // PIE_CHART cross-indicator PERCENTAGE normalizes slices to sum to 100%
        EstadisticaGraficWidgetEntity piePct = graficWidget("GV-PIEPCT", TipusGraficEnum.PIE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.MES, MAIN_START, MAIN_END);
        piePct.getIndicadorsInfo().add(indTaula(piePct, indVisites, TableColumnsEnum.PERCENTAGE, null, "Visites %", null));
        piePct.getIndicadorsInfo().add(indTaula(piePct, indRebutjats, TableColumnsEnum.PERCENTAGE, null, "Rebutjats %", null));
        Map<String, Double> pctSlices = pieToMap(executeGrafic(piePct, null));
        assertThat(pctSlices.get("col1")).isCloseTo(181.0 / 204.0 * 100.0, within(0.1));
        assertThat(pctSlices.get("col2")).isCloseTo(23.0 / 204.0 * 100.0, within(0.1));

        // Empty range for PIE_CHART + VARIS_INDICADORS returns [] (not all-zero slices)
        EstadisticaGraficWidgetEntity pieEmpty = graficWidget("GV-PIE-EMPTY", TipusGraficEnum.PIE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, null, LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10));
        pieEmpty.getIndicadorsInfo().add(indTaula(pieEmpty, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        pieEmpty.getIndicadorsInfo().add(indTaula(pieEmpty, indRebutjats, TableColumnsEnum.SUM, null, "Rebutjats", null));
        assertThat(executeGrafic(pieEmpty, null).getDades()).isEmpty();

        // GAUGE_CHART + VARIS_INDICADORS routing
        EstadisticaGraficWidgetEntity gaugeVar = graficWidget("GV-GAUGE", TipusGraficEnum.GAUGE_CHART,
                TipusGraficDataEnum.VARIS_INDICADORS, PeriodeUnitat.ANY, SINGLE_ROW_START, SINGLE_ROW_END);
        gaugeVar.getIndicadorsInfo().add(indTaula(gaugeVar, indVisites, TableColumnsEnum.SUM, null, "Visites", null));
        gaugeVar.getIndicadorsInfo().add(indTaula(gaugeVar, indRebutjats, TableColumnsEnum.SUM, null, "Rebutjats", null));
        InformeWidgetGraficItem gaugeItem = executeGrafic(gaugeVar, null);
        assertThat(gaugeItem.getDades()).hasSize(1);
        assertThat(asDouble(gaugeItem.getDades().get(0).get("value"))).isCloseTo(18.0, within(0.01));
    }

    @Test
    void grafic_dosIndicadors_roleOrderIndependenceAndDropsNullValueRows() {
        for (boolean maximFirst : Arrays.asList(false, true)) {
            EstadisticaGraficWidgetEntity gauge = graficWidget("G2-" + maximFirst, TipusGraficEnum.GAUGE_CHART,
                    TipusGraficDataEnum.DOS_INDICADORS, PeriodeUnitat.DIA,
                    LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 12));
            IndicadorTaulaEntity valor = indTaula(gauge, indVisites, TableColumnsEnum.MAX, null, "Valor", IndicadorRolEnum.VALOR);
            IndicadorTaulaEntity maxim = indTaula(gauge, indRebutjats, TableColumnsEnum.SUM, null, "Maxim", IndicadorRolEnum.MAXIM);
            if (maximFirst) {
                gauge.getIndicadorsInfo().add(maxim);
                gauge.getIndicadorsInfo().add(valor);
            } else {
                gauge.getIndicadorsInfo().add(valor);
                gauge.getIndicadorsInfo().add(maxim);
            }
            InformeWidgetGraficItem item = executeGrafic(gauge, null);
            // Whole-period aggregation over 2024-01-08..2024-01-12: MAX(visites)=114, SUM(rebutjats)=12
            assertThat(item.getDades()).hasSize(1);
            assertThat(asDouble(item.getDades().get(0).get("value"))).isCloseTo(114.0, within(0.01));
            assertThat(asDouble(item.getDades().get(0).get("max"))).isCloseTo(12.0, within(0.01));
        }

        // Empty range (2010-01-01..2010-01-10): SUM+SUM must return [] instead of [{value: 0.0, max: 0.0}]
        EstadisticaGraficWidgetEntity emptyDos = graficWidget("G2-EMPTY", TipusGraficEnum.GAUGE_CHART,
                TipusGraficDataEnum.DOS_INDICADORS, PeriodeUnitat.MES,
                LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10));
        emptyDos.getIndicadorsInfo().add(indTaula(emptyDos, indVisites, TableColumnsEnum.SUM, null, "Valor", IndicadorRolEnum.VALOR));
        emptyDos.getIndicadorsInfo().add(indTaula(emptyDos, indRebutjats, TableColumnsEnum.SUM, null, "Maxim", IndicadorRolEnum.MAXIM));
        assertThat(executeGrafic(emptyDos, null).getDades()).isEmpty();

        // Empty range with mixed aggregations (MAX+SUM) must also return []
        EstadisticaGraficWidgetEntity emptyDosMixed = graficWidget("G2-EMPTY-MIXED", TipusGraficEnum.GAUGE_CHART,
                TipusGraficDataEnum.DOS_INDICADORS, PeriodeUnitat.MES,
                LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10));
        emptyDosMixed.getIndicadorsInfo().add(indTaula(emptyDosMixed, indVisites, TableColumnsEnum.MAX, null, "Valor", IndicadorRolEnum.VALOR));
        emptyDosMixed.getIndicadorsInfo().add(indTaula(emptyDosMixed, indRebutjats, TableColumnsEnum.SUM, null, "Maxim", IndicadorRolEnum.MAXIM));
        assertThat(executeGrafic(emptyDosMixed, null).getDades()).isEmpty();

        // Empty range for UN_INDICADOR GAUGE_CHART must also return []
        EstadisticaGraficWidgetEntity emptyUn = graficWidget("G1-EMPTY", TipusGraficEnum.GAUGE_CHART,
                TipusGraficDataEnum.UN_INDICADOR, PeriodeUnitat.MES,
                LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10));
        emptyUn.getIndicadorsInfo().add(indTaula(emptyUn, indVisites, TableColumnsEnum.SUM, null, "Valor", null));
        assertThat(executeGrafic(emptyUn, null).getDades()).isEmpty();

        // Real zero fact day (2024-01-08..2024-01-08): SUM+SUM must preserve [{value: 0.0, max: 0.0}]
        EstadisticaGraficWidgetEntity zeroDos = graficWidget("G2-ZERO", TipusGraficEnum.GAUGE_CHART,
                TipusGraficDataEnum.DOS_INDICADORS, PeriodeUnitat.DIA,
                LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 8));
        zeroDos.getIndicadorsInfo().add(indTaula(zeroDos, indVisites, TableColumnsEnum.SUM, null, "Valor", IndicadorRolEnum.VALOR));
        zeroDos.getIndicadorsInfo().add(indTaula(zeroDos, indRebutjats, TableColumnsEnum.SUM, null, "Maxim", IndicadorRolEnum.MAXIM));
        InformeWidgetGraficItem zeroItem = executeGrafic(zeroDos, null);
        assertThat(zeroItem.getDades()).hasSize(1);
        assertThat(asDouble(zeroItem.getDades().get(0).get("value"))).isCloseTo(0.0, within(0.01));
        assertThat(asDouble(zeroItem.getDades().get(0).get("max"))).isCloseTo(0.0, within(0.01));
    }

    @Test
    void grafic_nullTitleAndNullTempsAgrupacio_doesNotThrowMapOfNpe() {
        EstadisticaGraficWidgetEntity g = graficWidget("G-NULL", TipusGraficEnum.BAR_CHART,
                TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, null, MAIN_START, MAIN_END);
        g.setDescomposicioDimensio(dimDepartament);
        g.setAgruparPerDimensioDescomposicio(true);
        g.getIndicadorsInfo().add(indTaula(g, indVisites, TableColumnsEnum.SUM, null, null, null));

        InformeWidgetGraficItem item = executeGrafic(g, null);
        assertThat(item.getLabels()).hasSize(2);
        assertThat(item.getLabels().get(1).get("label")).isEqualTo("");
    }

    // =========================================================================
    // PART A.3 — TABLE WIDGETS
    // =========================================================================

    @Test
    void taula_multiBranchUnionAll_mixingNumericAndDateNullsAndDuplicateAliases() {
        EstadisticaTaulaWidgetEntity t = taulaWidget("T-ALL", dimDepartament, "Dept", MAIN_START, MAIN_END);
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.PERCENTAGE, null, "Pct", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.MES, "AvgMes", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.MAX, PeriodeUnitat.DIA, "MaxDia", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.MAX, null, "MaxNull", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.MIN, null, "Min", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.INITIAL, null, "Init", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.FINAL, null, "Fin", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.DIFFERENCE, null, "Diff", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.FIRST_SEEN, null, "First", null));
        t.getColumnes().add(indTaula(t, indVisites, TableColumnsEnum.LAST_SEEN, null, "Last", null));

        InformeWidgetTaulaItem item = executeTaula(t, null);
        assertThat(item.getColumnes()).hasSize(12);
        Map<String, String> rrhh = findRow(item, "RRHH");
        assertThat(rrhh.get("col1")).isEqualTo("30");
        assertThat(rrhh.get("col4")).isEqualTo("20");
        assertThat(rrhh.get("col5")).isEqualTo("20");
        assertThat(rrhh.get("col6")).isEqualTo("0");
        assertThat(rrhh.get("col7")).isEqualTo("0");
        assertThat(rrhh.get("col8")).isEqualTo("20");
        assertThat(rrhh.get("col9")).isEqualTo("20");
        assertThat(rrhh.get("col10")).isEqualTo("08/01/2024");
        assertThat(rrhh.get("col11")).isEqualTo("20/01/2024");

        double pctSum = item.getFiles().stream()
                .mapToDouble(r -> parseDoubleOrZero(r.get("col2")))
                .sum();
        assertThat(pctSum).isCloseTo(100.0, within(0.2));
    }

    @Test
    void taula_percentageBeforeSumAndCancellingTotalZero() {
        EstadisticaTaulaWidgetEntity order = taulaWidget("T-PCT-ORD", dimDepartament, "Dept", MAIN_START, MAIN_END);
        order.getColumnes().add(indTaula(order, indVisites, TableColumnsEnum.PERCENTAGE, null, "Pct", null));
        order.getColumnes().add(indTaula(order, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        Map<String, String> oHiggins = findRow(executeTaula(order, null), "O'Higgins");
        assertThat(parseDoubleOrZero(oHiggins.get("col1"))).isCloseTo(100.0 / 181.0 * 100.0, within(0.1));
        assertThat(oHiggins.get("col2")).isEqualTo("100");

        // Cancelling +50 / -50 (total == 0): standalone PERCENTAGE and [PERCENTAGE, SUM]
        EstadisticaTaulaWidgetEntity cancelStandalone = taulaWidget("T-C1", dimDepartament, "Dept", CANCEL_START, CANCEL_END);
        cancelStandalone.getColumnes().add(indTaula(cancelStandalone, indVisites, TableColumnsEnum.PERCENTAGE, null, "Pct", null));
        for (Map<String, String> row : executeTaula(cancelStandalone, null).getFiles()) {
            assertThat(row.get("col1")).isEqualTo("0");
        }

        EstadisticaTaulaWidgetEntity cancelDep = taulaWidget("T-C2", dimDepartament, "Dept", CANCEL_START, CANCEL_END);
        cancelDep.getColumnes().add(indTaula(cancelDep, indVisites, TableColumnsEnum.PERCENTAGE, null, "Pct", null));
        cancelDep.getColumnes().add(indTaula(cancelDep, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        for (Map<String, String> row : executeTaula(cancelDep, null).getFiles()) {
            assertThat(row.get("col1")).isEqualTo("0");
        }
    }

    @Test
    void taula_amagarFilesZero_preservesDateRowsEvenWhenDifferenceIsZero() {
        EstadisticaTaulaWidgetEntity withDate = taulaWidget("T-ZERO-DATE", dimDepartament, "Dept", MAIN_START, MAIN_END);
        withDate.setAmagarFilesZero(true);
        withDate.getColumnes().add(indTaula(withDate, indVisites, TableColumnsEnum.FIRST_SEEN, null, "First", null));
        withDate.getColumnes().add(indTaula(withDate, indVisites, TableColumnsEnum.DIFFERENCE, null, "Diff", null));
        List<Map<String, String>> rowsWithDate = executeTaula(withDate, null).getFiles();
        assertThat(rowsWithDate.stream().anyMatch(r -> "O'Higgins".equals(r.get("agrupacio")))).isTrue();
        assertThat(rowsWithDate.stream().anyMatch(r -> "Educació".equals(r.get("agrupacio")))).isTrue();

        EstadisticaTaulaWidgetEntity diffOnly = taulaWidget("T-ZERO-DIFF", dimDepartament, "Dept", MAIN_START, MAIN_END);
        diffOnly.setAmagarFilesZero(true);
        diffOnly.getColumnes().add(indTaula(diffOnly, indVisites, TableColumnsEnum.DIFFERENCE, null, "Diff", null));
        List<Map<String, String>> rowsDiffOnly = executeTaula(diffOnly, null).getFiles();
        assertThat(rowsDiffOnly.stream().map(r -> r.get("agrupacio")).collect(Collectors.toList()))
                .containsExactlyInAnyOrder("RRHH", "IT");
    }

    @Test
    void taula_sortingNumericChronologicalLimitAndOutOfBoundsGuard() {
        // Numeric DESC + limit 3
        EstadisticaTaulaWidgetEntity numSort = taulaWidget("T-NS", dimDepartament, "Dept", MAIN_START, MAIN_END);
        numSort.getColumnes().add(indTaula(numSort, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        numSort.setColumnaOrdenacio(0);
        numSort.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        numSort.setLimitResultats(3);
        List<Map<String, String>> top3 = executeTaula(numSort, null).getFiles();
        assertThat(top3).hasSize(3);
        assertThat(top3.get(0).get("agrupacio")).isEqualTo("O'Higgins");
        assertThat(top3.get(1).get("agrupacio")).isEqualTo("RRHH");
        assertThat(top3.get(2).get("agrupacio")).isEqualTo("Educació");

        // Chronological ASC on FIRST_SEEN (differs from alphabetical dd/MM/yyyy!)
        EstadisticaTaulaWidgetEntity dateSort = taulaWidget("T-DS", dimDepartament, "Dept", MAIN_START, MAIN_END);
        dateSort.getColumnes().add(indTaula(dateSort, indVisites, TableColumnsEnum.FIRST_SEEN, null, "First", null));
        dateSort.setColumnaOrdenacio(0);
        dateSort.setDireccioOrdenacio(OrdreDireccioEnum.ASC);
        List<String> dates = executeTaula(dateSort, null).getFiles().stream()
                .map(r -> r.get("col1"))
                .collect(Collectors.toList());
        assertThat(dates.get(0)).isEqualTo("08/01/2024");
        assertThat(dates.get(dates.size() - 1)).isEqualTo("12/03/2024");
        for (int i = 1; i < dates.size(); i++) {
            assertThat(LocalDate.parse(dates.get(i), DMY))
                    .isAfterOrEqualTo(LocalDate.parse(dates.get(i - 1), DMY));
        }

        // Out-of-bounds columnaOrdenacio guard
        EstadisticaTaulaWidgetEntity oob = taulaWidget("T-OOB", dimDepartament, "Dept", MAIN_START, MAIN_END);
        oob.getColumnes().add(indTaula(oob, indVisites, TableColumnsEnum.SUM, null, "Sum", null));
        oob.setColumnaOrdenacio(99);
        assertThat(executeTaula(oob, null).getFiles()).isNotEmpty();
    }

    @Test
    void taula_formulaIndicatorColumn() {
        EstadisticaTaulaWidgetEntity t = taulaWidget("T-FORM", dimDepartament, "Dept", MAIN_START, MAIN_END);
        t.getColumnes().add(indTaula(t, indFormulaNetes, TableColumnsEnum.SUM, null, "Netes", null));
        InformeWidgetTaulaItem item = executeTaula(t, null);
        // RRHH: (0-0) + (10-2) + (20-5) = 23; O'Higgins: 100-10 = 90; IT: (5-1) + (7-2) = 9; Educació: 15-3 = 12
        assertThat(findRow(item, "RRHH").get("col1")).isEqualTo("23");
        assertThat(findRow(item, "O'Higgins").get("col1")).isEqualTo("90");
        assertThat(findRow(item, "IT").get("col1")).isEqualTo("9");
        assertThat(findRow(item, "Educació").get("col1")).isEqualTo("12");
    }

    // =========================================================================
    // PART B — PARAMETERIZED MATRIX, INVARIANTS & VALIDATOR ALIGNMENT
    // =========================================================================

    @ParameterizedTest
    @MethodSource("simpleMatrix")
    void matrix_simple_invariantsAndValidatorAlignment(TableColumnsEnum ag, PeriodeUnitat unitat) {
        EstadisticaSimpleWidgetEntity w = simpleWidget("M-S-" + ag, indVisites, ag, unitat, MAIN_START, MAIN_END);
        assertThat(simpleValidator.isValid(toSimpleWidgetModel(w), deepMockContext())).isTrue();

        InformeWidgetSimpleItem item = executeSimple(w, null);
        assertNoBadString(item.getValor());
        assertTenantIsolated(item.getValor());
    }

    static Stream<Arguments> simpleMatrix() {
        return Stream.of(
                Arguments.of(TableColumnsEnum.SUM, null),
                Arguments.of(TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA),
                Arguments.of(TableColumnsEnum.AVERAGE, PeriodeUnitat.MES),
                Arguments.of(TableColumnsEnum.MAX, null),
                Arguments.of(TableColumnsEnum.MIN, null),
                Arguments.of(TableColumnsEnum.INITIAL, null),
                Arguments.of(TableColumnsEnum.FINAL, null),
                Arguments.of(TableColumnsEnum.DIFFERENCE, null),
                Arguments.of(TableColumnsEnum.FIRST_SEEN, null),
                Arguments.of(TableColumnsEnum.LAST_SEEN, null));
    }

    @ParameterizedTest
    @MethodSource("graficMatrix")
    void matrix_grafic_invariantsAndValidatorAlignment(TipusGraficEnum tipus, TipusGraficDataEnum dades,
                                                       TableColumnsEnum ag, PeriodeUnitat unitat,
                                                       PeriodeUnitat tempsAgrupacio) {
        EstadisticaGraficWidgetEntity w = graficWidget("M-G-" + tipus + "-" + dades + "-" + ag,
                tipus, dades, tempsAgrupacio, MAIN_START, MAIN_END);
        if (TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(dades)) {
            w.setDescomposicioDimensio(dimDepartament);
            w.setAgruparPerDimensioDescomposicio(TipusGraficEnum.PIE_CHART.equals(tipus));
        }
        if (TipusGraficDataEnum.DOS_INDICADORS.equals(dades)) {
            w.getIndicadorsInfo().add(indTaula(w, indVisites, ag, unitat, "Valor", IndicadorRolEnum.VALOR));
            w.getIndicadorsInfo().add(indTaula(w, indRebutjats, TableColumnsEnum.SUM, null, "Maxim", IndicadorRolEnum.MAXIM));
        } else if (TipusGraficDataEnum.VARIS_INDICADORS.equals(dades)) {
            w.getIndicadorsInfo().add(indTaula(w, indVisites, ag, unitat, "Visites", null));
            w.getIndicadorsInfo().add(indTaula(w, indRebutjats, ag, unitat, "Rebutjats", null));
        } else {
            w.getIndicadorsInfo().add(indTaula(w, indVisites, ag, unitat, "Visites", null));
        }

        assertThat(graficValidator.isValid(toGraficWidgetModel(w), deepMockContext())).isTrue();

        InformeWidgetGraficItem item = executeGrafic(w, null);
        assertThat(item.getLabels()).isNotEmpty();
        for (Map<String, Object> row : item.getDades()) {
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                assertThat(entry.getKey()).isNotEqualTo("null");
                if (entry.getValue() != null) {
                    assertNoBadString(String.valueOf(entry.getValue()));
                    assertTenantIsolated(String.valueOf(entry.getValue()));
                }
            }
        }
    }

    static Stream<Arguments> graficMatrix() {
        return Stream.of(
                Arguments.of(TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR, TableColumnsEnum.SUM, null, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.LINE_CHART, TipusGraficDataEnum.UN_INDICADOR, TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.SPARK_LINE_CHART, TipusGraficDataEnum.UN_INDICADOR, TableColumnsEnum.MAX, PeriodeUnitat.DIA, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR, TableColumnsEnum.MIN, null, PeriodeUnitat.TRIMESTRE),
                Arguments.of(TipusGraficEnum.LINE_CHART, TipusGraficDataEnum.UN_INDICADOR, TableColumnsEnum.DIFFERENCE, null, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, TableColumnsEnum.SUM, null, null),
                Arguments.of(TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, TableColumnsEnum.MAX, null, null),
                Arguments.of(TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, TableColumnsEnum.SUM, null, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.VARIS_INDICADORS, TableColumnsEnum.SUM, null, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.VARIS_INDICADORS, TableColumnsEnum.PERCENTAGE, null, PeriodeUnitat.MES),
                Arguments.of(TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS, TableColumnsEnum.SUM, null, PeriodeUnitat.ANY),
                Arguments.of(TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS, TableColumnsEnum.MAX, null, PeriodeUnitat.MES));
    }

    @ParameterizedTest
    @MethodSource("taulaMatrix")
    void matrix_taula_invariantsAndValidatorAlignment(TableColumnsEnum ag, PeriodeUnitat unitat) {
        EstadisticaTaulaWidgetEntity w = taulaWidget("M-T-" + ag, dimDepartament, "Dept", MAIN_START, MAIN_END);
        w.getColumnes().add(indTaula(w, indVisites, ag, unitat, ag.name(), null));
        assertThat(taulaValidator.isValid(toTaulaWidgetModel(w), deepMockContext())).isTrue();

        InformeWidgetTaulaItem item = executeTaula(w, null);
        assertThat(item.getFiles()).isNotEmpty();
        for (Map<String, String> row : item.getFiles()) {
            String val = row.get("col1");
            assertNoBadString(val);
            assertTenantIsolated(val);
        }
    }

    static Stream<Arguments> taulaMatrix() {
        return Arrays.stream(TableColumnsEnum.values())
                .map(ag -> Arguments.of(ag, TableColumnsEnum.AVERAGE.equals(ag) ? PeriodeUnitat.DIA : null));
    }

    @Test
    void invariants_crossAggregationMathBounds() {
        double min = Double.parseDouble(executeSimple(simpleWidget("I-MIN", indVisites, TableColumnsEnum.MIN, null, MAIN_START, MAIN_END), null).getValor());
        double avg = Double.parseDouble(executeSimple(simpleWidget("I-AVG", indVisites, TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA, MAIN_START, MAIN_END), null).getValor());
        double max = Double.parseDouble(executeSimple(simpleWidget("I-MAX", indVisites, TableColumnsEnum.MAX, null, MAIN_START, MAIN_END), null).getValor());
        double initial = Double.parseDouble(executeSimple(simpleWidget("I-INIT", indVisites, TableColumnsEnum.INITIAL, null, MAIN_START, MAIN_END), null).getValor());
        double fin = Double.parseDouble(executeSimple(simpleWidget("I-FIN", indVisites, TableColumnsEnum.FINAL, null, MAIN_START, MAIN_END), null).getValor());
        double diff = Double.parseDouble(executeSimple(simpleWidget("I-DIFF", indVisites, TableColumnsEnum.DIFFERENCE, null, MAIN_START, MAIN_END), null).getValor());
        LocalDate first = LocalDate.parse(executeSimple(simpleWidget("I-FS", indVisites, TableColumnsEnum.FIRST_SEEN, null, MAIN_START, MAIN_END), null).getValor(), DMY);
        LocalDate last = LocalDate.parse(executeSimple(simpleWidget("I-LS", indVisites, TableColumnsEnum.LAST_SEEN, null, MAIN_START, MAIN_END), null).getValor(), DMY);

        assertThat(min).isLessThanOrEqualTo(avg);
        assertThat(avg).isLessThanOrEqualTo(max);
        assertThat(diff).isCloseTo(fin - initial, within(0.01));
        assertThat(first).isBeforeOrEqualTo(last);
    }

    // ---------------------------------------------------------------- local assertion helpers

    private static ConstraintValidatorContext deepMockContext() {
        return mock(ConstraintValidatorContext.class, Answers.RETURNS_DEEP_STUBS);
    }

    private static void assertNoBadString(String value) {
        if (value == null) {
            return;
        }
        assertThat(value).doesNotContain("NaN", "Infinity");
        assertThat(value).isNotEqualTo("-0");
    }

    private static void assertTenantIsolated(String value) {
        if (value == null) {
            return;
        }
        assertThat(value).doesNotContain("99999");
    }

    private static double asDouble(Object value) {
        return ((Number) value).doubleValue();
    }

    private static double parseDoubleOrZero(String value) {
        return value == null || value.isBlank() ? 0.0 : Double.parseDouble(value);
    }

    private static Map<String, Double> seriesToMap(InformeWidgetGraficItem item, String valueKey) {
        Map<String, Double> map = new HashMap<>();
        for (Map<String, Object> row : item.getDades()) {
            Object val = row.get(valueKey);
            map.put(String.valueOf(row.get("agrupacio")), val == null ? null : asDouble(val));
        }
        return map;
    }

    private static Map<String, Double> pieToMap(InformeWidgetGraficItem item) {
        Map<String, Double> map = new HashMap<>();
        for (Map<String, Object> row : item.getDades()) {
            map.put(String.valueOf(row.get("label")), asDouble(row.get("value")));
        }
        return map;
    }

    private static Map<String, String> findRow(InformeWidgetTaulaItem item, String agrupacio) {
        return item.getFiles().stream()
                .filter(r -> agrupacio.equals(r.get("agrupacio")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No s'ha trobat la fila '" + agrupacio + "' a " + item.getFiles()));
    }
}
