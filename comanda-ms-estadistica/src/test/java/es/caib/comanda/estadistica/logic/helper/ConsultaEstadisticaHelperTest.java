package es.caib.comanda.estadistica.logic.helper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import es.caib.comanda.client.model.Entorn;
import es.caib.comanda.client.model.EntornApp;
import es.caib.comanda.client.model.EntornRef;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisuals;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsGrafic;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsSimple;
import es.caib.comanda.estadistica.logic.intf.model.consulta.*;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Fet;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteGroupType;
import es.caib.comanda.estadistica.logic.intf.model.paleta.WidgetStyleScope;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.periode.PresetPeriode;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.*;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaEntity;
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
import es.caib.comanda.ms.logic.intf.exception.ReportGenerationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests per a ConsultaEstadisticaHelper")
class ConsultaEstadisticaHelperTest {

    @Mock private FetRepository fetRepository;
    @Mock private DashboardItemRepository dashboardItemRepository;
    @Mock private UnitatOrganitzativaRepository unitatOrganitzativaRepository;
    @Mock private DimensioRepository dimensioRepository;
    @Mock private IndicadorRepository indicadorRepository;
    @Mock private IndicadorFormulaTermeRepository indicadorFormulaTermeRepository;
    @Mock private AtributsVisualsHelper atributsVisualsHelper;
    @Mock private EstadisticaClientHelper estadisticaClientHelper;
    @Mock private DashboardStyleResolverHelper dashboardStyleResolverHelper;
    @Mock private DashboardSeguretatHelper dashboardSeguretatHelper;
    @Mock private OrganitzativaTreeHelper organitzativaTreeHelper;
    @Mock private es.caib.comanda.ms.logic.helper.AuthenticationHelper authenticationHelper;
    @Mock private es.caib.comanda.ms.logic.intf.util.I18nUtil i18nUtil;
    @Mock private org.springframework.context.ApplicationContext applicationContext;

    @InjectMocks
    private ConsultaEstadisticaHelper consultaEstadisticaHelper;

    private ObjectMapper objectMapper;
    private List<FetEntity> fetEntities;
    private List<TempsEntity> tempsEntities;

