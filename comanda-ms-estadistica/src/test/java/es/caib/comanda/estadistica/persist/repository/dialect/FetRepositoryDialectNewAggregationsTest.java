package es.caib.comanda.estadistica.persist.repository.dialect;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import org.hibernate.dialect.Oracle12cDialect;
import org.hibernate.dialect.PostgreSQL10Dialect;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

import java.util.List;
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

        assertTrue(sql.contains("MAX(max_result_visites_DIA) as max_result_visites_DIA"), sql);
        assertTrue(sql.contains("MAX(max_result_visites_DIA_2) as max_result_visites_DIA_2"), sql);
        assertTrue(sql.contains("MAX(total_sum_visites) as total_sum_visites"), sql);
        assertTrue(sql.contains("null AS max_result_visites_DIA_2"), sql);
        assertTrue(sql.contains("null AS total_sum_visites"), sql);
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
    @EnumSource(value = TableColumnsEnum.class, names = {"MAX", "MIN", "INITIAL", "FINAL", "DIFFERENCE"})
    void graficUnIndicadorAmbDescomposicioAndAgrupacio_novesAgregacions_agregaAbansDeFerLeftJoinAmbPeriodes(TableColumnsEnum agregacio) {
        for (FetRepositoryDialect dialect : List.of(new PostgreSQLFetRepositoryDialect(), new OracleFetRepositoryDialect())) {
            String sql = dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(
                    null, indicador("visites", agregacio, null), "canal", PeriodeUnitat.MES, null);

            String resultCol = agregacio.getResultAlias() + "_visites_DIA";
            assertTrue(sql.contains("res.descomposicio AS descomposicio, res." + resultCol + " AS " + resultCol), sql);
            assertTrue(sql.contains("FROM ( SELECT t.anualitat, t.trimestre, t.mes, t.setmana, t.dia"), sql);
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
}
