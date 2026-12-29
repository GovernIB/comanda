package es.caib.comanda.estadistica.persist.repository.dialect;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorFormulaTermeResolt;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import org.hibernate.dialect.Oracle12cDialect;
import org.hibernate.dialect.PostgreSQL10Dialect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves ràpides (sense Docker) per validar els canvis introduïts al patch sobre
 * {@link PostgreSQLFetRepositoryDialect} i {@link OracleFetRepositoryDialect}, així com l'arrencada del
 * {@link TestEntityManagerFactoryHelper} i la selecció de dialecte de {@link FetRepositoryDialectFactory}.
 */
class FetRepositoryDialectNewAggregationsTest {

    private static Stream<FetRepositoryDialect> dialects() {
        return Stream.of(new PostgreSQLFetRepositoryDialect(), new OracleFetRepositoryDialect());
    }

    private static IndicadorAgregacio indicador(String codi, TableColumnsEnum agregacio, PeriodeUnitat unitat) {
        return IndicadorAgregacio.builder()
                .indicadorCodi(codi)
                .agregacio(agregacio)
                .unitatAgregacio(unitat)
                .build();
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_singleGroup_desambiguaAliesDuplicats(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.MAX, null),
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.DIA));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        assertTrue(sql.contains("AS max_result_visites_DIA"), sql);
        assertTrue(sql.contains("AS max_result_visites_DIA_2"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_unionAll_desambiguaAliesDuplicatsIPreservaTotesLesColumnes(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.MAX, null),
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.SUM, null));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        String typedNull = dialect instanceof PostgreSQLFetRepositoryDialect ? "CAST(NULL AS numeric)" : "CAST(NULL AS NUMBER)";
        assertTrue(sql.contains("MAX(max_result_visites_DIA) as max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(max_result_visites_DIA_2) as max_result_visites_DIA_2"), sql);
        assertTrue(sql.contains("MAX(total_sum_visites) as total_sum_visites"), sql);
        assertTrue(sql.contains(typedNull + " AS max_result_visites_DIA_2"), sql);
        assertTrue(sql.contains(typedNull + " AS total_sum_visites"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_tresBranquesUnionAll_tipaElsNullsIEsDeterminista(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, null),
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.MES),
                indicador("visites", TableColumnsEnum.FINAL, null),
                indicador("visites", TableColumnsEnum.FIRST_SEEN, null));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        String nullNum = dialect instanceof PostgreSQLFetRepositoryDialect ? "CAST(NULL AS numeric)" : "CAST(NULL AS NUMBER)";
        String nullDate = dialect instanceof PostgreSQLFetRepositoryDialect ? "CAST(NULL AS date)" : "CAST(NULL AS DATE)";
        assertTrue(sql.contains(nullNum + " AS max_result_visites_MES"), sql);
        assertTrue(sql.contains(nullNum + " AS final_result_visites_DIA"), sql);
        assertTrue(sql.contains(nullDate + " AS first_seen_visites_DIA"), sql);
        assertFalse(sql.contains(" null AS "), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficVarisIndicadors_maxMinAverageAmbUnitatSuperiorATemps_conservaAgregacioISemanticaNullSenseDividirBranques(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.MES),
                indicador("sessions", TableColumnsEnum.MIN, PeriodeUnitat.TRIMESTRE),
                indicador("clicks", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES),
                indicador("usuaris", TableColumnsEnum.SUM, PeriodeUnitat.DIA));

        String sql = dialect.getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.DIA, null);

        assertFalse(sql.contains("UNION ALL"), sql);
        assertTrue(sql.contains("MAX(sum_fets_visites_DIA) AS max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MIN(sum_fets_sessions_DIA) AS min_result_sessions_DIA"), sql);
        assertTrue(sql.contains("AVG(sum_fets_clicks_DIA) AS average_result_clicks_DIA"), sql);
        assertTrue(sql.contains("SUM(sum_fets_usuaris_DIA) AS total_sum_usuaris_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_visites_DIA AS sum_fets_visites_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_sessions_DIA AS sum_fets_sessions_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_clicks_DIA AS sum_fets_clicks_DIA"), sql);
        assertTrue(sql.contains("COALESCE(agg.sum_fets_usuaris_DIA, 0) AS sum_fets_usuaris_DIA"), sql);
    }

    @Test
    void oracleDialect_calendariSintetic_protegeixContraRangInvertit() {
        OracleFetRepositoryDialect oracle = new OracleFetRepositoryDialect();
        String sql = oracle.getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA), PeriodeUnitat.DIA, null);

        assertTrue(sql.contains("FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1)"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicadorAmbDescomposicioSenseTemps_average_generaSubconsultaAmbAvgIAlies(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorAmbDescomposicioQuery(
                null, indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES), "canal", null);

        assertTrue(sql.contains("AVG(sum_fets_visites_MES) AS average_result_visites_MES"), sql);
        assertTrue(sql.endsWith(") sub GROUP BY agrupacio ORDER BY agrupacio"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void formulaAmbMultiplesTermes_protegeixContraNullsParcialsIPreservaNullSiCapTermeExisteix(FetRepositoryDialect dialect) {
        IndicadorAgregacio formula = IndicadorAgregacio.builder()
                .indicadorCodi("NET")
                .agregacio(TableColumnsEnum.SUM)
                .termesFormula(List.of(
                        IndicadorFormulaTermeResolt.builder().indicadorCodi("A").operador(OperadorFormulaEnum.SUMA).build(),
                        IndicadorFormulaTermeResolt.builder().indicadorCodi("B").operador(OperadorFormulaEnum.RESTA).build()))
                .build();

        String sql = dialect.getSimpleQuery(null, formula, null);

        assertTrue(sql.contains("CASE WHEN"), sql);
        assertTrue(sql.contains("IS NOT NULL OR"), sql);
        assertTrue(sql.contains("COALESCE("), sql);
        assertTrue(sql.contains("ELSE NULL END"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicador_setmana_noDivideixSetmanesPerMesIUsaIsoAnualitat(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.SETMANA), PeriodeUnitat.SETMANA, null);

        assertTrue(sql.contains("iso_anualitat || '/' || LPAD("), sql);
        assertTrue(sql.contains("GROUP BY iso_anualitat, setmana ORDER BY agrupacio"), sql);
        assertFalse(sql.contains("t.trimestre, t.mes, t.setmana"), sql);
        String isoExpr = dialect instanceof PostgreSQLFetRepositoryDialect
                ? "CAST(EXTRACT(ISOYEAR FROM t.data) AS int)"
                : "TO_NUMBER(TO_CHAR(t.data, 'IYYY'))";
        assertTrue(sql.contains(isoExpr + " AS iso_anualitat"), sql);
        assertTrue(sql.contains("GROUP BY " + isoExpr + ", t.setmana"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicador_setmanaAmbDifference_projectaIsoAnualitatIManteOrdreCalendari(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.DIFFERENCE, null), PeriodeUnitat.SETMANA, null);

        assertTrue(sql.contains("iso_anualitat || '/' || LPAD("), sql);
        assertTrue(sql.contains("GROUP BY iso_anualitat, setmana ORDER BY agrupacio"), sql);
        assertTrue(sql.contains("periodes.iso_anualitat = agg.iso_anualitat"), sql);
        // L'ordre cronològic dels dies dins la setmana segueix usant anualitat (calendari), no iso_anualitat
        assertTrue(sql.contains("ORDER BY anualitat, mes, dia") || sql.contains("anualitat, mes, dia)"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicador_anyAmbUnitatSetmana_projectaAnualitatIIsoAnualitat(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.SETMANA), PeriodeUnitat.ANY, null);

        assertTrue(sql.contains("SELECT DISTINCT anualitat, iso_anualitat, setmana FROM"), sql);
        assertTrue(sql.contains("GROUP BY anualitat ORDER BY agrupacio"), sql);
        String isoExpr = dialect instanceof PostgreSQLFetRepositoryDialect
                ? "CAST(EXTRACT(ISOYEAR FROM t.data) AS int)"
                : "TO_NUMBER(TO_CHAR(t.data, 'IYYY'))";
        assertTrue(sql.contains("SELECT t.anualitat, " + isoExpr + " AS iso_anualitat, t.setmana"), sql);
        assertTrue(sql.contains("GROUP BY t.anualitat, " + isoExpr + ", t.setmana"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_senseDuplicats_manteAliesOriginals(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.MAX, null),
                indicador("visites", TableColumnsEnum.MIN, null),
                indicador("visites", TableColumnsEnum.SUM, null));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        assertTrue(sql.contains("MAX(max_result_visites_DIA) as max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(min_result_visites_DIA) as min_result_visites_DIA"), sql);
        assertFalse(sql.contains("_2"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficVarisIndicadors_singleGroup_desambiguaAliesDuplicatsICoexisteixRawFetsAmbCoalesce(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.MAX, null),
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.DIA));

        String sql = dialect.getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);

        assertTrue(sql.contains("COALESCE(agg.sum_fets_visites_DIA, 0) AS sum_fets_visites_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_visites_DIA AS raw_fets_visites_DIA"), sql);
        assertTrue(sql.contains("AS total_sum_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(raw_fets_visites_DIA) AS max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(raw_fets_visites_DIA) AS max_result_visites_DIA_2"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficVarisIndicadors_unionAll_desambiguaAliesDuplicats(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.MAX, null),
                indicador("visites", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES));

        String sql = dialect.getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);

        assertTrue(sql.contains("MAX(max_result_visites_DIA) as max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(max_result_visites_DIA_2) as max_result_visites_DIA_2"), sql);
        assertTrue(sql.contains("MAX(total_sum_visites_MES) as total_sum_visites_MES"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicador_average_noFaCoalesceAZero(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA), PeriodeUnitat.MES, null);

        assertTrue(sql.contains("AVG(sum_fets_visites_DIA) AS average_result_visites_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_visites_DIA AS sum_fets_visites_DIA"), sql);
        assertFalse(sql.contains("COALESCE("), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficVarisIndicadors_mateixIndicadorSumIAverage_coexisteixCoalesceIRawFets(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA));

        String sql = dialect.getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);

        assertTrue(sql.contains("COALESCE(agg.sum_fets_visites_DIA, 0) AS sum_fets_visites_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_visites_DIA AS raw_fets_visites_DIA"), sql);
        assertTrue(sql.contains("SUM(sum_fets_visites_DIA) AS total_sum_visites_DIA"), sql);
        assertTrue(sql.contains("AVG(raw_fets_visites_DIA) AS average_result_visites_DIA"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficUnIndicadorAmbDescomposicioAndAgrupacio_average_agregaAbansDeFerLeftJoinAmbPeriodes(FetRepositoryDialect dialect) {
        String sql = dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(
                null, indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA), "canal", PeriodeUnitat.MES, null);

        assertTrue(sql.contains("res.descomposicio AS descomposicio, res.average_result_visites_DIA AS average_result_visites_DIA"), sql);
        assertTrue(sql.contains(") agg GROUP BY anualitat, trimestre, mes, descomposicio ) res"), sql);
        assertFalse(sql.contains("COALESCE("), sql);
    }

    @ParameterizedTest
    @EnumSource(value = TableColumnsEnum.class, names = {"MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE"})
    void graficUnIndicadorAmbDescomposicioAndAgrupacio_novesAgregacions_agregaAbansDeFerLeftJoinAmbPeriodes(TableColumnsEnum agregacio) {
        for (FetRepositoryDialect dialect : List.of(new PostgreSQLFetRepositoryDialect(), new OracleFetRepositoryDialect())) {
            String sql = dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(
                    null, indicador("visites", agregacio, null), "canal", PeriodeUnitat.MES, null);

            String resultCol = agregacio.getResultAlias() + "_visites_DIA";
            assertTrue(sql.contains("res.descomposicio AS descomposicio, res." + resultCol + " AS " + resultCol), sql);
            String isoSelect = dialect instanceof PostgreSQLFetRepositoryDialect
                    ? "CAST(EXTRACT(ISOYEAR FROM t.data) AS int) AS iso_anualitat"
                    : "TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat";
            assertTrue(sql.contains("FROM ( SELECT t.anualitat, " + isoSelect + ", t.trimestre, t.mes, t.setmana, t.dia"), sql);
            assertTrue(sql.contains(") agg GROUP BY anualitat, trimestre, mes, descomposicio ) res"), sql);
            assertTrue(sql.contains("ON periodes.anualitat = res.anualitat AND periodes.trimestre = res.trimestre AND periodes.mes = res.mes"), sql);
            assertFalse(sql.contains("COALESCE("), sql);
        }
    }

    @ParameterizedTest
    @EnumSource(value = TableColumnsEnum.class, names = {"MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE"})
    void graficUnIndicadorAmbDescomposicioSenseTemps_novesAgregacions_teAliesDeSubconsulta(TableColumnsEnum agregacio) {
        for (FetRepositoryDialect dialect : List.of(new PostgreSQLFetRepositoryDialect(), new OracleFetRepositoryDialect())) {
            String sql = dialect.getGraficUnIndicadorAmbDescomposicioQuery(
                    null, indicador("visites", agregacio, null), "canal", null);

            assertTrue(sql.endsWith(") sub GROUP BY agrupacio ORDER BY agrupacio"), sql);
        }
    }

    @Test
    void testEntityManagerFactoryHelper_h2_inicialitzaISeleccionaDialecteCorrectament() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:dialect_factory_test;DB_CLOSE_DELAY=-1");
        config.setUsername("sa");
        config.setPassword("");
        config.setDriverClassName("org.h2.Driver");

        try (HikariDataSource ds = new HikariDataSource(config);
             TestEntityManagerFactoryHelper.Handle pgHandle =
                     TestEntityManagerFactoryHelper.create(ds, PostgreSQL10Dialect.class.getName());
             TestEntityManagerFactoryHelper.Handle oracleHandle =
                     TestEntityManagerFactoryHelper.create(ds, Oracle12cDialect.class.getName())) {
            assertEquals(PostgreSQLFetRepositoryDialect.class, pgHandle.dialectFactory().getDialect().getClass());
            assertEquals(OracleFetRepositoryDialect.class, oracleHandle.dialectFactory().getDialect().getClass());
        }
    }

    @Test
    void oracleDialect_usaJsonValueReturningNumberIParteixInDeMesDeMilElements() {
        OracleFetRepositoryDialect oracle = new OracleFetRepositoryDialect();
        List<String> valors = IntStream.range(0, 1005).mapToObj(i -> "V" + i).collect(Collectors.toList());
        String sql = oracle.getSimpleQuery(Map.of("organ", valors), indicador("visites", TableColumnsEnum.SUM, null), null)
                .replaceAll("\\s+", " ");

        assertTrue(sql.contains("RETURNING NUMBER"), sql);
        assertFalse(sql.contains("TO_NUMBER(JSON_VALUE("), sql);
        assertTrue(sql.contains(" OR JSON_VALUE(f.dimensions_json, '$.\"organ\"') IN ("), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void indicadorCodiAmbCaractersEspecialsILlarg_sanititzaITruncaAlies(FetRepositoryDialect dialect) {
        String longCode = "indicador-amb.punts-i-guions-" + "x".repeat(80);
        String sql = dialect.getSimpleQuery(null, indicador(longCode, TableColumnsEnum.DIFFERENCE, null), null);

        assertFalse(sql.contains("AS difference_result_indicador-"), sql);
        // Comprova que l'àlies resultat respecta el límit del motor (PG 63, Oracle 128)
        int maxLen = dialect instanceof PostgreSQLFetRepositoryDialect ? 63 : 128;
        int asIdx = sql.indexOf(" AS ");
        int fromIdx = sql.indexOf(" FROM ");
        String alias = sql.substring(asIdx + 4, fromIdx).trim();
        assertTrue(alias.length() <= maxLen, "Alias massa llarg (" + alias.length() + "): " + alias);
        assertTrue(alias.matches("[a-zA-Z0-9_]+"), "Alias invàlid: " + alias);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_codisColisionantEnSanejar_desambiguaAliesInternsIExterns(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("ind-1", TableColumnsEnum.SUM, null),
                indicador("ind_1", TableColumnsEnum.SUM, null),
                indicador("ind.1", TableColumnsEnum.SUM, null));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        assertTrue(sql.contains("AS sum_fets_ind_1,"), sql);
        assertTrue(sql.contains("AS sum_fets_ind_1_2,"), sql);
        assertTrue(sql.contains("AS sum_fets_ind_1_3 "), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1) AS total_sum_ind_1"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1_2) AS total_sum_ind_1_2"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1_3) AS total_sum_ind_1_3"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void graficVarisIndicadors_codisColisionantEnSanejarICaseInsensitive_desambiguaAliesInternsIExterns(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("ind-1", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("ind-1", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                indicador("ind_1", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("ind_1", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                indicador("IND_1", TableColumnsEnum.SUM, PeriodeUnitat.DIA));

        String sql = dialect.getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);

        assertTrue(sql.contains("COALESCE(agg.sum_fets_ind_1_DIA, 0) AS sum_fets_ind_1_DIA"), sql);
        assertTrue(sql.contains("agg.sum_fets_ind_1_DIA AS raw_fets_ind_1_DIA"), sql);
        assertTrue(sql.contains("COALESCE(agg.sum_fets_ind_1_DIA_2, 0) AS sum_fets_ind_1_DIA_2"), sql);
        assertTrue(sql.contains("agg.sum_fets_ind_1_DIA_2 AS raw_fets_ind_1_DIA_2"), sql);
        assertTrue(sql.contains("COALESCE(agg.sum_fets_IND_1_DIA_3, 0) AS sum_fets_IND_1_DIA_3"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1_DIA) AS total_sum_ind_1_DIA"), sql);
        assertTrue(sql.contains("MAX(raw_fets_ind_1_DIA) AS max_result_ind_1_DIA"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1_DIA_2) AS total_sum_ind_1_DIA_2"), sql);
        assertTrue(sql.contains("MAX(raw_fets_ind_1_DIA_2) AS max_result_ind_1_DIA_2"), sql);
        assertTrue(sql.contains("SUM(sum_fets_IND_1_DIA_3) AS total_sum_IND_1_DIA_3"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void taulaQuery_unionAll_codisColisionantEnSanejar_desambiguaAliesInterns(FetRepositoryDialect dialect) {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("ind-1", TableColumnsEnum.SUM, null),
                indicador("ind_1", TableColumnsEnum.SUM, null),
                indicador("ind-1", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                indicador("ind_1", TableColumnsEnum.MAX, PeriodeUnitat.DIA));

        String sql = dialect.getTaulaQuery(null, indicadors, "departament", null);

        assertTrue(sql.contains("UNION ALL"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1) AS total_sum_ind_1"), sql);
        assertTrue(sql.contains("SUM(sum_fets_ind_1_2) AS total_sum_ind_1_2"), sql);
        assertTrue(sql.contains("MAX(sum_fets_ind_1_DIA) AS max_result_ind_1_DIA"), sql);
        assertTrue(sql.contains("MAX(sum_fets_ind_1_DIA_2) AS max_result_ind_1_DIA_2"), sql);
    }

    @ParameterizedTest
    @MethodSource("dialects")
    void escapamentSql_codiIndicadorFormulaIDimensions_escapaCometesISenseDobleEscapament(FetRepositoryDialect dialect) {
        String maliciousCode = "a'b\"c\\d";
        IndicadorAgregacio formula = IndicadorAgregacio.builder()
                .indicadorCodi("FORM")
                .agregacio(TableColumnsEnum.SUM)
                .termesFormula(List.of(
                        IndicadorFormulaTermeResolt.builder().indicadorCodi(maliciousCode).operador(OperadorFormulaEnum.SUMA).build(),
                        IndicadorFormulaTermeResolt.builder().indicadorCodi("x'y").operador(OperadorFormulaEnum.RESTA).build()))
                .build();

        String sqlSimple = dialect.getSimpleQuery(Map.of("dim'k", List.of("O'Higgins")), indicador(maliciousCode, TableColumnsEnum.SUM, null), null);
        String sqlFormula = dialect.getSimpleQuery(null, formula, null);
        String sqlDesc = dialect.getGraficUnIndicadorAmbDescomposicioQuery(null, indicador("visites", TableColumnsEnum.SUM, null), "desc'\"k", null);
        String sqlTaula = dialect.getTaulaQuery(null, List.of(indicador("visites", TableColumnsEnum.SUM, null)), "agr'\"k", null);

        if (dialect instanceof PostgreSQLFetRepositoryDialect) {
            assertTrue(sqlSimple.contains("->>'a''b\"c\\d'"), sqlSimple);
            assertTrue(sqlSimple.contains("->>'dim''k'"), sqlSimple);
            assertFalse(sqlSimple.contains("dim''''k"), "No ha de doble-escapar la clau de dimensió: " + sqlSimple);
            assertTrue(sqlFormula.contains("->>'a''b\"c\\d'"), sqlFormula);
            assertTrue(sqlFormula.contains("->>'x''y'"), sqlFormula);
            assertTrue(sqlDesc.contains("->>'desc''\"k'"), sqlDesc);
            assertTrue(sqlTaula.contains("->>'agr''\"k'"), sqlTaula);
        } else {
            assertTrue(sqlSimple.contains("'$.\"a''b\\\"c\\\\d\"'"), sqlSimple);
            assertTrue(sqlSimple.contains("'$.\"dim''k\"'"), sqlSimple);
            assertFalse(sqlSimple.contains("dim''''k"), "No ha de doble-escapar la clau de dimensió: " + sqlSimple);
            assertTrue(sqlFormula.contains("'$.\"a''b\\\"c\\\\d\"'"), sqlFormula);
            assertTrue(sqlFormula.contains("'$.\"x''y\"'"), sqlFormula);
            assertTrue(sqlDesc.contains("'$.\"desc''\\\"k\"'"), sqlDesc);
            assertTrue(sqlTaula.contains("'$.\"agr''\\\"k\"'"), sqlTaula);
        }
    }

    @Test
    void oracleDialect_escapeOracleJsonPathKey_escapaCaractersDeControlAscii() {
        OracleFetRepositoryDialect oracle = new OracleFetRepositoryDialect();
        String controlKey = "k\n\r\t\u0001end";
        String sql = oracle.getSimpleQuery(null, indicador(controlKey, TableColumnsEnum.SUM, null), null);
        assertTrue(sql.contains("'$.\"k\\n\\r\\t\\u0001end\"'"), sql);
    }
}
