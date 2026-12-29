package es.caib.comanda.estadistica.persist.repository;

import es.caib.comanda.ms.logic.intf.exception.ReportGenerationException;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.persist.repository.dialect.FetRepositoryDialect;
import es.caib.comanda.estadistica.persist.repository.dialect.FetRepositoryDialectFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import javax.persistence.EntityManager;
import javax.persistence.Query;
import java.time.LocalDate;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FetRepositoryCustomImplTest {

    @Mock
    private EntityManager entityManager;
    @Mock
    private Query query;
    @Mock
    private FetRepositoryDialectFactory dialectFactory;
    @Mock
    private FetRepositoryDialect dialect;

    private FetRepositoryCustomImpl repository;

    @BeforeEach
    void setUp() {
        repository = new FetRepositoryCustomImpl(dialectFactory);
        ReflectionTestUtils.setField(repository, "entityManager", entityManager);
        when(dialectFactory.getDialect()).thenReturn(dialect);
        when(dialect.getSimpleQuery(any(), any(), any())).thenReturn("select 1");
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);
    }

    private String valorSimple(TableColumnsEnum agregacio, Object resultat) {
        when(query.getSingleResult()).thenReturn(resultat);
        IndicadorAgregacio ia = IndicadorAgregacio.builder().indicadorCodi("IND").agregacio(agregacio).build();
        return repository.getValorSimpleAgregat(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, null);
    }

    @Test
    void getValorSimpleAgregat_maxSenseDades_retornaNull() {
        assertNull(valorSimple(TableColumnsEnum.MAX, null));
    }

    @ParameterizedTest
    @EnumSource(value = TableColumnsEnum.class, names = {"AVERAGE", "MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE", "FIRST_SEEN", "LAST_SEEN"})
    void getValorSimpleAgregat_agregacionsSenseValorPerDefecte_retornenNull(TableColumnsEnum agregacio) {
        assertNull(valorSimple(agregacio, null));
    }

    @Test
    void getValorSimpleAgregat_sumSenseDades_retornaZero() {
        assertEquals("0", valorSimple(TableColumnsEnum.SUM, null));
    }

    private String valorSimpleNullable(TableColumnsEnum agregacio, Object resultat) {
        when(query.getSingleResult()).thenReturn(resultat);
        IndicadorAgregacio ia = IndicadorAgregacio.builder().indicadorCodi("IND").agregacio(agregacio).build();
        return repository.getValorSimpleAgregatNullable(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, null);
    }

    @Test
    void getValorSimpleAgregatNullable_sumSenseDades_retornaNull() {
        assertNull(valorSimpleNullable(TableColumnsEnum.SUM, null));
    }

    @Test
    void getValorSimpleAgregatNullable_sumAmbFetZero_retornaZero() {
        assertEquals("0", valorSimpleNullable(TableColumnsEnum.SUM, java.math.BigDecimal.ZERO));
        assertEquals("0", valorSimpleNullable(TableColumnsEnum.SUM, 0.0));
    }

    @Test
    void getValorSimpleAgregatNullable_sumAmbValor_retornaValorFormatejat() {
        assertEquals("42", valorSimpleNullable(TableColumnsEnum.SUM, 42));
    }

    private IndicadorAgregacio finalAgregacio() {
        return IndicadorAgregacio.builder().indicadorCodi("IND").agregacio(TableColumnsEnum.FINAL).build();
    }

    @Test
    void getValorsGraficUnIndicador_valorBuit_noLlancaExcepcioIConservaAgrupacio() {
        when(dialect.getGraficUnIndicadorQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{"2026-01", null}));
        List<Map<String, String>> res = repository.getValorsGraficUnIndicador(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), finalAgregacio(), PeriodeUnitat.MES, null);
        assertEquals(1, res.size());
        assertEquals("2026-01", res.get(0).get("agrupacio"));
        assertNull(res.get(0).get("IND"));
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicioTemporal_valorBuit_noLlancaExcepcioIConservaAgrupacio() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(any(), any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{"2026-01", "D1", null}));
        List<Map<String, String>> res = repository.getValorsGraficUnIndicadorAmbDescomposicio(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), finalAgregacio(), "DIM", PeriodeUnitat.MES, null);
        assertEquals(1, res.size());
        assertEquals("2026-01", res.get(0).get("agrupacio"));
        assertEquals("D1", res.get(0).get("descomposicio"));
        assertNull(res.get(0).get("IND"));
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicio_valorBuit_noLlancaExcepcioIConservaAgrupacio() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{"D1", null}));
        List<Map<String, String>> res = repository.getValorsGraficUnIndicadorAmbDescomposicio(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), finalAgregacio(), "DIM", null);
        assertEquals(1, res.size());
        assertEquals("D1", res.get(0).get("agrupacio"));
        assertNull(res.get(0).get("IND"));
    }

    private IndicadorAgregacio indicador(String codi, TableColumnsEnum agregacio) {
        return IndicadorAgregacio.builder().indicadorCodi(codi).agregacio(agregacio).build();
    }

    @ParameterizedTest
    @EnumSource(value = TableColumnsEnum.class, names = {"MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE"})
    @SuppressWarnings("unchecked")
    void getValorsTaulaAgregat_percentageAmbNovaAgregacioSenseSum_mantéPercentageEnSqlICalculaPropiTotal(TableColumnsEnum agregacio) throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 30.0, -10.0},
                new Object[]{"G2", 70.0, null}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.PERCENTAGE),
                indicador("IND", agregacio)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        ArgumentCaptor<List<IndicadorAgregacio>> captor = ArgumentCaptor.forClass(List.class);
        verify(dialect).getTaulaQuery(any(), captor.capture(), any(), any());
        assertEquals(2, captor.getValue().size());
        assertEquals(TableColumnsEnum.PERCENTAGE, captor.getValue().get(0).getAgregacio());
        assertEquals(agregacio, captor.getValue().get(1).getAgregacio());

        assertEquals(2, res.size());
        assertEquals("30", res.get(0).get("col1"));
        assertEquals("-10", res.get(0).get("col2"));
        assertEquals("70", res.get(1).get("col1"));
        assertNull(res.get(1).get("col2"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getValorsTaulaAgregat_maxSumPercentage_calculaPercentageSobreSumINoSobreMax() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 10.0, 25.0},
                new Object[]{"G2", 90.0, 75.0}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.MAX),
                indicador("IND", TableColumnsEnum.SUM),
                indicador("IND", TableColumnsEnum.PERCENTAGE)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        ArgumentCaptor<List<IndicadorAgregacio>> captor = ArgumentCaptor.forClass(List.class);
        verify(dialect).getTaulaQuery(any(), captor.capture(), any(), any());
        assertEquals(2, captor.getValue().size());
        assertEquals(TableColumnsEnum.MAX, captor.getValue().get(0).getAgregacio());
        assertEquals(TableColumnsEnum.SUM, captor.getValue().get(1).getAgregacio());

        assertEquals(2, res.size());
        assertEquals("25", res.get(0).get("col3"));
        assertEquals("75", res.get(1).get("col3"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getValorsTaulaAgregat_averageSumPercentage_calculaPercentageSobreSumINoSobreAverage() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 10.0, 25.0},
                new Object[]{"G2", 90.0, 75.0}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.AVERAGE),
                indicador("IND", TableColumnsEnum.SUM),
                indicador("IND", TableColumnsEnum.PERCENTAGE)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        ArgumentCaptor<List<IndicadorAgregacio>> captor = ArgumentCaptor.forClass(List.class);
        verify(dialect).getTaulaQuery(any(), captor.capture(), any(), any());
        assertEquals(2, captor.getValue().size());
        assertEquals(TableColumnsEnum.AVERAGE, captor.getValue().get(0).getAgregacio());
        assertEquals(TableColumnsEnum.SUM, captor.getValue().get(1).getAgregacio());

        assertEquals(2, res.size());
        assertEquals("25", res.get(0).get("col3"));
        assertEquals("75", res.get(1).get("col3"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getValorsTaulaAgregat_percentageAmbSum_exclouPercentageDeSqlICalculaSobreSum() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 100.0},
                new Object[]{"G2", 300.0}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.PERCENTAGE),
                indicador("IND", TableColumnsEnum.SUM)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        ArgumentCaptor<List<IndicadorAgregacio>> captor = ArgumentCaptor.forClass(List.class);
        verify(dialect).getTaulaQuery(any(), captor.capture(), any(), any());
        assertEquals(1, captor.getValue().size());
        assertEquals(TableColumnsEnum.SUM, captor.getValue().get(0).getAgregacio());

        assertEquals(2, res.size());
        assertEquals("25", res.get(0).get("col1"));
        assertEquals("75", res.get(1).get("col1"));
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicioTemporal_descomposicioNull_preservaNullINoCadenaNull() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(any(), any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Collections.singletonList(new Object[]{"2026/01", null, null}));

        List<Map<String, String>> res = repository.getValorsGraficUnIndicadorAmbDescomposicio(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), finalAgregacio(), "DIM", PeriodeUnitat.MES, null);

        assertEquals(1, res.size());
        assertEquals("2026/01", res.get(0).get("agrupacio"));
        assertNull(res.get(0).get("descomposicio"));
        assertNull(res.get(0).get("IND"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void getValorsTaulaAgregat_dosPercentatgesIdenticsSenseSum_calculaAmbdosCorrectament() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 25.0, 25.0},
                new Object[]{"G2", 75.0, 75.0}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.PERCENTAGE),
                indicador("IND", TableColumnsEnum.PERCENTAGE)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        assertEquals("25", res.get(0).get("col1"));
        assertEquals("25", res.get(0).get("col2"));
        assertEquals("75", res.get(1).get("col1"));
        assertEquals("75", res.get(1).get("col2"));
    }

    @Test
    void getValorSimpleAgregat_sqlDateILocalDate_formataComDdMmYyyy() {
        assertEquals("15/03/2026", valorSimple(TableColumnsEnum.FIRST_SEEN, java.sql.Date.valueOf(LocalDate.of(2026, 3, 15))));
        assertEquals("15/03/2026", valorSimple(TableColumnsEnum.LAST_SEEN, LocalDate.of(2026, 3, 15)));
    }

    @Test
    void getValorSimpleAgregat_zeroNegatiu_normalitzaAZero() {
        assertEquals("0", valorSimple(TableColumnsEnum.DIFFERENCE, -0.001));
    }

    @Test
    void getValorsTaulaAgregat_percentatgeAmbTotalZeroIPreservacioOrdre_retornaZeroIOrdreOriginal() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 50.0},
                new Object[]{"G2", -50.0}
        ));

        List<IndicadorAgregacio> cols = Collections.singletonList(indicador("IND", TableColumnsEnum.PERCENTAGE));
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        assertEquals("0", res.get(0).get("col1"));
        assertEquals("0", res.get(1).get("col1"));
        assertEquals(List.of("agrupacio", "col1"), List.copyOf(res.get(0).keySet()));
    }

    @Test
    void getValorsTaulaAgregat_errorConsulta_propagaExcepcioComACausa() {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        RuntimeException root = new IllegalStateException("fallada SQL");
        when(query.getResultList()).thenThrow(root);

        List<IndicadorAgregacio> cols = Collections.singletonList(indicador("IND", TableColumnsEnum.SUM));
        ReportGenerationException ex = org.junit.jupiter.api.Assertions.assertThrows(
                ReportGenerationException.class,
                () -> repository.getValorsTaulaAgregat(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null));
        assertEquals(root, ex.getCause());
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicio_percentageExclouGrupsDimensioNullDelDenominador() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"RRHH", 30.0},
                new Object[]{"IT", 70.0},
                new Object[]{null, 50.0}
        ));

        IndicadorAgregacio ind = indicador("IND", TableColumnsEnum.PERCENTAGE);
        List<Map<String, String>> res = repository.getValorsGraficUnIndicadorAmbDescomposicio(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ind, "DIM", null);

        assertEquals("30", res.get(0).get("IND"));
        assertEquals("70", res.get(1).get("IND"));
        assertNull(res.get(2).get("IND"));
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicioTemporal_percentageExclouDescomposicioNullDelDenominador() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(any(), any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"2026/01", "RRHH", 25.0},
                new Object[]{"2026/01", "IT", 75.0},
                new Object[]{"2026/01", null, 100.0}
        ));

        IndicadorAgregacio ind = indicador("IND", TableColumnsEnum.PERCENTAGE);
        List<Map<String, String>> res = repository.getValorsGraficUnIndicadorAmbDescomposicio(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ind, "DIM", PeriodeUnitat.MES, null);

        assertEquals("25", res.get(0).get("IND"));
        assertEquals("75", res.get(1).get("IND"));
        assertNull(res.get(2).get("IND"));
    }

    @Test
    void getValorsTaulaAgregat_percentageAmbValorsPetits_calculaSobreValorsRawSenseArrodonir() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 0.004},
                new Object[]{"G2", 0.004}
        ));

        // Dependent PERCENTAGE (amb SUM del mateix indicador): 0.004 es formata com "0" a SUM però PERCENTAGE ha de donar 50% cadascun
        List<IndicadorAgregacio> colsDependent = Arrays.asList(
                indicador("IND", TableColumnsEnum.SUM),
                indicador("IND", TableColumnsEnum.PERCENTAGE)
        );
        List<Map<String, String>> resDependent = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), colsDependent, "DIM", null);
        assertEquals("0", resDependent.get(0).get("col1"));
        assertEquals("50", resDependent.get(0).get("col2"));
        assertEquals("50", resDependent.get(1).get("col2"));

        // Independent PERCENTAGE (sense SUM)
        List<IndicadorAgregacio> colsIndependent = Collections.singletonList(indicador("IND", TableColumnsEnum.PERCENTAGE));
        List<Map<String, String>> resIndependent = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), colsIndependent, "DIM", null);
        assertEquals("50", resIndependent.get(0).get("col1"));
        assertEquals("50", resIndependent.get(1).get("col1"));
    }

    @Test
    void getValorsTaulaAgregat_percentageCancelacioDecimal_retornaZeroAmbBigDecimalIDouble() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        List<IndicadorAgregacio> cols = Collections.singletonList(indicador("IND", TableColumnsEnum.PERCENTAGE));

        // 1) [0.1, 0.2, -0.3] com BigDecimal i com Double (sense explotar a +-1.8e17)
        for (List<Object[]> rows : List.of(
                Arrays.asList(
                        new Object[]{"G1", new java.math.BigDecimal("0.1")},
                        new Object[]{"G2", new java.math.BigDecimal("0.2")},
                        new Object[]{"G3", new java.math.BigDecimal("-0.3")}),
                Arrays.asList(
                        new Object[]{"G1", 0.1d},
                        new Object[]{"G2", 0.2d},
                        new Object[]{"G3", -0.3d}),
                // 2) [0.0001, 0.0002, -0.0003] (regressió directa vs pre-ce84db47)
                Arrays.asList(
                        new Object[]{"G1", new java.math.BigDecimal("0.0001")},
                        new Object[]{"G2", new java.math.BigDecimal("0.0002")},
                        new Object[]{"G3", new java.math.BigDecimal("-0.0003")}),
                Arrays.asList(
                        new Object[]{"G1", 0.0001d},
                        new Object[]{"G2", 0.0002d},
                        new Object[]{"G3", -0.0003d})
        )) {
            when(query.getResultList()).thenReturn(rows);
            List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                    1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);
            assertEquals("0", res.get(0).get("col1"));
            assertEquals("0", res.get(1).get("col1"));
            assertEquals("0", res.get(2).get("col1"));
        }
    }

    @Test
    void getValorsTaulaAgregat_percentageCancelacioValorsGrans_noAbsorbeixUnitat() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        List<IndicadorAgregacio> cols = Collections.singletonList(indicador("IND", TableColumnsEnum.PERCENTAGE));

        // 3) [1e17, 1, -1e17]: en IEEE-754 double (1e17 + 1) - 1e17 = 0; amb BigDecimal total = 1
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", new java.math.BigDecimal("100000000000000000")},
                new Object[]{"G2", java.math.BigDecimal.ONE},
                new Object[]{"G3", new java.math.BigDecimal("-100000000000000000")}
        ));

        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        assertEquals("10000000000000000000", res.get(0).get("col1"));
        assertEquals("100", res.get(1).get("col1"));
        assertEquals("-10000000000000000000", res.get(2).get("col1"));
    }

    @Test
    void valorsNoFinitsONoNumerics_esTractenSeguramentACellFormatIPercentatges() throws Exception {
        assertNull(valorSimpleNullable(TableColumnsEnum.AVERAGE, Double.NaN));
        assertNull(valorSimpleNullable(TableColumnsEnum.AVERAGE, Double.POSITIVE_INFINITY));
        assertNull(valorSimpleNullable(TableColumnsEnum.AVERAGE, Float.NEGATIVE_INFINITY));

        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", Double.NaN},
                new Object[]{"G2", Double.POSITIVE_INFINITY},
                new Object[]{"G3", Float.NEGATIVE_INFINITY},
                new Object[]{"G4", "no-numeric"},
                new Object[]{"G5", 50.0},
                new Object[]{"G6", 50.0}
        ));

        List<IndicadorAgregacio> cols = Collections.singletonList(indicador("IND", TableColumnsEnum.PERCENTAGE));
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        assertEquals("0", res.get(0).get("col1"));
        assertEquals("0", res.get(1).get("col1"));
        assertEquals("0", res.get(2).get("col1"));
        assertEquals("0", res.get(3).get("col1"));
        assertEquals("50", res.get(4).get("col1"));
        assertEquals("50", res.get(5).get("col1"));
    }

    @Test
    void getValorsTaulaAgregat_percentageDependentAbansDeSum_preservaOrdreOriginalDeClaus() throws Exception {
        when(dialect.getTaulaQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"G1", 25.0},
                new Object[]{"G2", 75.0}
        ));

        List<IndicadorAgregacio> cols = Arrays.asList(
                indicador("IND", TableColumnsEnum.PERCENTAGE),
                indicador("IND", TableColumnsEnum.SUM)
        );
        List<Map<String, String>> res = repository.getValorsTaulaAgregat(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), cols, "DIM", null);

        assertEquals(List.of("agrupacio", "col1", "col2"), List.copyOf(res.get(0).keySet()));
        assertEquals(List.of("agrupacio", "col1", "col2"), List.copyOf(res.get(1).keySet()));
        assertEquals("25", res.get(0).get("col1"));
        assertEquals("25", res.get(0).get("col2"));
    }

    @Test
    void getValorSimpleAgregatRaw_retornaBigDecimalExacteSenseArrodonirINullPerNoFinits() {
        when(dialect.getSimpleQuery(any(), any(), any())).thenReturn("select 1");
        IndicadorAgregacio ia = indicador("IND", TableColumnsEnum.PERCENTAGE);

        when(query.getSingleResult()).thenReturn(0.004d);
        assertEquals(0, new java.math.BigDecimal("0.004").compareTo(
                repository.getValorSimpleAgregatRaw(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, null)));

        when(query.getSingleResult()).thenReturn(null);
        assertNull(repository.getValorSimpleAgregatRaw(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, null));

        when(query.getSingleResult()).thenReturn(Double.NaN);
        assertNull(repository.getValorSimpleAgregatRaw(1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, null));
    }

    @Test
    void getValorsGraficUnIndicadorAmbDescomposicioRaw_conservaPrecisioCompletaIGrupsNull() {
        when(dialect.getGraficUnIndicadorAmbDescomposicioQuery(any(), any(), any(), any())).thenReturn("select 1");
        when(query.getResultList()).thenReturn(Arrays.asList(
                new Object[]{"A", new java.math.BigDecimal("0.004")},
                new Object[]{"B", 0.004d},
                new Object[]{null, 0.008d},
                new Object[]{"C", Double.POSITIVE_INFINITY}
        ));

        IndicadorAgregacio ia = indicador("IND", TableColumnsEnum.SUM);
        List<Map.Entry<String, java.math.BigDecimal>> res = repository.getValorsGraficUnIndicadorAmbDescomposicioRaw(
                1L, LocalDate.now(), LocalDate.now(), new HashMap<>(), ia, "DIM", null);

        assertEquals(4, res.size());
        assertEquals("A", res.get(0).getKey());
        assertEquals(0, new java.math.BigDecimal("0.004").compareTo(res.get(0).getValue()));
        assertEquals("B", res.get(1).getKey());
        assertEquals(0, new java.math.BigDecimal("0.004").compareTo(res.get(1).getValue()));
        assertNull(res.get(2).getKey());
        assertEquals(0, new java.math.BigDecimal("0.008").compareTo(res.get(2).getValue()));
        assertEquals("C", res.get(3).getKey());
        assertNull(res.get(3).getValue());
    }
}