    @BeforeEach
    void setUp() throws IOException {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        try {
            fetEntities = objectMapper.readValue(
                new ClassPathResource("es/caib/comanda/estadistica/logic/helper/fets.json").getInputStream(),
                new TypeReference<List<FetEntity>>() {});
            tempsEntities = objectMapper.readValue(
                new ClassPathResource("es/caib/comanda/estadistica/logic/helper/temps.json").getInputStream(),
                new TypeReference<List<TempsEntity>>() {});

            for (FetEntity fet : fetEntities) {
                Long tempsId = fet.getTemps().getId();
                TempsEntity temps = tempsEntities.stream()
                    .filter(t -> t.getId().equals(tempsId))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Temps not found"));
                fet.setTemps(temps);
            }
        } catch (Exception e) {
            // Fallback robust si els fitxers JSON no existeixen en l'entorn de prova (ex. CI/CD)
            fetEntities = new ArrayList<>();
            tempsEntities = new ArrayList<>();
        }

        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(DashboardItemEntity.class))).thenReturn(null);
        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(EstadisticaWidgetEntity.class))).thenReturn(null);
        lenient().when(dashboardSeguretatHelper.resoldre(any())).thenReturn(SeguretatDadesResultat.builder().exempt(true).build());

        ReflectionTestUtils.setField(es.caib.comanda.ms.logic.intf.util.I18nUtil.class, "applicationContext", applicationContext);
        lenient().when(applicationContext.getBean(es.caib.comanda.ms.logic.intf.util.I18nUtil.class)).thenReturn(i18nUtil);
        lenient().when(i18nUtil.getI18nMessage(anyString())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(any(), any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(eq("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetDosIndicadorsSenseMaxim")))
            .thenReturn("El widget DOS_INDICADORS no té indicador de màxim configurat");
        lenient().when(i18nUtil.getI18nMessage(eq("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.entornNoTrobat"), any()))
            .thenAnswer(inv -> "No s'ha trobat l'entorn amb identificador " + (inv.getArguments().length > 1 ? inv.getArgument(1) : ""));
    }

    // ========================================================================
    // 1. TESTOS PARAMETritzats (Simplificació i Cobertura de Branques)
    // ========================================================================

    @ParameterizedTest
    @MethodSource("providePercentatgeComparacioCases")
    @DisplayName("getPercentatgeComparacio: calcula correctament el percentatge")
    void getPercentatgeComparacio_quanValorsSonValidos_llavorsCalculaCorrectament(double valor1, double valor2, double expected) {
        double result = (double) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getPercentatgeComparacio", valor1, valor2);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> providePercentatgeComparacioCases() {
        return Stream.of(
            arguments(100.0, 150.0, 50.0),
            arguments(100.0, 75.0, -25.0),
            arguments(100.0, 100.0, 0.0),
            arguments(0.0, 10.0, 100.0),
            arguments(0.0, -10.0, -100.0),
            arguments(0.0, 0.0, 0.0)
        );
    }

    @ParameterizedTest
    @MethodSource("provideIsZeroCases")
    @DisplayName("isZero: identifica correctament valors propers a zero")
    void isZero_quanEsCrida_llavorsRetornaBooleanEsperat(double valor, boolean expected) {
        boolean result = (boolean) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "isZero", valor);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideIsZeroCases() {
        return Stream.of(
            arguments(0.0, true),
            arguments(0.0000000001, true),
            arguments(-0.0000000001, true),
            arguments(0.1, false),
            arguments(1.0, false)
        );
    }

    @ParameterizedTest
    @MethodSource("provideIsNumericCases")
    @DisplayName("isNumeric: valida correctament cadenes numèriques")
    void isNumeric_quanEsCrida_llavorsRetornaBooleanEsperat(String valor, boolean expected) {
        boolean result = (boolean) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "isNumeric", valor);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideIsNumericCases() {
        return Stream.of(
            arguments("123", true),
            arguments("123.45", true),
            arguments("-123.45", true),
            arguments("abc", false),
            arguments("123abc", false),
            arguments(null, false),
            arguments("", false)
        );
    }

    @ParameterizedTest
    @MethodSource("provideIsDateCases")
    @DisplayName("isDate: valida correctament cadenes de data")
    void isDate_quanEsCrida_llavorsRetornaBooleanEsperat(String valor, boolean expected) {
        boolean result = (boolean) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "isDate", valor);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideIsDateCases() {
        return Stream.of(
            arguments("01/01/2023", true),
            arguments("1/1/2023", true),
            arguments("01-01-2023", false),
            arguments("2023-13-01", false),
            arguments("abc", false),
            arguments(null, false),
            arguments("", false)
        );
    }

    @ParameterizedTest
    @MethodSource("provideToDoubleCases")
    @DisplayName("toDouble: converteix correctament cadenes a Double o retorna null")
    void toDouble_quanEsCrida_llavorsRetornaValorEsperat(String valor, Double expected) {
        Double result = (Double) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "toDouble", valor);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideToDoubleCases() {
        return Stream.of(
            arguments("123", 123.0),
            arguments("123.45", 123.45),
            arguments("-123.45", -123.45),
            arguments("abc", null),
            arguments(null, null),
            arguments("", null),
            arguments(" ", null)
        );
    }

    @ParameterizedTest
    @MethodSource("provideLabelAgrupacioTemporalCases")
    @DisplayName("getLabelAgrupacioTemporal: retorna l'etiqueta correcta per a cada unitat")
    void getLabelAgrupacioTemporal_quanEsCrida_llavorsRetornaEtiquetaCorrecta(PeriodeUnitat unitat, String expected) {
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getLabelAgrupacioTemporal", unitat);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideLabelAgrupacioTemporalCases() {
        return Stream.of(
            arguments(PeriodeUnitat.DIA, "Dia"),
            arguments(PeriodeUnitat.SETMANA, "Setmana"),
            arguments(PeriodeUnitat.MES, "Mes"),
            arguments(PeriodeUnitat.TRIMESTRE, "Trimestre"),
            arguments(PeriodeUnitat.ANY, "Any")
        );
    }

    @ParameterizedTest
    @MethodSource("provideWidgetTypeCases")
    @DisplayName("determineWidgetType: identifica correctament el tipus de widget")
    void determineWidgetType_quanEsCrida_llavorsRetornaTipusCorrecte(EstadisticaWidgetEntity widget, WidgetTipus expected) {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setWidget(widget);

        WidgetTipus result = (WidgetTipus) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "determineWidgetType", item);
        assertThat(result).isEqualTo(expected);
    }

    private static Stream<Arguments> provideWidgetTypeCases() {
        return Stream.of(
            arguments(new EstadisticaSimpleWidgetEntity(), WidgetTipus.SIMPLE),
            arguments(new EstadisticaGraficWidgetEntity(), WidgetTipus.GRAFIC),
            arguments(new EstadisticaTaulaWidgetEntity(), WidgetTipus.TAULA)
        );
    }

    // ========================================================================
    // 2. TESTOS D'EXCEPCIONS I CASOS LÍMIT
    // ========================================================================

    @Test
    @DisplayName("determineWidgetType: llança ReportGenerationException per a tipus desconegut")
    void determineWidgetType_quanTipusDesconegut_llancaExcepcio() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setWidget(mock(EstadisticaWidgetEntity.class)); // No és cap dels 3 tipus coneguts

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "determineWidgetType", item))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("Tipus de widget incorrecte");
    }

    @Test
    @DisplayName("getDadesWidget: llança ReportGenerationException quan el repositori falla")
    void getDadesWidget_quanRepositoriFalla_llancaReportGenerationException() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        when(dashboardItemRepository.findById(1L)).thenThrow(new RuntimeException("DB Error"));

        assertThatThrownBy(() -> consultaEstadisticaHelper.getDadesWidget(item, false, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("DB Error");
    }

    @Test
    @DisplayName("getDadesWidget: participa en la transacció del cridador i mai n'obre una de nova (REQUIRES_NEW esgotaria el pool de connexions)")
    void getDadesWidget_participaEnLaTransaccioDelCridador() throws NoSuchMethodException {
        Method method = ConsultaEstadisticaHelper.class.getMethod(
            "getDadesWidget", DashboardItemEntity.class, boolean.class, DashboardFiltreSeleccio.class);

        Transactional transactional = method.getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        // REQUIRES_NEW aquí suspèn la transacció de BaseReadonlyResourceService.artifactReportGenerateData
        // sense alliberar-ne la connexió JDBC, de manera que cada petició de widget en retindria dues alhora.
        // Com que el frontend demana tots els widgets en paral·lel, amb prou widgets concurrents totes les
        // connexions del pool queden retingudes per transaccions exteriors que esperen una segona connexió
        // que ja no pot alliberar ningú: interbloqueig del pool i timeouts en obrir el dashboard.
        assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
        assertThat(transactional.readOnly()).isTrue();
        assertThat(method.getAnnotation(Cacheable.class)).isNotNull();
    }

    @Test
    @DisplayName("getEstadistiquesPeriodeAmbDimensions: delega a getEstadistiquesPeriode quan dimensions és null o buit")
    void getEstadistiquesPeriodeAmbDimensions_quanDimensionsBuit_delegaAMetodeBase() {
        Long entornAppId = 1L;
        LocalDate inici = LocalDate.of(2023, 1, 1);
        LocalDate fi = LocalDate.of(2023, 3, 31);

        when(fetRepository.findByEntornAppIdAndTempsDataBetween(eq(entornAppId), eq(inici), eq(fi)))
            .thenReturn(Collections.emptyList());

        // Act: null
        consultaEstadisticaHelper.getEstadistiquesPeriodeAmbDimensions(entornAppId, inici, fi, null);
        // Act: empty map
        consultaEstadisticaHelper.getEstadistiquesPeriodeAmbDimensions(entornAppId, inici, fi, Collections.emptyMap());

        // Assert
        verify(fetRepository, times(2)).findByEntornAppIdAndTempsDataBetween(eq(entornAppId), eq(inici), eq(fi));
        verify(fetRepository, never()).findByEntornAppIdAndTempsDataBetweenAndDimensions(any(), any(), any(), any());
    }

    @Test
    @DisplayName("findUnitatsOrganitzativesCodiNomByCodiInBatches: retorna mapa buit quan codis és null o buit")
    void findUnitatsOrganitzativesCodiNomByCodiInBatches_quanCodisNullOBuit_retornaMapaBuit() {
        assertThat((Map<String, String>) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "findUnitatsOrganitzativesCodiNomByCodiInBatches", (Set<String>) null)).isEmpty();
        assertThat((Map<String, String>) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "findUnitatsOrganitzativesCodiNomByCodiInBatches", Collections.emptySet())).isEmpty();
        verify(unitatOrganitzativaRepository, never()).findByCodiIn(anyList());
    }

    @Test
    @DisplayName("calculateValorSimple: retorna null quan periodeConsulta és null o té dates null")
    void calculateValorSimple_quanPeriodeNull_llavorsRetornaNull() {
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();

        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "calculateValorSimple", widget, (PeriodeResolverHelper.PeriodeDates) null, 1L, null, null);
        assertThat(result).isNull();

        PeriodeResolverHelper.PeriodeDates periode = new PeriodeResolverHelper.PeriodeDates(null, null);
        result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "calculateValorSimple", widget, periode, 1L, null, null);
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("calculateCanviPercentual: retorna null quan compararPeriodeAnterior és false")
    void calculateCanviPercentual_quanNoEsCompararPeriodeAnterior_llavorsRetornaNull() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setCompararPeriodeAnterior(false);
        PeriodeResolverHelper.PeriodeDates periode = new PeriodeResolverHelper.PeriodeDates(LocalDate.now(), LocalDate.now());

        // Act
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "calculateCanviPercentual", widget, "100", periode, 1L, null, null);

        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("calculateCanviPercentual: retorna null quan el valor actual no és numèric")
    void calculateCanviPercentual_quanValorActualNoNumeric_llavorsRetornaNull() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setCompararPeriodeAnterior(true);
        PeriodeResolverHelper.PeriodeDates periode = new PeriodeResolverHelper.PeriodeDates(LocalDate.now(), LocalDate.now());

        // Act
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "calculateCanviPercentual", widget, "no-numero", periode, 1L, null, null);
        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("calculateCanviPercentual: retorna null quan el valor previ no és numèric")
    void calculateCanviPercentual_quanValorPreviNoNumeric_llavorsRetornaNull() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        IndicadorTaulaEntity indicadorTaula = new IndicadorTaulaEntity();
        IndicadorEntity indicador = new IndicadorEntity();
        indicadorTaula.setIndicador(indicador);
        widget.setIndicadorInfo(indicadorTaula);
        widget.setCompararPeriodeAnterior(true);
        PeriodeResolverHelper.PeriodeDates periode = new PeriodeResolverHelper.PeriodeDates(LocalDate.now(), LocalDate.now());
        when(fetRepository.getValorSimpleAgregat(any(), any(), any(), any(), any(), any())).thenReturn("no-numero");

        // Act
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "calculateCanviPercentual", widget, "100", periode, 1L, null, null);
        // Assert
        assertThat(result).isNull();
    }

    // ========================================================================
    // 3. TESTOS DE LÒGICA DE NEGOCI PRINCIPAL
    // ========================================================================

    @Test
    @DisplayName("getDadesWidgetTaula: substitueix codi per nom quan la dimensió és de tipus unitat organitzativa")
    void getDadesWidgetTaula_quanDimensioEsUnitatOrganitzativa_substitueixCodiPerNom() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("departament");
        dimensio.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ORGAN_GESTOR);
        widget.setDimensioAgrupacio(dimensio);

        IndicadorTaulaEntity indicadorTaula = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(indicadorTaula, "titol", "columna_titol");
        ReflectionTestUtils.setField(indicadorTaula, "indicador", new IndicadorEntity());
        widget.setColumnes(Collections.singletonList(indicadorTaula));
        widget.setTitolAgrupament("titol_agrupament");
        widget.setDescripcio("Descripció de la taula");
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        List<Map<String, String>> mockFiles = new ArrayList<>();
        mockFiles.add(new HashMap<>(Map.of("agrupacio", "CODI_1", "col1", "100")));
        when(fetRepository.getValorsTaulaAgregat(any(), any(), any(), any(), any(), any(), any())).thenReturn(mockFiles);

        DimensioEntity dimensioEntity = new DimensioEntity();
        dimensioEntity.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ORGAN_GESTOR);
        when(dimensioRepository.findByCodiAndEntornAppId("departament", 1L)).thenReturn(Optional.of(dimensioEntity));

        UnitatOrganitzativaEntity uo = mock(UnitatOrganitzativaEntity.class);
        when(uo.getCodi()).thenReturn("CODI_1");
        when(uo.getCodiNom()).thenReturn("Nom Real");
        when(unitatOrganitzativaRepository.findByCodiIn(anyList())).thenReturn(Collections.singletonList(uo));

        // Act
        InformeWidgetItem result = (InformeWidgetItem) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetTaula", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isNotNull();
        InformeWidgetTaulaItem taulaItem = (InformeWidgetTaulaItem) result;
        assertThat(taulaItem.getFiles().get(0).get("agrupacio")).isEqualTo("Nom Real");
        assertThat(taulaItem.getDescripcio()).isEqualTo("Descripció de la taula");
        verify(unitatOrganitzativaRepository).findByCodiIn(anyList());
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART amb DOS_INDICADORS produeix value i max separats")
    void filesToSeries_quanGaugeChartIDosIndicadors_llavorsRetornaValueIMaxSeparats() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(
            Map.of("agrupacio", "Total", "col1", "40", "col2", "200"));

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("value", 40.0);
        assertThat(result.get(0)).containsEntry("max", 200.0);
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART amb DOS_INDICADORS i sense dades de màxim retorna max null, no 0")
    void filesToSeries_quanGaugeChartIDosIndicadorsSenseMaxim_llavorsRetornaMaxNull() {
        // Arrange
        Map<String, String> fila = new java.util.HashMap<>();
        fila.put("agrupacio", "Total");
        fila.put("col1", "40");
        fila.put("col2", null);
        List<Map<String, String>> files = Collections.singletonList(fila);

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS);

        // Assert
        assertThat(result.get(0).get("max")).isNull();
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART amb DOS_INDICADORS i tots dos valors null retorna buit")
    void filesToSeries_quanGaugeChartIDosIndicadorsTotsDosNull_llavorsRetornaBuit() {
        Map<String, String> fila = new java.util.HashMap<>();
        fila.put("agrupacio", "Total");
        fila.put("col1", null);
        fila.put("col2", null);
        List<Map<String, String>> files = Collections.singletonList(fila);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS);

        assertThat(result).isEmpty();
    }


    private static Map<String, String> filaSerie(String... clauValor) {
        Map<String, String> fila = new java.util.LinkedHashMap<>();
        for (int i = 0; i < clauValor.length; i += 2) {
            fila.put(clauValor[i], clauValor[i + 1]);
        }
        return fila;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> invocaFilesToSeries(List<Map<String, String>> files, TipusGraficEnum tipusGrafic, TipusGraficDataEnum tipusDades) {
        return (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, tipusGrafic, tipusDades);
    }

    @Test
    @DisplayName("filesToSeries: BAR_CHART d'un indicador amb un període sense dades manté la fila amb valor null")
    void filesToSeries_quanBarChartAmbPeriodeSenseDades_llavorsMantéFilaAmbValorNull() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "ind", "5"),
            filaSerie("agrupacio", "2/1/2026", "ind", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsEntry("agrupacio", "1/1/2026").containsEntry("ind", 5.0);
        assertThat(result.get(1)).containsEntry("agrupacio", "2/1/2026").containsKey("ind");
        assertThat(result.get(1).get("ind")).isNull();
    }

    @Test
    @DisplayName("filesToSeries: LINE_CHART d'un indicador amb valors 0 (SUM) es manté igual")
    void filesToSeries_quanLineChartAmbValorsZero_llavorsMantéElsZeros() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "ind", "5"),
            filaSerie("agrupacio", "2/1/2026", "ind", "0"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.LINE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        assertThat(result).hasSize(2);
        assertThat(result.get(1)).containsEntry("ind", 0.0);
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART d'un indicador omet els períodes sense dades")
    void filesToSeries_quanPieChartAmbPeriodeSenseDades_llavorsOmetLaFila() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "Gener", "ind", "5"),
            filaSerie("agrupacio", "Febrer", "ind", null),
            filaSerie("agrupacio", "Març", "ind", "0"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsEntry("label", "Gener").containsEntry("value", 5.0);
        assertThat(result.get(1)).containsEntry("label", "Març").containsEntry("value", 0.0);
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART simple ignora els valors null")
    void filesToSeries_quanGaugeChartSimpleAmbValorNull_llavorsIgnoraElNull() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "Total", "ind", "7"),
            filaSerie("agrupacio", "Altre", "ind", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("value", 7.0);
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART simple sense cap valor es comporta com sense dades")
    void filesToSeries_quanGaugeChartSimpleNomesAmbNull_llavorsRetornaBuit() {
        List<Map<String, String>> files = Collections.singletonList(filaSerie("agrupacio", "Total", "ind", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb descomposició ignora els valors null i omet els grups sense dades")
    void filesToSeries_quanPieChartAmbDescomposicioIValorsNull_llavorsIgnoraNulls() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "descomposicio", "A", "ind", "3"),
            filaSerie("agrupacio", "2/1/2026", "descomposicio", "A", "ind", null),
            filaSerie("agrupacio", "3/1/2026", "descomposicio", "A", "ind", "2"),
            filaSerie("agrupacio", "1/1/2026", "descomposicio", "B", "ind", null),
            filaSerie("agrupacio", "1/1/2026", "descomposicio", "C", "ind", "0"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);

        assertThat(result).hasSize(2);
        Map<Object, Object> perLabel = new java.util.HashMap<>();
        result.forEach(r -> perLabel.put(r.get("label"), r.get("value")));
        assertThat(perLabel).containsEntry("A", 5.0).containsEntry("C", 0.0).doesNotContainKey("B");
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb VARIS_INDICADORS ignora els valors null i omet indicadors sense dades")
    void filesToSeries_quanPieChartVarisIndicadorsAmbValorsNull_llavorsIgnoraNullsIOmetIndicadorsSenseDades() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "indA", "3", "indB", null, "indC", "0"),
            filaSerie("agrupacio", "2/1/2026", "indA", null, "indB", null, "indC", null),
            filaSerie("agrupacio", "3/1/2026", "indA", "2", "indB", null, "indC", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.VARIS_INDICADORS);

        assertThat(result).hasSize(2);
        Map<Object, Object> perLabel = new java.util.HashMap<>();
        result.forEach(r -> perLabel.put(r.get("label"), r.get("value")));
        assertThat(perLabel).containsEntry("indA", 5.0).containsEntry("indC", 0.0).doesNotContainKey("indB");
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb VARIS_INDICADORS i tots els indicadors null retorna buit")
    void filesToSeries_quanPieChartVarisIndicadorsTotsNull_llavorsRetornaBuit() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "indA", null, "indB", null),
            filaSerie("agrupacio", "2/1/2026", "indA", null, "indB", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.VARIS_INDICADORS);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("filesToSeries: BAR_CHART amb descomposició manté els valors null com a buits")
    void filesToSeries_quanBarChartAmbDescomposicioIValorsNull_llavorsMantéNull() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "1/1/2026", "descomposicio", "A", "ind", "3"),
            filaSerie("agrupacio", "1/1/2026", "descomposicio", "B", "ind", null));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("A", 3.0).containsKey("B");
        assertThat(result.get(0).get("B")).isNull();
    }
    @Test
    @DisplayName("getDadesWidgetGrafic: DOS_INDICADORS consulta ambdós indicadors i no llança excepció")
    void getDadesWidgetGrafic_quanDosIndicadors_llavorsConsultaAmbdosIndicadorsSenseError() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        IndicadorEntity indicadorMaxim = new IndicadorEntity();
        indicadorMaxim.setId(2L);
        indicadorMaxim.setCodi("IND_MAXIM");
        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indicadorMaxim);
        filaMaxim.setTitol("Màxim");
        filaMaxim.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);
        widget.setIndicadorsInfo(List.of(filaValor, filaMaxim));
        widget.setTipusValors(GraficValueTypeEnum.PERCENTAGE);
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_VALOR".equals(ia.getIndicadorCodi())), any()))
            .thenReturn("40");
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_MAXIM".equals(ia.getIndicadorCodi())), any()))
            .thenReturn("200");

        // Act
        InformeWidgetItem result = (InformeWidgetItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
        InformeWidgetGraficItem graficItem = (InformeWidgetGraficItem) result;
        assertThat(graficItem.getDades()).hasSize(1);
        assertThat(graficItem.getDades().get(0)).containsEntry("value", 40.0);
        assertThat(graficItem.getDades().get(0)).containsEntry("max", 200.0);
        assertThat(graficItem.getTipusValors()).isEqualTo(GraficValueTypeEnum.PERCENTAGE);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: GAUGE_CHART amb DOS_INDICADORS i rang sense fets (SUM+SUM) retorna dades buides")
    void getDadesWidgetGrafic_quanGaugeChartDosIndicadorsSenseFets_llavorsRetornaBuit() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        IndicadorEntity indicadorMaxim = new IndicadorEntity();
        indicadorMaxim.setId(2L);
        indicadorMaxim.setCodi("IND_MAXIM");
        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indicadorMaxim);
        filaMaxim.setTitol("Màxim");
        filaMaxim.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(filaValor, filaMaxim));
        widget.setTipusValors(GraficValueTypeEnum.PERCENTAGE);
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), any(), any()))
            .thenReturn(null);

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).isEmpty();
        verify(fetRepository, never()).getValorSimpleAgregat(any(), any(), any(), any(), any(), any());
        verify(fetRepository, never()).getValorsGraficVarisIndicadors(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: GAUGE_CHART amb DOS_INDICADORS i fet real amb valor 0 retorna [{value: 0.0, max: 0.0}]")
    void getDadesWidgetGrafic_quanGaugeChartDosIndicadorsAmbFetZero_llavorsRetornaZero() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        IndicadorEntity indicadorMaxim = new IndicadorEntity();
        indicadorMaxim.setId(2L);
        indicadorMaxim.setCodi("IND_MAXIM");
        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indicadorMaxim);
        filaMaxim.setTitol("Màxim");
        filaMaxim.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(filaValor, filaMaxim));
        widget.setTipusValors(GraficValueTypeEnum.PERCENTAGE);
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 8)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), any(), any()))
            .thenReturn("0");

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).hasSize(1);
        assertThat(result.getDades().get(0)).containsEntry("value", 0.0);
        assertThat(result.getDades().get(0)).containsEntry("max", 0.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: GAUGE_CHART amb DOS_INDICADORS i valor 0 real però màxim sense fets retorna {value: 0.0, max: null}")
    void getDadesWidgetGrafic_quanGaugeChartDosIndicadorsValorZeroIMaximSenseFets_llavorsRetornaMaxNull() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        IndicadorEntity indicadorMaxim = new IndicadorEntity();
        indicadorMaxim.setId(2L);
        indicadorMaxim.setCodi("IND_MAXIM");
        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indicadorMaxim);
        filaMaxim.setTitol("Màxim");
        filaMaxim.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(filaValor, filaMaxim));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 8)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_VALOR".equals(ia.getIndicadorCodi())), any()))
            .thenReturn("0");
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_MAXIM".equals(ia.getIndicadorCodi())), any()))
            .thenReturn(null);

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).hasSize(1);
        assertThat(result.getDades().get(0)).containsEntry("value", 0.0);
        assertThat(result.getDades().get(0).get("max")).isNull();
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: GAUGE_CHART amb DOS_INDICADORS i valor sense fets però màxim amb dades retorna buit")
    void getDadesWidgetGrafic_quanGaugeChartDosIndicadorsValorSenseFetsIMaximAmbDades_llavorsRetornaBuit() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        IndicadorEntity indicadorMaxim = new IndicadorEntity();
        indicadorMaxim.setId(2L);
        indicadorMaxim.setCodi("IND_MAXIM");
        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indicadorMaxim);
        filaMaxim.setTitol("Màxim");
        filaMaxim.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(filaValor, filaMaxim));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2024, 1, 8), LocalDate.of(2024, 1, 8)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_VALOR".equals(ia.getIndicadorCodi())), any()))
            .thenReturn(null);
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND_MAXIM".equals(ia.getIndicadorCodi())), any()))
            .thenReturn("100");

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).isEmpty();
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: GAUGE_CHART amb UN_INDICADOR i rang sense fets retorna dades buides")
    void getDadesWidgetGrafic_quanGaugeChartUnIndicadorSenseFets_llavorsRetornaBuit() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(filaValor));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2010, 1, 1), LocalDate.of(2010, 1, 10)))
            .build();

        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), any(), any()))
            .thenReturn(null);

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).isEmpty();
        verify(fetRepository, never()).getValorSimpleAgregat(any(), any(), any(), any(), any(), any());
        verify(fetRepository, never()).getValorsGraficUnIndicador(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: DOS_INDICADORS sense indicador de màxim configurat llança ReportGenerationException")
    void getDadesWidgetGrafic_quanDosIndicadorsSenseMaxim_llavorsLlancaReportGenerationException() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity indicadorValor = new IndicadorEntity();
        indicadorValor.setId(1L);
        indicadorValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity filaValor = new IndicadorTaulaEntity();
        filaValor.setRol(IndicadorRolEnum.VALOR);
        filaValor.setIndicador(indicadorValor);
        filaValor.setTitol("Valor");
        filaValor.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);
        // Simula el buit que pot deixar un export/import: només hi ha fila de VALOR, sense fila de MAXIM
        widget.setIndicadorsInfo(List.of(filaValor));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        // Act & Assert
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("indicador de màxim");

        verify(fetRepository, never()).getValorsGraficVarisIndicadors(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("resolveAtributsVisuals: aplica correctament la plantilla destacada en mode fosc")
    void resolveAtributsVisuals_quanDestacatITemaFosc_aplicaDarkHighlighted() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setDestacat(true);
        dashboardItem.setWidget(new EstadisticaSimpleWidgetEntity());

        PlantillaEntity plantilla = new PlantillaEntity();
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setPlantilla(plantilla);
        dashboardItem.setDashboard(dashboard);

        // Act
        consultaEstadisticaHelper.resolveAtributsVisuals(dashboardItem, true);

        // Assert
        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(any(), eq(plantilla), groupTypeCaptor.capture(), any(WidgetStyleScope.class));
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.DARK_HIGHLIGHTED);
    }

    @Test
    @DisplayName("resolveAtributsVisuals: aplica els camps propis del widget encara que personalitzat sigui false")
    void resolveAtributsVisuals_quanNoPersonalitzat_aplicaIgualmentElsCampsPropisDelWidget() {
        // "personalitzat" és purament informatiu: es pot quedar desactualitzat si el widget
        // s'edita des de fora del dashboardItem (p. ex. la pantalla de gestió de widgets), així
        // que resolveAtributsVisuals no s'hi ha de basar per decidir si aplica els valors propis.
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setPersonalitzat(false);
        dashboardItem.setWidget(new EstadisticaSimpleWidgetEntity());

        AtributsVisualsSimple dummyAtributs = new AtributsVisualsSimple();
        dummyAtributs.setColorText("#AAAAAA");
        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(EstadisticaWidgetEntity.class))).thenReturn(dummyAtributs);

        // Act
        Object result = consultaEstadisticaHelper.resolveAtributsVisuals(dashboardItem, false);

        // Assert
        assertThat(result).isInstanceOf(AtributsVisualsSimple.class);
        assertThat(((AtributsVisualsSimple) result).getColorText()).isEqualTo("#AAAAAA");
        verify(atributsVisualsHelper).getAtributsVisuals(any(EstadisticaWidgetEntity.class));
    }

    @Test
    @DisplayName("resolveAtributsVisuals: colorsPaleta i gaugeRangs propis del widget arriben encara que personalitzat sigui false")
    void resolveAtributsVisuals_quanGraficAmbColorsPaletaIGaugeRangsPropisIPersonalitzatFalse_llavorsElsAplica() {
        // Reproducció exacta del bug reportat: un widget GAUGE_CHART amb colorsPaleta/gaugeRangs
        // configurats des de la pantalla de gestió de widgets (que no recalcula "personalitzat"
        // al dashboardItem) es mostrava a la previsualització però no al dashboard real.
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setPersonalitzat(false);
        dashboardItem.setWidget(new EstadisticaGraficWidgetEntity());

        AtributsVisualsGrafic dummyAtributs = new AtributsVisualsGrafic();
        dummyAtributs.setColorsPaleta("#111111,#222222,#333333");
        dummyAtributs.setGaugeRangs("10,20,30");
        lenient().when(atributsVisualsHelper.getAtributsVisuals(any(EstadisticaWidgetEntity.class))).thenReturn(dummyAtributs);

        // Act
        Object result = consultaEstadisticaHelper.resolveAtributsVisuals(dashboardItem, false);

        // Assert
        assertThat(result).isInstanceOf(AtributsVisualsGrafic.class);
        assertThat(((AtributsVisualsGrafic) result).getColorsPaleta()).isEqualTo("#111111,#222222,#333333");
        assertThat(((AtributsVisualsGrafic) result).getGaugeRangs()).isEqualTo("10,20,30");
    }

    // ========================================================================
    // 4. TESTOS DE MAPPERS I UTILS
    // ========================================================================

    @Test
    @DisplayName("toFets: converteix correctament una llista d'entitats a DTOs")
    void toFets_quanEsCrida_llavorsConverteixCorrectament() {
        if (fetEntities.isEmpty()) return; // Skip if JSON not loaded

        @SuppressWarnings("unchecked")
        List<Fet> result = (List<Fet>) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "toFets", fetEntities);

        assertThat(result).hasSize(fetEntities.size());
        assertThat(result.get(0).getEntornAppId()).isEqualTo(fetEntities.get(0).getEntornAppId());
    }

    @Test
    @DisplayName("createDimensionsFiltre: agrupa correctament els valors per codi de dimensió")
    void createDimensionsFiltre_quanEsCrida_llavorsAgrupaCorrectament() {
        DimensioValorEntity dv1 = new DimensioValorEntity();
        DimensioEntity d1 = new DimensioEntity(); d1.setCodi("dep");
        dv1.setDimensio(d1); dv1.setValor("RRHH");

        DimensioValorEntity dv2 = new DimensioValorEntity();
        DimensioEntity d2 = new DimensioEntity(); d2.setCodi("dep");
        dv2.setDimensio(d2); dv2.setValor("IT");

        @SuppressWarnings("unchecked")
        Map<String, List<String>> result = (Map<String, List<String>>) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "createDimensionsFiltre", Arrays.asList(dv1, dv2));

        assertThat(result).containsEntry("dep", Arrays.asList("RRHH", "IT"));
    }

    // ========================================================================
    // 5. TESTOS CRÍTICS PER PUJAR LA COBERTURA > 80%
    // ========================================================================

    @Test
    @DisplayName("getDadesWidgetGrafic: processa correctament VARIS_INDICADORS")
    void getDadesWidgetGrafic_quanVarisIndicadors_llavorsCridaRepositoriCorrecte() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);

        IndicadorTaulaEntity ind1 = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind1, "titol", "Indicador 1");
        ReflectionTestUtils.setField(ind1, "indicador", new IndicadorEntity() {{ setCodi("ind1"); }});

        IndicadorTaulaEntity ind2 = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind2, "titol", "Indicador 2");
        ReflectionTestUtils.setField(ind2, "indicador", new IndicadorEntity() {{ setCodi("ind2"); }});

        widget.setIndicadorsInfo(Arrays.asList(ind1, ind2));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorsGraficVarisIndicadors(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(Collections.emptyList());

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
        verify(fetRepository).getValorsGraficVarisIndicadors(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: processa UN_INDICADOR_AMB_DESCOMPOSICIO amb agrupació activada")
    void getDadesWidgetGrafic_quanDescomposicioIAgrupatTrue_llavorsCridaRepositoriAmb3Args() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        widget.setAgruparPerDimensioDescomposicio(true);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);

        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("dep");
        dimensio.setNom("Departament");
        widget.setDescomposicioDimensio(dimensio);

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Visites");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("visites"); }});
        widget.setIndicadorsInfo(Collections.singletonList(ind));

        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), anyString(), any()))
            .thenReturn(Collections.emptyList());

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
        verify(fetRepository).getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), eq("dep"), any());
    }

    @Test
    @DisplayName("getDadesWidgetTaula: no crida al repositori d'unitats si la dimensió no és TIPUS_AMB_UNITAT_ORG")
    void getDadesWidgetTaula_quanDimensioNoEsUnitatOrganitzativa_llavorsNoCridaRepositoriUO() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("entitat");
        dimensio.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ENTITAT); // NO és TIPUS_AMB_UNITAT_ORG
        dimensio.setNom("Entitat");
        widget.setDimensioAgrupacio(dimensio);
        widget.setTitolAgrupament("Agrupament");

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Columna");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("col1"); }});
        widget.setColumnes(Collections.singletonList(ind));

        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorsTaulaAgregat(any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());
        when(dimensioRepository.findByCodiAndEntornAppId(anyString(), anyLong())).thenReturn(Optional.of(dimensio));

        // Act
        ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetTaula", dashboardItem, dadesComuns, null, null);

        // Assert
        verify(unitatOrganitzativaRepository, never()).findByCodiIn(anyList());
    }

    @Test
    @DisplayName("resolveDimensionsFiltre: seleccionar una CONSELLERIA al filtre del dashboard filtra per ORGAN_GESTOR incloent-hi els òrgans descendents")
    void resolveDimensionsFiltre_quanFiltreSeleccioEsConselleria_llavorsFiltraPerOrganGestorAmbDescendents() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();

        DimensioEntity dimensioConselleria = new DimensioEntity();
        dimensioConselleria.setCodi("CONS");
        dimensioConselleria.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.CONSELLERIA);
        when(dimensioRepository.findByCodiAndEntornAppId("CONS", 1L)).thenReturn(Optional.of(dimensioConselleria));

        DimensioEntity dimensioOrgan = new DimensioEntity();
        dimensioOrgan.setCodi("ORG");
        dimensioOrgan.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ORGAN_GESTOR);
        when(dimensioRepository.findByEntornAppIdAndTipus(1L, es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ORGAN_GESTOR))
            .thenReturn(Optional.of(dimensioOrgan));

        UnitatOrganitzativaEntity conselleria = mock(UnitatOrganitzativaEntity.class);
        when(unitatOrganitzativaRepository.findByCodiIn(List.of("CONS_A"))).thenReturn(List.of(conselleria));
        when(organitzativaTreeHelper.getDescendentsIElMateix(List.of(conselleria)))
            .thenReturn(new LinkedHashSet<>(List.of("CONS_A", "ORG_FILL_1", "ORG_FILL_2")));

        DashboardFiltreSeleccio filtreSeleccio = DashboardFiltreSeleccio.builder()
            .dimensions(Map.of("CONS", List.of("CONS_A")))
            .build();

        // Act
        @SuppressWarnings("unchecked")
        Map<String, List<String>> result = (Map<String, List<String>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveDimensionsFiltre", widget, 1L, filtreSeleccio);

        // Assert
        assertThat(result).containsOnlyKeys("ORG");
        assertThat(result.get("ORG")).containsExactlyInAnyOrder("CONS_A", "ORG_FILL_1", "ORG_FILL_2");
    }

    @Test
    @DisplayName("resolveDimensionsFiltre: ignora la selecció de CONSELLERIA si l'app no té cap dimensió ORGAN_GESTOR configurada")
    void resolveDimensionsFiltre_quanAppNoTeDimensioOrganGestor_llavorsIgnoraSeleccio() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();

        DimensioEntity dimensioConselleria = new DimensioEntity();
        dimensioConselleria.setCodi("CONS");
        dimensioConselleria.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.CONSELLERIA);
        when(dimensioRepository.findByCodiAndEntornAppId("CONS", 1L)).thenReturn(Optional.of(dimensioConselleria));
        when(dimensioRepository.findByEntornAppIdAndTipus(1L, es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ORGAN_GESTOR))
            .thenReturn(Optional.empty());

        DashboardFiltreSeleccio filtreSeleccio = DashboardFiltreSeleccio.builder()
            .dimensions(Map.of("CONS", List.of("CONS_A")))
            .build();

        // Act
        @SuppressWarnings("unchecked")
        Map<String, List<String>> result = (Map<String, List<String>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveDimensionsFiltre", widget, 1L, filtreSeleccio);

        // Assert
        assertThat(result).isEmpty();
        verify(unitatOrganitzativaRepository, never()).findByCodiIn(any());
    }

    @Test
    @DisplayName("resolveDimensionsFiltre: una dimensió que no és d'unitat organitzativa es filtra pel codi exacte, sense expandir descendents")
    void resolveDimensionsFiltre_quanDimensioNoEsUnitatOrganitzativa_llavorsFiltraPerCodiExacte() {
        // Arrange
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();

        DimensioEntity dimensioEntitat = new DimensioEntity();
        dimensioEntitat.setCodi("ENT");
        dimensioEntitat.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum.ENTITAT);
        when(dimensioRepository.findByCodiAndEntornAppId("ENT", 1L)).thenReturn(Optional.of(dimensioEntitat));

        DashboardFiltreSeleccio filtreSeleccio = DashboardFiltreSeleccio.builder()
            .dimensions(Map.of("ENT", List.of("ENTITAT_A")))
            .build();

        // Act
        @SuppressWarnings("unchecked")
        Map<String, List<String>> result = (Map<String, List<String>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveDimensionsFiltre", widget, 1L, filtreSeleccio);

        // Assert
        assertThat(result).containsEntry("ENT", List.of("ENTITAT_A"));
        verify(organitzativaTreeHelper, never()).getDescendentsIElMateix(anyList());
    }

    @Test
    @DisplayName("ensureAtributsVisualsType: retorna null quan el widget és d'un tipus desconegut")
    void ensureAtributsVisualsType_quanWidgetDesconegut_llavorsRetornaNull() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setWidget(mock(EstadisticaWidgetEntity.class)); // No és Simple, Grafic ni Taula

        // Act
        AtributsVisuals result = (AtributsVisuals) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "ensureAtributsVisualsType", dashboardItem, null);

        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("widgetStyleScope: retorna COMMON quan el widget és d'un tipus desconegut")
    void widgetStyleScope_quanWidgetDesconegut_llavorsRetornaCommon() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setWidget(mock(EstadisticaWidgetEntity.class)); // No és Simple, Grafic ni Taula

        // Act
        WidgetStyleScope result = (WidgetStyleScope) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "widgetStyleScope", dashboardItem);

        // Assert
        assertThat(result).isEqualTo(WidgetStyleScope.COMMON);
    }

    @Test
    @DisplayName("getColumnNames: genera correctament els noms de columnes")
    void getColumnNames_quanEsCrida_llavorsGeneraNomsCorrectes() {
        // Arrange
        List<Object> indicadors = Arrays.asList(new Object(), new Object(), new Object());

        // Act
        String[] result = ConsultaEstadisticaHelper.getColumnNames(indicadors);

        // Assert
        assertThat(result).containsExactly("agrupacio", "col1", "col2", "col3");
    }

    @Test
    @DisplayName("getEstadistiquesPeriodeAmbDimensions: executa consulta real quan el mapa de dimensions no és buit")
    void getEstadistiquesPeriodeAmbDimensions_quanHiHaDimensions_llavorsCridaRepositoriAmbDimensions() {
        // Arrange
        Long entornAppId = 1L;
        LocalDate inici = LocalDate.of(2023, 1, 1);
        LocalDate fi = LocalDate.of(2023, 3, 31);
        Map<String, List<String>> dimensions = Map.of("departament", List.of("RRHH"));

        when(fetRepository.findByEntornAppIdAndTempsDataBetweenAndDimensions(eq(entornAppId), eq(inici), eq(fi), eq(dimensions)))
            .thenReturn(Collections.emptyList());

        // Act
        consultaEstadisticaHelper.getEstadistiquesPeriodeAmbDimensions(entornAppId, inici, fi, dimensions);

        // Assert
        verify(fetRepository).findByEntornAppIdAndTempsDataBetweenAndDimensions(eq(entornAppId), eq(inici), eq(fi), eq(dimensions));
    }

    @Test
    @DisplayName("getDadesWidget: executa la branca GRAFIC del switch públic correctament")
    void getDadesWidget_quanTipusGrafic_llavorsExecutaRamaGrafic() {
        // Arrange
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setEntornId(1L);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);
        widget.setPeriodeMode(PeriodeMode.PRESET);
        widget.setPresetPeriode(PresetPeriode.AVUI);
        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Titol");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("c"); }});
        widget.setIndicadorsInfo(Collections.singletonList(ind));
        item.setWidget(widget);

        when(dashboardItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(estadisticaClientHelper.entornAppFindByAppAndEntorn(any(), any())).thenReturn(EntornApp.builder().id(1L).entorn(EntornRef.builder().id(1L).build()).build());
        when(estadisticaClientHelper.entornById(any())).thenReturn(Entorn.builder().codi("DEV").build());
        when(fetRepository.getValorsGraficUnIndicador(any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());

        // Act: Cridem al mètode PÚBLIC per cobrir el switch
        InformeWidgetItem result = consultaEstadisticaHelper.getDadesWidget(item, false, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
    }

    @Test
    @DisplayName("getDadesWidget: el filtre de capçalera del dashboard manté el tipus de període del widget, "
        + "però limitat al període configurat al filtre, en lloc de sobreescriure'l completament")
    void getDadesWidget_quanFiltreCapcaleraAmbPeriodeMesCurtQueElWidget_llavorsLimitaAlPeriodeDelFiltre() {
        // Arrange
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setEntornId(1L);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);
        widget.setPeriodeMode(PeriodeMode.PRESET);
        widget.setPresetPeriode(PresetPeriode.DARRERS_30_DIES);
        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Titol");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("c"); }});
        widget.setIndicadorsInfo(Collections.singletonList(ind));
        item.setWidget(widget);

        LocalDate filtreInici = LocalDate.of(2026, 6, 1);
        LocalDate filtreFi = LocalDate.of(2026, 6, 5); // 5 dies, menys que els 30 configurats al widget
        es.caib.comanda.estadistica.logic.intf.model.periode.Periode filtrePeriode =
            es.caib.comanda.estadistica.logic.intf.model.periode.Periode.builder()
                .periodeMode(PeriodeMode.ABSOLUT)
                .absolutTipus(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus.DATE_RANGE)
                .absolutDataInici(filtreInici)
                .absolutDataFi(filtreFi)
                .build();
        DashboardFiltreSeleccio filtreSeleccio = DashboardFiltreSeleccio.builder().periode(filtrePeriode).build();

        when(dashboardItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(estadisticaClientHelper.entornAppFindByAppAndEntorn(any(), any())).thenReturn(EntornApp.builder().id(1L).entorn(EntornRef.builder().id(1L).build()).build());
        when(estadisticaClientHelper.entornById(any())).thenReturn(Entorn.builder().codi("DEV").build());
        when(fetRepository.getValorsGraficUnIndicador(any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());

        // Act
        consultaEstadisticaHelper.getDadesWidget(item, false, filtreSeleccio);

        // Assert: com que "darrers 30 dies" no hi càpiguen, s'agafa el període sencer del filtre (5 dies)
        ArgumentCaptor<LocalDate> iniciCaptor = ArgumentCaptor.forClass(LocalDate.class);
        ArgumentCaptor<LocalDate> fiCaptor = ArgumentCaptor.forClass(LocalDate.class);
        verify(fetRepository).getValorsGraficUnIndicador(any(), iniciCaptor.capture(), fiCaptor.capture(), any(), any(), any(), any());
        assertThat(iniciCaptor.getValue()).isEqualTo(filtreInici);
        assertThat(fiCaptor.getValue()).isEqualTo(filtreFi);
    }

    @Test
    @DisplayName("getDadesWidget: executa la branca TAULA del switch públic correctament")
    void getDadesWidget_quanTipusTaula_llavorsExecutaRamaTaula() {
        // Arrange
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setEntornId(1L);

        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setTitolAgrupament("Agrup");
        DimensioEntity dim = new DimensioEntity();
        dim.setCodi("d");
        dim.setNom("Dimensio");
        widget.setDimensioAgrupacio(dim);
        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Col");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("c"); }});
        widget.setColumnes(Collections.singletonList(ind));
        widget.setPeriodeMode(PeriodeMode.PRESET);
        widget.setPresetPeriode(PresetPeriode.AVUI);
        item.setWidget(widget);

        when(dashboardItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(estadisticaClientHelper.entornAppFindByAppAndEntorn(any(), any())).thenReturn(EntornApp.builder().id(1L).entorn(EntornRef.builder().id(1L).build()).build());
        when(estadisticaClientHelper.entornById(any())).thenReturn(Entorn.builder().codi("DEV").build());
        when(fetRepository.getValorsTaulaAgregat(any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());
        when(dimensioRepository.findByCodiAndEntornAppId(any(), any())).thenReturn(Optional.empty());

        // Act: Cridem al mètode PÚBLIC per cobrir el switch
        InformeWidgetItem result = consultaEstadisticaHelper.getDadesWidget(item, false, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetTaulaItem.class);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: processa UN_INDICADOR_AMB_DESCOMPOSICIO amb agrupació DESACTIVADA")
    void getDadesWidgetGrafic_quanDescomposicioIAgrupatFalse_llavorsCridaRepositoriAmb4Args() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        widget.setAgruparPerDimensioDescomposicio(false);
        widget.setTempsAgrupacio(PeriodeUnitat.DIA);

        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("dep");
        dimensio.setNom("Departament");
        widget.setDescomposicioDimensio(dimensio);

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Visites");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("visites"); }});
        widget.setIndicadorsInfo(Collections.singletonList(ind));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), anyString(), any(), any()))
            .thenReturn(Collections.emptyList());

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetGraficItem.class);
        verify(fetRepository).getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), eq("dep"), any(), any());
    }

    @Test
    @DisplayName("getDadesWidgetTaula: no falla quan dimensioEntity és null")
    void getDadesWidgetTaula_quanDimensioEntityEsNull_llavorsNoFalla() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("entitat");
        dimensio.setNom("Entitat");
        widget.setDimensioAgrupacio(dimensio);
        widget.setTitolAgrupament("Agrupament");

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "titol", "Columna");
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("col1"); }});
        widget.setColumnes(Collections.singletonList(ind));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorsTaulaAgregat(any(), any(), any(), any(), any(), any(), any())).thenReturn(Collections.emptyList());
        when(dimensioRepository.findByCodiAndEntornAppId(anyString(), anyLong())).thenReturn(Optional.empty());

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetTaula", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isNotNull();
        verify(unitatOrganitzativaRepository, never()).findByCodiIn(anyList());
    }

    @Test
    @DisplayName("getDadesWidgetSimple: calcula canvi percentual quan compararPeriodeAnterior és true i agregació és SUM")
    void getDadesWidgetSimple_quanCompararPeriodeAnterior_llavorsCalculaCanvi() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setCompararPeriodeAnterior(true);
        widget.setPeriodeMode(PeriodeMode.PRESET);
        widget.setPresetPeriode(PresetPeriode.DARRERS_30_DIES);

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("visites"); }});
        ind.setAgregacio(TableColumnsEnum.SUM); // No és FIRST_SEEN ni LAST_SEEN
        widget.setIndicadorInfo(ind);
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorSimpleAgregat(any(), any(), any(), any(), any(), any())).thenReturn("100");

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetSimple", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetSimpleItem.class);
        // S'ha de cridar 2 vegades: una per al valor actual i una altra per al previ
        verify(fetRepository, times(2)).getValorSimpleAgregat(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("getDadesWidgetSimple: NO calcula canvi percentual si agregació és FIRST_SEEN")
    void getDadesWidgetSimple_quanAgregacioFirstSeen_llavorsNoCalculaCanvi() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setCompararPeriodeAnterior(true); // Encara que sigui true, l'agregació ho anul·la

        IndicadorTaulaEntity ind = new IndicadorTaulaEntity();
        ReflectionTestUtils.setField(ind, "indicador", new IndicadorEntity() {{ setCodi("visites"); }});
        ind.setAgregacio(TableColumnsEnum.FIRST_SEEN);
        widget.setIndicadorInfo(ind);
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2023, 1, 1), LocalDate.of(2023, 1, 31)))
            .build();

        when(fetRepository.getValorSimpleAgregat(any(), any(), any(), any(), any(), any())).thenReturn("100");

        // Act
        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetSimple", dashboardItem, dadesComuns, null, null);

        // Assert
        assertThat(result).isInstanceOf(InformeWidgetSimpleItem.class);
        // Només es crida 1 vegada, no es calcula el previ
        verify(fetRepository, times(1)).getValorSimpleAgregat(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("resolveAtributsVisuals: maneja personalitzat=true quan els atributs visuals són null")
    void resolveAtributsVisuals_quanPersonalitzatTrueIAtributsNull_llavorsNoFalla() {
        // Arrange
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setPersonalitzat(true);
        dashboardItem.setWidget(new EstadisticaSimpleWidgetEntity());

        // Els mocks ja retornen null per defecte per a getAtributsVisuals

        // Act
        Object result = consultaEstadisticaHelper.resolveAtributsVisuals(dashboardItem, false);

        // Assert
        assertThat(result).isInstanceOf(AtributsVisualsSimple.class);
    }

    @Test
    @DisplayName("filesToSeries: simple mapping amb PIE_CHART crida a convertToPieChartSeriesSimple")
    void filesToSeries_quanSimpleMappingIPieChart_llavorsConverteixAPieChart() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(Map.of("agrupacio", "Gener", "valor", "100"));

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("label", "Gener");
        assertThat(result.get(0)).containsEntry("value", 100.0);
    }

    @Test
    @DisplayName("filesToSeries: simple mapping amb GAUGE_CHART crida a convertToGaugeChartSeriesSimple")
    void filesToSeries_quanSimpleMappingIGaugeChart_llavorsConverteixAGaugeChart() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(Map.of("agrupacio", "Total", "valor", "50"));

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("value", 50.0);
    }

    @Test
    @DisplayName("filesToSeries: simple mapping amb LINE_CHART (default intern) crida a convertToChartSeriesSimple")
    void filesToSeries_quanSimpleMappingILineChart_llavorsConverteixAChartSeriesSimple() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(Map.of("agrupacio", "Gener", "valor", "100"));

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.LINE_CHART, TipusGraficDataEnum.UN_INDICADOR);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("agrupacio", "Gener");
        assertThat(result.get(0)).containsEntry("valor", 100.0);
    }

    @Test
    @DisplayName("filesToSeries: mapping complex amb 'descomposicio' i PIE_CHART crida a groupByAndAggregate")
    void filesToSeries_quanMappingComplexDescomposicioIPieChart_llavorsAgregaPerDescomposicio() {
        // Arrange
        List<Map<String, String>> files = Arrays.asList(
            Map.of("agrupacio", "2023", "descomposicio", "RRHH", "valor", "10"),
            Map.of("agrupacio", "2023", "descomposicio", "RRHH", "valor", "20"), // S'ha de sumar
            Map.of("agrupacio", "2023", "descomposicio", "IT", "valor", "30")
        );

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);

        // Assert
        assertThat(result).hasSize(2);
        // Verifiquem que s'ha agrupat per 'descomposicio' i sumat el 'valor'
        Map<String, Object> rrhh = result.stream().filter(m -> "RRHH".equals(m.get("label"))).findFirst().orElseThrow();
        assertThat(rrhh).containsEntry("value", 30.0); // 10 + 20

        Map<String, Object> it = result.stream().filter(m -> "IT".equals(m.get("label"))).findFirst().orElseThrow();
        assertThat(it).containsEntry("value", 30.0);
    }

    @Test
    @DisplayName("filesToSeries: mapping complex amb 'descomposicio' i LINE_CHART crida a groupByAndMapToSeries")
    void filesToSeries_quanMappingComplexDescomposicioILineChart_llavorsMapToSeries() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(
            Map.of("agrupacio", "01/01/2023", "descomposicio", "RRHH", "valor", "100")
        );

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.LINE_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("agrupacio", "01/01/2023");
        assertThat(result.get(0)).containsEntry("RRHH", 100.0);
    }

    @Test
    @DisplayName("filesToSeries: mapping complex SENSE 'descomposicio' crida a convertFilesToSeriesWithKeys")
    void filesToSeries_quanMappingComplexSenseDescomposicio_llavorsConverteixAmbKeys() {
        // Arrange
        List<Map<String, String>> files = Collections.singletonList(
            Map.of("agrupacio", "Gener", "col1", "10", "col2", "20")
        );

        // Act
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.VARIS_INDICADORS);

        // Assert
        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("agrupacio", "Gener");
        assertThat(result.get(0)).containsEntry("col1", 10.0);
        assertThat(result.get(0)).containsEntry("col2", 20.0);
    }

    @Test
    @DisplayName("extractKeyExcluding: retorna la clau que no és la exclòsa")
    void extractKeyExcluding_quanEsCrida_llavorsRetornaClauCorrecta() {
        // Arrange
        Map<String, String> map = Map.of("agrupacio", "Gener", "valor", "100");

        // Act
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "extractKeyExcluding", map, "agrupacio");

        // Assert
        assertThat(result).isEqualTo("valor");
    }

    @Test
    @DisplayName("extractKeyExcluding: retorna null si totes les claus estan excloses o el mapa és buit")
    void extractKeyExcluding_quanNoHiHaClausValidas_llavorsRetornaNull() {
        // Arrange
        Map<String, String> map = Map.of("agrupacio", "Gener");

        // Act
        String result = (String) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "extractKeyExcluding", map, "agrupacio");

        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("resoldreTermesFormula: retorna els termes (codi component + operador) quan l'indicador és FORMULA")
    void resoldreTermesFormula_quanIndicadorEsFormula_llavorsRetornaElsTermesOrdenats() {
        IndicadorEntity formula = new IndicadorEntity();
        formula.setId(1L);
        formula.setTipus(IndicadorTipus.FORMULA);
        when(indicadorRepository.findByCodiAndEntornAppId("TOTAL", 10L)).thenReturn(Optional.of(formula));

        IndicadorEntity ind1 = new IndicadorEntity();
        ind1.setCodi("IND1");
        IndicadorEntity ind2 = new IndicadorEntity();
        ind2.setCodi("IND2");

        IndicadorFormulaTermeEntity terme1 = new IndicadorFormulaTermeEntity();
        terme1.setIndicadorComponent(ind1);
        terme1.setOperador(OperadorFormulaEnum.SUMA);
        IndicadorFormulaTermeEntity terme2 = new IndicadorFormulaTermeEntity();
        terme2.setIndicadorComponent(ind2);
        terme2.setOperador(OperadorFormulaEnum.RESTA);
        when(indicadorFormulaTermeRepository.findByIndicadorFormulaIdOrderByOrdreAsc(1L))
            .thenReturn(List.of(terme1, terme2));

        @SuppressWarnings("unchecked")
        List<IndicadorFormulaTermeResolt> result = (List<IndicadorFormulaTermeResolt>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resoldreTermesFormula", "TOTAL", 10L);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getIndicadorCodi()).isEqualTo("IND1");
        assertThat(result.get(0).getOperador()).isEqualTo(OperadorFormulaEnum.SUMA);
        assertThat(result.get(1).getIndicadorCodi()).isEqualTo("IND2");
        assertThat(result.get(1).getOperador()).isEqualTo(OperadorFormulaEnum.RESTA);
    }

    @Test
    @DisplayName("resoldreTermesFormula: retorna null quan l'indicador és SIMPLE (comportament habitual, sense fórmula)")
    void resoldreTermesFormula_quanIndicadorEsSimple_llavorsRetornaNull() {
        IndicadorEntity simple = new IndicadorEntity();
        simple.setId(2L);
        simple.setTipus(IndicadorTipus.SIMPLE);
        when(indicadorRepository.findByCodiAndEntornAppId("visites", 10L)).thenReturn(Optional.of(simple));

        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "resoldreTermesFormula", "visites", 10L);

        assertThat(result).isNull();
        verifyNoInteractions(indicadorFormulaTermeRepository);
    }

    @Test
    @DisplayName("resoldreTermesFormula: retorna null quan l'indicador no existeix")
    void resoldreTermesFormula_quanIndicadorNoExisteix_llavorsRetornaNull() {
        when(indicadorRepository.findByCodiAndEntornAppId("INEXISTENT", 10L)).thenReturn(Optional.empty());

        Object result = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "resoldreTermesFormula", "INEXISTENT", 10L);

        assertThat(result).isNull();
    }

    // ========================================================================
    // applyFilesFilterSortLimit
    // ========================================================================

    private static Map<String, String> fila(String agrupacio, String... colValues) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("agrupacio", agrupacio);
        for (int i = 0; i < colValues.length; i++) {
            row.put("col" + (i + 1), colValues[i]);
        }
        return row;
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: sense cap opció activa, retorna les files sense canvis")
    void applyFilesFilterSortLimit_senseOpcions_retornaFilesSenseCanvis() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setAmagarFilesZero(false);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "0"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).isEqualTo(files);
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb amagarFilesZero, elimina només les files amb totes les columnes a zero")
    void applyFilesFilterSortLimit_ambAmagarFilesZero_eliminaFilesTotesAZero() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setAmagarFilesZero(true);
        List<Map<String, String>> files = List.of(
            fila("A", "5", "0"),
            fila("B", "0", "0"),
            fila("C", "0", "3")
        );

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("A", "C");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb columnaOrdenacio i DESC, ordena de major a menor per la columna indicada")
    void applyFilesFilterSortLimit_ambColumnaOrdenacioDesc_ordenaDeMajorAMenor() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "20"), fila("C", "10"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("B", "C", "A");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb columnaOrdenacio i ASC, ordena de menor a major per la columna indicada")
    void applyFilesFilterSortLimit_ambColumnaOrdenacioAsc_ordenaDeMenorAMajor() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.ASC);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "20"), fila("C", "10"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("A", "C", "B");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb columnaOrdenacio i limitResultats, retalla la llista al nombre indicat un cop ordenada")
    void applyFilesFilterSortLimit_ambLimitResultats_retallaLaLlistaOrdenada() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        widget.setLimitResultats(2);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "20"), fila("C", "10"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("B", "C");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: limitResultats sense columnaOrdenacio no té cap efecte")
    void applyFilesFilterSortLimit_ambLimitResultatsSenseColumnaOrdenacio_noTeEfecte() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setLimitResultats(1);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "20"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: limitResultats superior al nombre de files no en descarta cap")
    void applyFilesFilterSortLimit_ambLimitResultatsSuperiorAlNombreDeFiles_noDescartaCap() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        widget.setLimitResultats(10);
        List<Map<String, String>> files = List.of(fila("A", "5"), fila("B", "20"));

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: combina amagarFilesZero, ordenació i límit en aquest ordre")
    void applyFilesFilterSortLimit_ambTotesLesOpcions_lesCombinaEnLordreCorrecte() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setAmagarFilesZero(true);
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        widget.setLimitResultats(1);
        List<Map<String, String>> files = List.of(
            fila("A", "5"),
            fila("B", "0"),
            fila("C", "20")
        );

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("C");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb nulls i valors negatius en DESC, posa els nulls al final i no descarta negatius amb el límit")
    void applyFilesFilterSortLimit_ambNullsIValorsNegatiusDescILimit_posaNullsAlFinalINoDescartaNegatius() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.DESC);
        List<Map<String, String>> files = List.of(
            fila("N", (String) null),
            fila("Neg5", "-5"),
            fila("Pos10", "10"),
            fila("Neg20", "-20"),
            fila("Zero", "0")
        );

        List<Map<String, String>> ordered = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);
        assertThat(ordered).extracting(row -> row.get("agrupacio"))
            .containsExactly("Pos10", "Zero", "Neg5", "Neg20", "N");

        widget.setLimitResultats(3);
        List<Map<String, String>> limited = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);
        assertThat(limited).extracting(row -> row.get("agrupacio"))
            .containsExactly("Pos10", "Zero", "Neg5");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb nulls i valors en ASC, posa els nulls al final")
    void applyFilesFilterSortLimit_ambNullsIValorsAsc_posaNullsAlFinal() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.ASC);
        List<Map<String, String>> files = List.of(
            fila("N", (String) null),
            fila("Neg5", "-5"),
            fila("Pos10", "10"),
            fila("Zero", "0")
        );

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio"))
            .containsExactly("Neg5", "Zero", "Pos10", "N");
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: amb amagarFilesZero i valors null, amaga files sense dades i manté negatius")
    void applyFilesFilterSortLimit_ambAmagarFilesZeroIValorsNull_amagaFilesSenseDadesIManteNegatius() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setAmagarFilesZero(true);
        List<Map<String, String>> files = List.of(
            fila("TotNull", null, null),
            fila("ZeroINull", "0", null),
            fila("NegINull", "-5", null)
        );

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio")).containsExactly("NegINull");
    }

    @Test
    @DisplayName("getDadesWidget: llança ReportGenerationException quan entornApp és null")
    void getDadesWidget_quanEntornAppEsNull_llavorsLlancaReportGenerationException() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setEntornId(10L);
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setId(100L);
        widget.setAppId(5L);
        item.setWidget(widget);

        when(dashboardItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(estadisticaClientHelper.entornAppFindByAppAndEntorn(5L, 10L)).thenReturn(null);

        assertThatThrownBy(() -> consultaEstadisticaHelper.getDadesWidget(item, false, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.aplicacioDesvinculadaEntorn");
    }

    @Test
    @DisplayName("getDadesWidget: llança ReportGenerationException quan entornById és null")
    void getDadesWidget_quanEntornEsNull_llavorsLlancaReportGenerationException() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        item.setEntornId(10L);
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setId(100L);
        widget.setAppId(5L);
        item.setWidget(widget);

        es.caib.comanda.client.model.EntornApp entornApp = new es.caib.comanda.client.model.EntornApp();
        entornApp.setId(100L);
        es.caib.comanda.client.model.EntornRef entornRef = es.caib.comanda.client.model.EntornRef.builder().id(10L).nom("DEV").build();
        entornApp.setEntorn(entornRef);

        when(dashboardItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(estadisticaClientHelper.entornAppFindByAppAndEntorn(5L, 10L)).thenReturn(entornApp);
        when(estadisticaClientHelper.entornById(10L)).thenReturn(null);

        assertThatThrownBy(() -> consultaEstadisticaHelper.getDadesWidget(item, false, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("No s'ha trobat l'entorn");
    }

    @Test
    @DisplayName("getDadesWidget: preserva la causa i el missatge quan es llança una excepció interna")
    void getDadesWidget_quanExceptionInterna_llavorsPreservaCausaIMissatge() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        IllegalStateException internalException = new IllegalStateException("Internal error details");
        when(dashboardItemRepository.findById(1L)).thenThrow(internalException);

        assertThatThrownBy(() -> consultaEstadisticaHelper.getDadesWidget(item, false, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasCause(internalException)
            .hasMessageContaining("Internal error details");
    }

    @Test
    @DisplayName("getDadesWidgetSimple: llança ReportGenerationException quan indicadorInfo és null")
    void getDadesWidgetSimple_quanIndicadorInfoEsNull_llavorsLlancaReportGenerationException() {
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(1L);
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setId(100L);
        item.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L)
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(java.time.LocalDate.now().minusDays(7), java.time.LocalDate.now()))
            .build();

        assertThatThrownBy(() -> org.springframework.test.util.ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "getDadesWidgetSimple", item, dadesComuns, null, null))
            .isInstanceOf(ReportGenerationException.class)
            .hasMessageContaining("widgetSimpleSenseIndicador");
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: PIE_CHART amb UN_INDICADOR_AMB_DESCOMPOSICIO consulta sense agrupació temporal per no sumar MAX/MIN")
    void getDadesWidgetGrafic_pieChartAmbDescomposicio_consultaSenseTempsAgrupacio() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity ind = new IndicadorEntity();
        ind.setCodi("visites");
        IndicadorTaulaEntity info = new IndicadorTaulaEntity();
        info.setIndicador(ind);
        info.setAgregacio(TableColumnsEnum.MAX);
        info.setTitol("Visites");

        DimensioEntity dim = new DimensioEntity();
        dim.setCodi("canal");
        dim.setNom("Canal");

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        widget.setAgruparPerDimensioDescomposicio(false);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setDescomposicioDimensio(dim);
        widget.setIndicadorsInfo(List.of(info));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        when(fetRepository.getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), eq("canal"), any()))
            .thenReturn(List.of(filaSerie("agrupacio", "Web", "visites", "120"), filaSerie("agrupacio", "App", "visites", "80")));

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        verify(fetRepository).getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), eq("canal"), any());
        verify(fetRepository, never()).getValorsGraficUnIndicadorAmbDescomposicio(any(), any(), any(), any(), any(), anyString(), any(PeriodeUnitat.class), any());
        assertThat(result.getDades()).hasSize(2);
        assertThat(result.getDades().get(0)).containsEntry("label", "Web").containsEntry("value", 120.0);
        assertThat(result.getDades().get(1)).containsEntry("label", "App").containsEntry("value", 80.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: PIE_CHART amb VARIS_INDICADORS PERCENTAGE normalitza entre indicadors i no retorna 100.0 a tots")
    void getDadesWidgetGrafic_pieChartVarisIndicadorsPercentage_normalitzaEntreIndicadors() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity ind1 = new IndicadorEntity();
        ind1.setCodi("IND1");
        IndicadorTaulaEntity info1 = new IndicadorTaulaEntity();
        info1.setIndicador(ind1);
        info1.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info1.setTitol("Ind 1");

        IndicadorEntity ind2 = new IndicadorEntity();
        ind2.setCodi("IND2");
        IndicadorTaulaEntity info2 = new IndicadorTaulaEntity();
        info2.setIndicador(ind2);
        info2.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info2.setTitol("Ind 2");

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setTempsAgrupacio(PeriodeUnitat.MES);
        widget.setIndicadorsInfo(List.of(info1, info2));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        when(fetRepository.getValorSimpleAgregatRaw(any(), any(), any(), any(), argThat(ia -> ia != null && "IND1".equals(ia.getIndicadorCodi())), any())).thenReturn(new java.math.BigDecimal("25"));
        when(fetRepository.getValorSimpleAgregatRaw(any(), any(), any(), any(), argThat(ia -> ia != null && "IND2".equals(ia.getIndicadorCodi())), any())).thenReturn(new java.math.BigDecimal("75"));

        InformeWidgetGraficItem result = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);

        assertThat(result.getDades()).hasSize(2);
        assertThat(result.getDades().get(0)).containsEntry("label", "col1").containsEntry("value", 25.0);
        assertThat(result.getDades().get(1)).containsEntry("label", "col2").containsEntry("value", 75.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: PIE_CHART amb VARIS_INDICADORS buit retorna [] i conserva 0.0 real")
    void getDadesWidgetGrafic_pieChartVarisIndicadorsBuitIZeroReal_retornaBuitOZeroReal() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity ind1 = new IndicadorEntity();
        ind1.setCodi("IND1");
        IndicadorTaulaEntity info1 = new IndicadorTaulaEntity();
        info1.setIndicador(ind1);
        info1.setAgregacio(TableColumnsEnum.SUM);
        info1.setTitol("Ind 1");

        IndicadorEntity ind2 = new IndicadorEntity();
        ind2.setCodi("IND2");
        IndicadorTaulaEntity info2 = new IndicadorTaulaEntity();
        info2.setIndicador(ind2);
        info2.setAgregacio(TableColumnsEnum.SUM);
        info2.setTitol("Ind 2");

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widget.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widget.setIndicadorsInfo(List.of(info1, info2));
        dashboardItem.setWidget(widget);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        // Rang buit -> ambdós null -> []
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), any(), any())).thenReturn(null);
        InformeWidgetGraficItem emptyResult = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(emptyResult.getDades()).isEmpty();

        // Fets reals a 0 -> preserva 0.0
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND1".equals(ia.getIndicadorCodi())), any())).thenReturn("0");
        when(fetRepository.getValorSimpleAgregatNullable(any(), any(), any(), any(), argThat(ia -> ia != null && "IND2".equals(ia.getIndicadorCodi())), any())).thenReturn(null);
        InformeWidgetGraficItem zeroResult = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(zeroResult.getDades()).hasSize(1);
        assertThat(zeroResult.getDades().get(0)).containsEntry("label", "col1").containsEntry("value", 0.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: PIE_CHART PERCENTAGE amb fórmula negativa exclou negatius abans del denominador (mai > 100%)")
    void getDadesWidgetGrafic_pieChartPercentageAmbNegatius_normalitzaSobrePositius() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);

        IndicadorEntity ind1 = new IndicadorEntity();
        ind1.setCodi("POS1");
        IndicadorTaulaEntity info1 = new IndicadorTaulaEntity();
        info1.setIndicador(ind1);
        info1.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info1.setTitol("Pos 1");

        IndicadorEntity ind2 = new IndicadorEntity();
        ind2.setCodi("NEG_FORMULA");
        IndicadorTaulaEntity info2 = new IndicadorTaulaEntity();
        info2.setIndicador(ind2);
        info2.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info2.setTitol("Neg");

        EstadisticaGraficWidgetEntity widgetVaris = new EstadisticaGraficWidgetEntity();
        widgetVaris.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widgetVaris.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widgetVaris.setIndicadorsInfo(List.of(info1, info2));
        dashboardItem.setWidget(widgetVaris);

        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        when(fetRepository.getValorSimpleAgregatRaw(any(), any(), any(), any(), argThat(ia -> ia != null && "POS1".equals(ia.getIndicadorCodi())), any())).thenReturn(new java.math.BigDecimal("100"));
        when(fetRepository.getValorSimpleAgregatRaw(any(), any(), any(), any(), argThat(ia -> ia != null && "NEG_FORMULA".equals(ia.getIndicadorCodi())), any())).thenReturn(new java.math.BigDecimal("-20"));

        InformeWidgetGraficItem resVaris = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(resVaris.getDades()).hasSize(1);
        assertThat(resVaris.getDades().get(0)).containsEntry("label", "col1").containsEntry("value", 100.0);

        // PIE_CHART + UN_INDICADOR_AMB_DESCOMPOSICIO + PERCENTAGE amb fórmula negativa i grup null
        DimensioEntity dim = new DimensioEntity();
        dim.setCodi("dept");
        dim.setNom("Departament");
        EstadisticaGraficWidgetEntity widgetDesc = new EstadisticaGraficWidgetEntity();
        widgetDesc.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widgetDesc.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        widgetDesc.setDescomposicioDimensio(dim);
        widgetDesc.setIndicadorsInfo(List.of(info1));
        dashboardItem.setWidget(widgetDesc);

        when(fetRepository.getValorsGraficUnIndicadorAmbDescomposicioRaw(any(), any(), any(), any(),
                argThat(ia -> ia != null && TableColumnsEnum.SUM.equals(ia.getAgregacio())), eq("dept"), any()))
            .thenReturn(Arrays.asList(
                new AbstractMap.SimpleImmutableEntry<>("A", new java.math.BigDecimal("60")),
                new AbstractMap.SimpleImmutableEntry<>("B", new java.math.BigDecimal("40")),
                new AbstractMap.SimpleImmutableEntry<>("C", new java.math.BigDecimal("-200")),
                new AbstractMap.SimpleImmutableEntry<>(null, new java.math.BigDecimal("50"))));

        InformeWidgetGraficItem resDesc = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(resDesc.getDades()).hasSize(2);
        assertThat(resDesc.getDades().get(0)).containsEntry("label", "A").containsEntry("value", 60.0);
        assertThat(resDesc.getDades().get(1)).containsEntry("label", "B").containsEntry("value", 40.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic: PIE_CHART PERCENTAGE amb valors fraccionaris petits (< 0.005) calcula sobre BigDecimal brut sense col·lapsar a 0%")
    void getDadesWidgetGrafic_pieChartPercentageValorsPetits_calculaSobreBigDecimalBrut() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);
        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        IndicadorEntity ind1 = new IndicadorEntity();
        ind1.setCodi("S1");
        IndicadorTaulaEntity info1 = new IndicadorTaulaEntity();
        info1.setIndicador(ind1);
        info1.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info1.setTitol("S1");

        IndicadorEntity ind2 = new IndicadorEntity();
        ind2.setCodi("S2");
        IndicadorTaulaEntity info2 = new IndicadorTaulaEntity();
        info2.setIndicador(ind2);
        info2.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info2.setTitol("S2");

        IndicadorEntity ind3 = new IndicadorEntity();
        ind3.setCodi("S3");
        IndicadorTaulaEntity info3 = new IndicadorTaulaEntity();
        info3.setIndicador(ind3);
        info3.setAgregacio(TableColumnsEnum.PERCENTAGE);
        info3.setTitol("S3");

        // 1. VARIS_INDICADORS: 0.004, 0.004, 0.004 -> 33.33% cadascun (no 0.00%)
        EstadisticaGraficWidgetEntity widgetVaris = new EstadisticaGraficWidgetEntity();
        widgetVaris.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widgetVaris.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widgetVaris.setIndicadorsInfo(List.of(info1, info2, info3));
        dashboardItem.setWidget(widgetVaris);

        when(fetRepository.getValorSimpleAgregatRaw(any(), any(), any(), any(), any(), any()))
            .thenReturn(new java.math.BigDecimal("0.004"));

        InformeWidgetGraficItem resVaris = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(resVaris.getDades()).hasSize(3);
        assertThat(resVaris.getDades().get(0)).containsEntry("label", "col1").containsEntry("value", 33.33);
        assertThat(resVaris.getDades().get(1)).containsEntry("label", "col2").containsEntry("value", 33.33);
        assertThat(resVaris.getDades().get(2)).containsEntry("label", "col3").containsEntry("value", 33.33);

        // 2. UN_INDICADOR_AMB_DESCOMPOSICIO: 0.004, 0.004, 0.004 -> 33.33% cadascun
        DimensioEntity dim = new DimensioEntity();
        dim.setCodi("dept");
        dim.setNom("Departament");
        EstadisticaGraficWidgetEntity widgetDesc = new EstadisticaGraficWidgetEntity();
        widgetDesc.setTipusGrafic(TipusGraficEnum.PIE_CHART);
        widgetDesc.setTipusDades(TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);
        widgetDesc.setDescomposicioDimensio(dim);
        widgetDesc.setIndicadorsInfo(List.of(info1));
        dashboardItem.setWidget(widgetDesc);

        when(fetRepository.getValorsGraficUnIndicadorAmbDescomposicioRaw(any(), any(), any(), any(),
                argThat(ia -> ia != null && TableColumnsEnum.SUM.equals(ia.getAgregacio())), eq("dept"), any()))
            .thenReturn(Arrays.asList(
                new AbstractMap.SimpleImmutableEntry<>("A", new java.math.BigDecimal("0.004")),
                new AbstractMap.SimpleImmutableEntry<>("B", new java.math.BigDecimal("0.004")),
                new AbstractMap.SimpleImmutableEntry<>("C", new java.math.BigDecimal("0.004"))));

        InformeWidgetGraficItem resDesc = (InformeWidgetGraficItem) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null);
        assertThat(resDesc.getDades()).hasSize(3);
        assertThat(resDesc.getDades().get(0)).containsEntry("label", "A").containsEntry("value", 33.33);
        assertThat(resDesc.getDades().get(1)).containsEntry("label", "B").containsEntry("value", 33.33);
        assertThat(resDesc.getDades().get(2)).containsEntry("label", "C").containsEntry("value", 33.33);
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb VARIS_INDICADORS d'una sola columna etiqueta per indicador i no per temps")
    void filesToSeries_pieChartVarisIndicadorsUnaColumna_etiquetaPerIndicador() {
        List<Map<String, String>> files = List.of(filaSerie("agrupacio", "Total", "col1", "42"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.PIE_CHART, TipusGraficDataEnum.VARIS_INDICADORS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("label", "col1").containsEntry("value", 42.0);
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb MAX aplica el màxim i omet valors negatius")
    void filesToSeries_pieChartAmbMaxIValorsNegatius_aplicaMaxIOmetNegatius() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "2026/01", "descomposicio", "A", "ind", "100"),
            filaSerie("agrupacio", "2026/02", "descomposicio", "A", "ind", "120"),
            filaSerie("agrupacio", "2026/03", "descomposicio", "A", "ind", "110"),
            filaSerie("agrupacio", "2026/01", "descomposicio", "B", "ind", "-5"),
            filaSerie("agrupacio", "2026/01", "descomposicio", null, "ind", null));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.PIE_CHART,
            TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, List.of(TableColumnsEnum.MAX));

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("label", "A").containsEntry("value", 120.0);
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART amb DOS_INDICADORS descarta files amb value null i max 0.0 (mescla MAX + SUM)")
    void filesToSeries_gaugeDosIndicadorsValueNullIMaxZero_descartaFila() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "2026/01", "col1", null, "col2", "0"),
            filaSerie("agrupacio", "2026/02", "col1", "30", "col2", "100"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.DOS_INDICADORS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("value", 30.0).containsEntry("max", 100.0);
    }

    @Test
    @DisplayName("filesToSeries: GAUGE_CHART amb VARIS_INDICADORS (2+ columnes) retorna {value}")
    void filesToSeries_gaugeVarisIndicadorsDosColumnes_retornaValue() {
        List<Map<String, String>> files = List.of(filaSerie("agrupacio", "2026/01", "col1", "10", "col2", "15"));

        List<Map<String, Object>> result = invocaFilesToSeries(files, TipusGraficEnum.GAUGE_CHART, TipusGraficDataEnum.VARIS_INDICADORS);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsOnlyKeys("value").containsEntry("value", 25.0);
    }

    @Test
    @DisplayName("filesToSeries: BAR_CHART amb descomposicio null (període buit) preserva buit per MAX i posa 0.0 per SUM/PERCENTAGE")
    void filesToSeries_barChartDescomposicioNull_mantéPeriodeSenseSerieNull() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", "2026/01", "descomposicio", "Web", "ind", "10"),
            filaSerie("agrupacio", "2026/02", "descomposicio", null, "ind", null));

        // Agregació que ignora dies sense dades (MAX): període buit sense clau de sèrie (null al front)
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resultMax = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.BAR_CHART,
            TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, List.of(TableColumnsEnum.MAX));

        assertThat(resultMax).hasSize(2);
        assertThat(resultMax.get(0)).containsEntry("agrupacio", "2026/01").containsEntry("Web", 10.0);
        assertThat(resultMax.get(1)).containsOnlyKeys("agrupacio").containsEntry("agrupacio", "2026/02");

        // Agregacions zero-fill (SUM / PERCENTAGE): totes les sèries s'inicialitzen a 0.0 en períodes inactius
        List<Map<String, String>> multiFiles = Arrays.asList(
            filaSerie("agrupacio", "2026/01", "descomposicio", "IT", "ind", "20"),
            filaSerie("agrupacio", "2026/02", "descomposicio", "RRHH", "ind", "15"),
            filaSerie("agrupacio", "2026/03", "descomposicio", "IT", "ind", "30"),
            filaSerie("agrupacio", "2026/04", "descomposicio", null, "ind", null));

        for (TableColumnsEnum ag : List.of(TableColumnsEnum.SUM, TableColumnsEnum.PERCENTAGE)) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> resultSum = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
                consultaEstadisticaHelper, "filesToSeries", multiFiles, TipusGraficEnum.LINE_CHART,
                TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, List.of(ag));

            assertThat(resultSum).hasSize(4);
            assertThat(resultSum.get(0)).containsEntry("agrupacio", "2026/01").containsEntry("IT", 20.0).containsEntry("RRHH", 0.0);
            assertThat(resultSum.get(1)).containsEntry("agrupacio", "2026/02").containsEntry("IT", 0.0).containsEntry("RRHH", 15.0);
            assertThat(resultSum.get(2)).containsEntry("agrupacio", "2026/03").containsEntry("IT", 30.0).containsEntry("RRHH", 0.0);
            assertThat(resultSum.get(3)).containsEntry("agrupacio", "2026/04").containsEntry("IT", 0.0).containsEntry("RRHH", 0.0);
        }

        // Agregació AVERAGE preserva buits (sense 0.0 fals)
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> resultAvg = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", multiFiles, TipusGraficEnum.LINE_CHART,
            TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, List.of(TableColumnsEnum.AVERAGE));

        assertThat(resultAvg).hasSize(4);
        assertThat(resultAvg.get(0)).containsOnlyKeys("agrupacio", "IT").containsEntry("IT", 20.0);
        assertThat(resultAvg.get(1)).containsOnlyKeys("agrupacio", "RRHH").containsEntry("RRHH", 15.0);
        assertThat(resultAvg.get(3)).containsOnlyKeys("agrupacio");
    }

    @Test
    @DisplayName("filesToSeries: groupByAndMapToSeries detecta el tipus d'ordenació a partir del primer agrupacio no nul i no propaga sèries de files amb agrupacio nul")
    void filesToSeries_groupByAndMapToSeriesAmbPrimeraFilaAgrupacioNull_ordenaCorrectamentPerData() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", null, "descomposicio", "Orfe", "ind", "5"),
            filaSerie("agrupacio", "10/01/2026", "descomposicio", "IT", "ind", "20"),
            filaSerie("agrupacio", "2/01/2026", "descomposicio", "IT", "ind", "10"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.LINE_CHART,
            TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO, List.of(TableColumnsEnum.SUM));

        assertThat(result).extracting(r -> r.get("agrupacio")).containsExactly("2/01/2026", "10/01/2026");
        assertThat(result.get(0)).containsOnlyKeys("agrupacio", "IT").containsEntry("IT", 10.0);
        assertThat(result.get(1)).containsOnlyKeys("agrupacio", "IT").containsEntry("IT", 20.0);
    }

    @Test
    @DisplayName("applyFilesFilterSortLimit: FIRST_SEEN/LAST_SEEN no s'amaguen amb amagarFilesZero i s'ordenen cronològicament")
    void applyFilesFilterSortLimit_firstSeenLastSeen_noSamaguenIOrdenenCronologicament() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setAmagarFilesZero(true);
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(OrdreDireccioEnum.ASC);
        IndicadorTaulaEntity colData = new IndicadorTaulaEntity();
        colData.setAgregacio(TableColumnsEnum.FIRST_SEEN);
        IndicadorTaulaEntity colDiff = new IndicadorTaulaEntity();
        colDiff.setAgregacio(TableColumnsEnum.DIFFERENCE);
        widget.setColumnes(List.of(colData, colDiff));

        List<Map<String, String>> files = List.of(
            fila("G_SenseDades", null, "0"),
            fila("G_Feb", "15/02/2026", "0"),
            fila("G_Gen", "05/01/2026", "0"),
            fila("G_Mar", "20/03/2026", "0")
        );

        List<Map<String, String>> result = ConsultaEstadisticaHelper.applyFilesFilterSortLimit(files, widget);

        assertThat(result).extracting(row -> row.get("agrupacio"))
            .containsExactly("G_Gen", "G_Feb", "G_Mar");
    }

    @Test
    @DisplayName("calculateCanviPercentual: sempre formata amb punt decimal (Locale.ENGLISH) fins i tot en JVM ca-ES")
    void calculateCanviPercentual_enLocaleCatala_formataAmbPuntDecimal() {
        Locale previousLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ca-ES"));

            IndicadorEntity indicador = new IndicadorEntity();
            indicador.setCodi("IND");
            IndicadorTaulaEntity info = new IndicadorTaulaEntity();
            info.setIndicador(indicador);
            info.setAgregacio(TableColumnsEnum.SUM);
            EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
            widget.setCompararPeriodeAnterior(true);
            widget.setIndicadorInfo(info);

            when(indicadorRepository.findByCodiAndEntornAppId("IND", 1L)).thenReturn(Optional.of(indicador));
            when(fetRepository.getValorSimpleAgregat(eq(1L), any(), any(), any(), any(), any())).thenReturn("100");

            PeriodeResolverHelper.PeriodeDates periodePrevi = PeriodeResolverHelper.PeriodeDates.builder()
                .start(LocalDate.of(2026, 1, 1))
                .end(LocalDate.of(2026, 1, 31))
                .build();

            String canvi = ReflectionTestUtils.invokeMethod(
                consultaEstadisticaHelper, "calculateCanviPercentual",
                widget, "150", periodePrevi, 1L, null, null);

            assertThat(canvi).isEqualTo("50.00");
        } finally {
            Locale.setDefault(previousLocale);
        }
    }

    @Test
    @DisplayName("filesToSeries: PIE_CHART amb VARIS_INDICADORS i fila pre-agregada DIFFERENCE conserva el valor i no el posa a zero")
    void filesToSeries_pieVarisIndicadorsDifferenceUnicaFila_conservaValor() {
        List<Map<String, String>> files = List.of(filaSerie("agrupacio", "Total", "col1", "25", "col2", "10"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> result = (List<Map<String, Object>>) ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "filesToSeries", files, TipusGraficEnum.PIE_CHART,
            TipusGraficDataEnum.VARIS_INDICADORS, List.of(TableColumnsEnum.DIFFERENCE, TableColumnsEnum.DIFFERENCE));

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).containsEntry("label", "col1").containsEntry("value", 25.0);
        assertThat(result.get(1)).containsEntry("label", "col2").containsEntry("value", 10.0);
    }

    @Test
    @DisplayName("resolveIndicadorInfoPerRol: amb DOS_INDICADORS i [MAXIM, rol=null] resol VALOR a la fila no-MAXIM i retorna null si només hi ha MAXIM")
    void resolveIndicadorInfoPerRol_dosIndicadorsMaximPrimerIRolNull_noConfonMaximAmbValor() {
        IndicadorEntity indValor = new IndicadorEntity();
        indValor.setCodi("IND_VALOR");
        IndicadorEntity indMaxim = new IndicadorEntity();
        indMaxim.setCodi("IND_MAXIM");

        IndicadorTaulaEntity filaMaxim = new IndicadorTaulaEntity();
        filaMaxim.setRol(IndicadorRolEnum.MAXIM);
        filaMaxim.setIndicador(indMaxim);

        IndicadorTaulaEntity filaValorSenseRol = new IndicadorTaulaEntity();
        filaValorSenseRol.setRol(null);
        filaValorSenseRol.setIndicador(indValor);

        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widget.setIndicadorsInfo(List.of(filaMaxim, filaValorSenseRol));

        IndicadorTaulaEntity resoltValor = ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveIndicadorInfoPerRol", widget, IndicadorRolEnum.VALOR);
        IndicadorTaulaEntity resoltMaxim = ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveIndicadorInfoPerRol", widget, IndicadorRolEnum.MAXIM);

        assertThat(resoltValor).isSameAs(filaValorSenseRol);
        assertThat(resoltMaxim).isSameAs(filaMaxim);

        // Si només existeix MAXIM, no ha de caure mai a retornar MAXIM com a VALOR
        widget.setIndicadorsInfo(List.of(filaMaxim));
        IndicadorTaulaEntity resoltValorNomesMaxim = ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "resolveIndicadorInfoPerRol", widget, IndicadorRolEnum.VALOR);
        assertThat(resoltValorNomesMaxim).isNull();
    }

    @Test
    @DisplayName("filesToSeries: BAR_CHART agrupat per dimensió descarta files amb agrupacio null")
    void filesToSeries_barChartAgrupacioNull_descartaFila() {
        List<Map<String, String>> files = Arrays.asList(
            filaSerie("agrupacio", null, "IND", null),
            filaSerie("agrupacio", "RRHH", "IND", "100"));

        List<Map<String, Object>> result = invocaFilesToSeries(
            files, TipusGraficEnum.BAR_CHART, TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("agrupacio", "RRHH").containsEntry("IND", 100.0);
    }

    @Test
    @DisplayName("getDadesWidgetGrafic i getDadesWidgetTaula: elements null o indicadorMax sense indicador llancen ReportGenerationException i no NPE")
    void getDadesWidget_elementsNullOIndicadorMaxNull_llancaReportGenerationException() {
        DashboardItemEntity dashboardItem = new DashboardItemEntity();
        dashboardItem.setId(1L);
        dashboardItem.setEntornId(1L);
        DadesComunsWidgetConsulta dadesComuns = DadesComunsWidgetConsulta.builder()
            .entornAppId(1L).entornCodi("DEV")
            .periodeDates(new PeriodeResolverHelper.PeriodeDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31)))
            .build();

        // 1. DOS_INDICADORS amb fila MAXIM present però indicador == null -> ReportGenerationException
        IndicadorEntity indValor = new IndicadorEntity();
        indValor.setCodi("IND_VALOR");
        IndicadorTaulaEntity infoValor = new IndicadorTaulaEntity();
        infoValor.setRol(IndicadorRolEnum.VALOR);
        infoValor.setIndicador(indValor);
        infoValor.setAgregacio(TableColumnsEnum.SUM);
        IndicadorTaulaEntity infoMaxSenseInd = new IndicadorTaulaEntity();
        infoMaxSenseInd.setRol(IndicadorRolEnum.MAXIM);
        infoMaxSenseInd.setIndicador(null);
        infoMaxSenseInd.setAgregacio(TableColumnsEnum.SUM);

        EstadisticaGraficWidgetEntity widgetDos = new EstadisticaGraficWidgetEntity();
        widgetDos.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        widgetDos.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        widgetDos.setIndicadorsInfo(List.of(infoValor, infoMaxSenseInd));
        dashboardItem.setWidget(widgetDos);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null))
            .isInstanceOf(ReportGenerationException.class);

        // 2. VARIS_INDICADORS amb element null dins indicadorsInfo -> ReportGenerationException
        EstadisticaGraficWidgetEntity widgetVaris = new EstadisticaGraficWidgetEntity();
        widgetVaris.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        widgetVaris.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        widgetVaris.setIndicadorsInfo(Arrays.asList(infoValor, null));
        dashboardItem.setWidget(widgetVaris);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetGrafic", dashboardItem, dadesComuns, null, null))
            .isInstanceOf(ReportGenerationException.class);

        // 3. TAULA amb element null dins columnes -> ReportGenerationException
        DimensioEntity dim = new DimensioEntity();
        dim.setCodi("dept");
        EstadisticaTaulaWidgetEntity widgetTaula = new EstadisticaTaulaWidgetEntity();
        widgetTaula.setDimensioAgrupacio(dim);
        widgetTaula.setColumnes(Arrays.asList(infoValor, null));
        dashboardItem.setWidget(widgetTaula);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
            consultaEstadisticaHelper, "getDadesWidgetTaula", dashboardItem, dadesComuns, null, null))
            .isInstanceOf(ReportGenerationException.class);
    }

    @Test
    @DisplayName("toDouble i parseNumericValue: descarten NaN, Infinity i -Infinity retornant null")
    void parseNumericValueIToDouble_valorsNoFinits_retornenNull() {
        for (String nonFinite : List.of("NaN", "Infinity", "-Infinity", " Infinity ")) {
            Double d = ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "toDouble", nonFinite);
            Double p = ReflectionTestUtils.invokeMethod(ConsultaEstadisticaHelper.class, "parseNumericValue", nonFinite);
            assertThat(d).isNull();
            assertThat(p).isNull();
        }
        assertThat((Double) ReflectionTestUtils.invokeMethod(consultaEstadisticaHelper, "toDouble", "42.5")).isEqualTo(42.5);
        assertThat((Double) ReflectionTestUtils.invokeMethod(ConsultaEstadisticaHelper.class, "parseNumericValue", "42.5")).isEqualTo(42.5);
    }
}
