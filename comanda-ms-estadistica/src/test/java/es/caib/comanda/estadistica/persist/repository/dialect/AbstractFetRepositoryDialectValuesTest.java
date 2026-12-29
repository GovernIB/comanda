package es.caib.comanda.estadistica.persist.repository.dialect;

import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorFormulaTermeResolt;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatFiltreSql;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Comprova que OracleFetRepositoryDialect i PostgreSQLFetRepositoryDialect retornen els mateixos valors, correctes,
 * quan la SQL que generen s'executa realment contra la base de dades corresponent (no només que el text generat
 * sigui l'esperat, com fan els altres tests d'aquest paquet).
 * <p>
 * Les subclasses aixequen un contenidor Testcontainers amb la base de dades real i implementen {@link #dialect()}
 * i {@link #jdbc()}; la resta - l'esquema mínim (idèntic a comanda-ms-estadistica/liquibase/init/00_est_init_table),
 * les dades de proves i totes les comprovacions de valors - és compartit, perquè ambdós dialectes han de comportar-se
 * de manera idèntica donades les mateixes dades.
 * <p>
 * Dades de proves (entornAppId=1, llevat que s'indiqui el contrari):
 * <pre>
 * temps: 101=2024-01-10(any2024,t1,m1)  102=2024-01-20(any2024,t1,m1)  103=2024-02-15(any2024,t1,m2)
 *        104=2024-04-05(any2024,t2,m4)  105=2025-01-10(any2025,t1,m1)
 * fet 1: temps=101 dept=RRHH      canal=web        visites=10  sessions=2
 * fet 2: temps=102 dept=RRHH      canal=presencial visites=20  sessions=4
 * fet 3: temps=103 dept=IT        canal=web        visites=5   sessions=1
 * fet 4: temps=104 dept=IT        canal=presencial visites=7   (sense sessions)
 * fet 5: temps=101 dept=O'Higgins canal=web        visites=100 (sense sessions; departament amb cometa - escapament)
 * fet 6: temps=101 dept=RRHH      canal=web        visites=9999  entornAppId=2 (aïllament entre entorns)
 * fet 7: temps=105 dept=RRHH      canal=web        visites=50    (2025, fora del rang de dates habitual dels tests)
 * </pre>
 */
public abstract class AbstractFetRepositoryDialectValuesTest {

    protected static final LocalDate DATA_INICI_2024 = LocalDate.of(2024, 1, 1);
    protected static final LocalDate DATA_FI_2024 = LocalDate.of(2024, 12, 31);
    protected static final LocalDate DATA_FI_2025 = LocalDate.of(2025, 12, 31);

    protected abstract FetRepositoryDialect dialect();

    protected abstract NamedParameterJdbcTemplate jdbc();

    @BeforeEach
    void seedData() {
        insertTemps(101L, LocalDate.of(2024, 1, 10), 2024, 1, 1, 2, 10);
        insertTemps(102L, LocalDate.of(2024, 1, 20), 2024, 1, 1, 3, 20);
        insertTemps(103L, LocalDate.of(2024, 2, 15), 2024, 1, 2, 7, 15);
        insertTemps(104L, LocalDate.of(2024, 4, 5), 2024, 2, 4, 14, 5);
        insertTemps(105L, LocalDate.of(2025, 1, 10), 2025, 1, 1, 2, 10);

        insertFet(1L, 1L, 101L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}", "{\"visites\":10,\"sessions\":2}");
        insertFet(2L, 1L, 102L, "{\"departament\":\"RRHH\",\"canal\":\"presencial\"}", "{\"visites\":20,\"sessions\":4}");
        insertFet(3L, 1L, 103L, "{\"departament\":\"IT\",\"canal\":\"web\"}", "{\"visites\":5,\"sessions\":1}");
        insertFet(4L, 1L, 104L, "{\"departament\":\"IT\",\"canal\":\"presencial\"}", "{\"visites\":7}");
        insertFet(5L, 1L, 101L, "{\"departament\":\"O'Higgins\",\"canal\":\"web\"}", "{\"visites\":100}");
        insertFet(6L, 2L, 101L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}", "{\"visites\":9999}");
        insertFet(7L, 1L, 105L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}", "{\"visites\":50}");
    }

    @AfterEach
    void cleanData() {
        jdbc().getJdbcTemplate().update("DELETE FROM com_est_fet");
        jdbc().getJdbcTemplate().update("DELETE FROM com_est_temps");
    }

    private void insertTemps(long id, LocalDate data, int any, int trimestre, int mes, int setmana, int dia) {
        jdbc().update("INSERT INTO com_est_temps (id, data, anualitat, trimestre, mes, setmana, dia, dia_setmana) " +
                        "VALUES (:id, :data, :any, :trimestre, :mes, :setmana, :dia, :diaSetmana)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("data", Date.valueOf(data))
                        .addValue("any", any)
                        .addValue("trimestre", trimestre)
                        .addValue("mes", mes)
                        .addValue("setmana", setmana)
                        .addValue("dia", dia)
                        .addValue("diaSetmana", "1"));
    }

    private void insertFet(long id, long entornAppId, long tempsId, String dimensionsJson, String indicadorsJson) {
        jdbc().update("INSERT INTO com_est_fet (id, temps_id, dimensions_json, indicadors_json, entorn_app_id) " +
                        "VALUES (:id, :tempsId, :dimensions, :indicadors, :entornAppId)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("tempsId", tempsId)
                        .addValue("dimensions", dimensionsJson)
                        .addValue("indicadors", indicadorsJson)
                        .addValue("entornAppId", entornAppId));
    }

    // ---------------------------------------------------------------- helpers de crida i lectura de resultats

    private MapSqlParameterSource baseParams(long entornAppId, LocalDate dataInici, LocalDate dataFi) {
        return new MapSqlParameterSource()
                .addValue("entornAppId", entornAppId)
                .addValue("dataInici", Date.valueOf(dataInici))
                .addValue("dataFi", Date.valueOf(dataFi));
    }

    private List<Map<String, Object>> query(String sql, MapSqlParameterSource params) {
        return jdbc().queryForList(sql, params);
    }

    private static Double num(Map<String, Object> row, String column) {
        Object value = row.get(column);
        return value == null ? null : ((Number) value).doubleValue();
    }

    private static LocalDate asLocalDate(Map<String, Object> row, String column) {
        Object value = row.get(column);
        if (value == null) return null;
        if (value instanceof LocalDate) return (LocalDate) value;
        if (value instanceof Date) return ((Date) value).toLocalDate();
        if (value instanceof Timestamp) return ((Timestamp) value).toLocalDateTime().toLocalDate();
        throw new IllegalArgumentException("Tipus de data inesperat: " + value.getClass());
    }

    private static IndicadorAgregacio indicador(String codi, TableColumnsEnum agregacio, PeriodeUnitat unitat) {
        return IndicadorAgregacio.builder().indicadorCodi(codi).agregacio(agregacio).unitatAgregacio(unitat).build();
    }

    // ============================================================================ getSimpleQuery

    @Test
    void simpleQuery_sum_senseFiltreDimensions_sumaTotesLesFiles() {
        String sql = dialect().getSimpleQuery(null, indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(142.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_sum_filtreDimensioValorUnic() {
        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("RRHH")), indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(30.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_sum_valorDimensioAmbCometaSimple_escapatCorrectament() {
        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("O'Higgins")), indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(100.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_sum_filtreMultiplesValorsIN() {
        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("RRHH", "IT")), indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(42.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_sum_filtreMultiplesDimensionsAND() {
        String sql = dialect().getSimpleQuery(
                Map.of("departament", List.of("RRHH"), "canal", List.of("web")),
                indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(10.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_average_agrupatPerMes() {
        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("IT")), indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        // IT té dos mesos diferents amb un valor cadascun (mes 2 = 5, mes 4 = 7) -> mitjana (5+7)/2
        assertEquals(6.0, num(row, "average_result_visites_MES"));
    }

    @Test
    void simpleQuery_firstSeen_iLastSeen() {
        Map<String, List<String>> filtre = Map.of("departament", List.of("RRHH"));

        Map<String, Object> first = query(
                dialect().getSimpleQuery(filtre, indicador("visites", TableColumnsEnum.FIRST_SEEN, null), null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);
        Map<String, Object> last = query(
                dialect().getSimpleQuery(filtre, indicador("visites", TableColumnsEnum.LAST_SEEN, null), null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(LocalDate.of(2024, 1, 10), asLocalDate(first, "first_seen_visites_DIA"));
        assertEquals(LocalDate.of(2024, 1, 20), asLocalDate(last, "last_seen_visites_DIA"));
    }

    @Test
    void simpleQuery_aillamentPerEntornAppId() {
        // Entorn 1 amb rang que cobreix 2024 i 2025: ha d'incloure el fet de 2025 (mateix entorn) però mai el
        // fet 6 (visites=9999), que pertany a l'entorn 2.
        String sql = dialect().getSimpleQuery(null, indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2025)).get(0);

        assertEquals(192.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_rangDeDatesInclusiuAAmbduesBandes() {
        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("RRHH")), indicador("visites", TableColumnsEnum.SUM, null), null);
        Map<String, Object> row = query(sql, baseParams(1L, LocalDate.of(2024, 1, 10), LocalDate.of(2024, 1, 20))).get(0);

        assertEquals(30.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_seguretat_unioOrEntreEntitatIOrgan() {
        SeguretatFiltreSql seguretat = SeguretatFiltreSql.builder()
                .dimensioEntitatCodi("departament").valorsEntitatPermesos(List.of("RRHH"))
                .dimensioOrganCodi("canal").valorsOrganPermesos(List.of("presencial"))
                .build();

        String sql = dialect().getSimpleQuery(null, indicador("visites", TableColumnsEnum.SUM, null), seguretat);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        // dept=RRHH OR canal=presencial -> fet1(RRHH,web)=10, fet2(RRHH,presencial)=20, fet4(IT,presencial)=7
        assertEquals(37.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_seguretat_denegacioTotalQuanCapValorPermes() {
        SeguretatFiltreSql seguretat = SeguretatFiltreSql.builder()
                .dimensioEntitatCodi("departament").valorsEntitatPermesos(List.of())
                .build();

        String sql = dialect().getSimpleQuery(null, indicador("visites", TableColumnsEnum.SUM, null), seguretat);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertNull(num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_seguretat_inactivaNoAplicaCapRestriccio() {
        SeguretatFiltreSql seguretat = SeguretatFiltreSql.builder().build(); // cap codi establert -> isActiva()==false

        String sql = dialect().getSimpleQuery(null, indicador("visites", TableColumnsEnum.SUM, null), seguretat);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        assertEquals(142.0, num(row, "total_sum_visites"));
    }

    @Test
    void simpleQuery_indicadorFormula_sumaElsTermesEnLlocDeCercarElCodiDeLaFormulaAlJson() {
        // Regressió: un indicador de tipus FORMULA mai apareix com a clau al indicadors_json dels fets (només hi
        // apareixen els indicadors SIMPLE que la componen), així que getSimpleQuery ha de resoldre'l a partir dels
        // seus termesFormula igual que ja fan getGraficUnIndicadorQuery/getTaulaQuery, no cercar-lo directament.
        IndicadorAgregacio formula = IndicadorAgregacio.builder()
                .indicadorCodi("total")
                .agregacio(TableColumnsEnum.SUM)
                .termesFormula(List.of(
                        IndicadorFormulaTermeResolt.builder().indicadorCodi("visites").operador(OperadorFormulaEnum.SUMA).build(),
                        IndicadorFormulaTermeResolt.builder().indicadorCodi("sessions").operador(OperadorFormulaEnum.SUMA).build()))
                .build();

        String sql = dialect().getSimpleQuery(Map.of("departament", List.of("RRHH")), formula, null);
        Map<String, Object> row = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).get(0);

        // dept=RRHH -> fet1(visites=10,sessions=2) + fet2(visites=20,sessions=4) = 36
        assertEquals(36.0, num(row, "total_sum_total"));
    }

    // ---------------------------------------------------------------- noves agregacions (MAX, MIN, INITIAL, FINAL, DIFFERENCE)
    // Valor diari de visites (entornApp 1, 2024, sense filtre): 01-10 = 110, 01-20 = 20, 02-15 = 5, 04-05 = 7.

    private Map<String, Object> simpleRow(TableColumnsEnum agregacio, PeriodeUnitat unitat, LocalDate dataInici, LocalDate dataFi) {
        String sql = dialect().getSimpleQuery(null, indicador("visites", agregacio, unitat), null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, dataInici, dataFi));
        assertEquals(1, rows.size());
        return rows.get(0);
    }

    @Test
    void simpleQuery_maxIMin_valorsDiaris() {
        // Sense unitat d'agregació, MAX/MIN operen sobre els valors diaris
        assertEquals(110.0, num(simpleRow(TableColumnsEnum.MAX, null, DATA_INICI_2024, DATA_FI_2024), "max_result_visites_DIA"));
        assertEquals(5.0, num(simpleRow(TableColumnsEnum.MIN, null, DATA_INICI_2024, DATA_FI_2024), "min_result_visites_DIA"));
    }

    @Test
    void simpleQuery_maxIMin_agrupatPerMes() {
        // Sumes mensuals: gen 130, feb 5, abr 7 (els mesos sense dades no compten com a 0)
        assertEquals(130.0, num(simpleRow(TableColumnsEnum.MAX, PeriodeUnitat.MES, DATA_INICI_2024, DATA_FI_2024), "max_result_visites_MES"));
        assertEquals(5.0, num(simpleRow(TableColumnsEnum.MIN, PeriodeUnitat.MES, DATA_INICI_2024, DATA_FI_2024), "min_result_visites_MES"));
    }

    @Test
    void simpleQuery_initialFinalIDifference() {
        assertEquals(110.0, num(simpleRow(TableColumnsEnum.INITIAL, null, DATA_INICI_2024, DATA_FI_2024), "initial_result_visites_DIA"));
        assertEquals(7.0, num(simpleRow(TableColumnsEnum.FINAL, null, DATA_INICI_2024, DATA_FI_2024), "final_result_visites_DIA"));
        assertEquals(-103.0, num(simpleRow(TableColumnsEnum.DIFFERENCE, null, DATA_INICI_2024, DATA_FI_2024), "difference_result_visites_DIA"));
    }

    @Test
    void simpleQuery_novesAgregacions_senseDades_retornenNull() {
        LocalDate inici = LocalDate.of(2024, 3, 1);
        LocalDate fi = LocalDate.of(2024, 3, 31);
        assertNull(num(simpleRow(TableColumnsEnum.MAX, null, inici, fi), "max_result_visites_DIA"));
        assertNull(num(simpleRow(TableColumnsEnum.INITIAL, null, inici, fi), "initial_result_visites_DIA"));
        assertNull(num(simpleRow(TableColumnsEnum.DIFFERENCE, null, inici, fi), "difference_result_visites_DIA"));
    }

    @Test
    void graficUnIndicador_minIFinal_perMes_tramSenseDadesNull() {
        List<Map<String, Object>> min = query(
                dialect().getGraficUnIndicadorQuery(null, indicador("visites", TableColumnsEnum.MIN, null), PeriodeUnitat.MES, null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024));
        List<Map<String, Object>> fin = query(
                dialect().getGraficUnIndicadorQuery(null, indicador("visites", TableColumnsEnum.FINAL, null), PeriodeUnitat.MES, null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, min.size());
        assertEquals("2024/01", min.get(0).get("agrupacio"));
        assertEquals(20.0, num(min.get(0), "min_result_visites_DIA"));
        assertEquals("2024/02", min.get(1).get("agrupacio"));
        assertEquals(5.0, num(min.get(1), "min_result_visites_DIA"));
        assertEquals("2024/03", min.get(2).get("agrupacio"));
        assertNull(num(min.get(2), "min_result_visites_DIA"));

        assertEquals(12, fin.size());
        assertEquals("2024/01", fin.get(0).get("agrupacio"));
        assertEquals(20.0, num(fin.get(0), "final_result_visites_DIA"));
        assertEquals("2024/03", fin.get(2).get("agrupacio"));
        assertNull(num(fin.get(2), "final_result_visites_DIA"));
        assertEquals("2024/04", fin.get(3).get("agrupacio"));
        assertEquals(7.0, num(fin.get(3), "final_result_visites_DIA"));
    }

    @Test
    void graficUnIndicador_maxSenseUnitat_perMes_esMaximDiari() {
        List<Map<String, Object>> rows = query(
                dialect().getGraficUnIndicadorQuery(null, indicador("visites", TableColumnsEnum.MAX, null), PeriodeUnitat.MES, null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals(110.0, num(rows.get(0), "max_result_visites_DIA"));
        assertEquals("2024/03", rows.get(2).get("agrupacio"));
        assertNull(num(rows.get(2), "max_result_visites_DIA"));
    }

    @Test
    void graficUnIndicador_difference_perMes() {
        List<Map<String, Object>> rows = query(
                dialect().getGraficUnIndicadorQuery(null, indicador("visites", TableColumnsEnum.DIFFERENCE, null), PeriodeUnitat.MES, null),
                baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals(-90.0, num(rows.get(0), "difference_result_visites_DIA"));
        assertEquals("2024/02", rows.get(1).get("agrupacio"));
        assertEquals(0.0, num(rows.get(1), "difference_result_visites_DIA"));
        assertEquals("2024/03", rows.get(2).get("agrupacio"));
        assertNull(num(rows.get(2), "difference_result_visites_DIA"));
    }

    @Test
    void graficVarisIndicadors_mateixIndicadorSumIFinal_perMes_coalesceNomesPerSum() {
        // Mateix indicador amb SUM (unitat DIA) i FINAL al mateix grup del calendari sintètic: la SUM dels trams
        // sense dades segueix sent 0 i el FINAL queda NULL.
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.FINAL, null));
        String sql = dialect().getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals(130.0, num(rows.get(0), "total_sum_visites_DIA"));
        assertEquals(20.0, num(rows.get(0), "final_result_visites_DIA"));
        assertEquals("2024/03", rows.get(2).get("agrupacio"));
        assertEquals(0.0, num(rows.get(2), "total_sum_visites_DIA"));
        assertNull(num(rows.get(2), "final_result_visites_DIA"));
    }

    @Test
    void taulaQuery_mixFinalISum_perDepartament() {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.FINAL, null),
                indicador("visites", TableColumnsEnum.SUM, null));
        String sql = dialect().getTaulaQuery(null, indicadors, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(3, rows.size());
        Map<String, Map<String, Object>> byAgrupacio = rows.stream()
                .collect(java.util.stream.Collectors.toMap(r -> (String) r.get("agrupacio"), r -> r));

        assertEquals(20.0, num(byAgrupacio.get("RRHH"), "final_result_visites_DIA"));
        assertEquals(30.0, num(byAgrupacio.get("RRHH"), "total_sum_visites"));
        assertEquals(7.0, num(byAgrupacio.get("IT"), "final_result_visites_DIA"));
        assertEquals(12.0, num(byAgrupacio.get("IT"), "total_sum_visites"));
        assertEquals(100.0, num(byAgrupacio.get("O'Higgins"), "final_result_visites_DIA"));
        assertEquals(100.0, num(byAgrupacio.get("O'Higgins"), "total_sum_visites"));
    }

    // ============================================================================ getGraficUnIndicadorQuery

    @Test
    void graficUnIndicador_agrupatPerMes() {
        IndicadorAgregacio ind = indicador("visites", TableColumnsEnum.SUM, null);
        String sql = dialect().getGraficUnIndicadorQuery(null, ind, PeriodeUnitat.MES, null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals(130.0, num(rows.get(0), "total_sum_visites_MES"));
        assertEquals("2024/02", rows.get(1).get("agrupacio"));
        assertEquals(5.0, num(rows.get(1), "total_sum_visites_MES"));
        assertEquals("2024/03", rows.get(2).get("agrupacio"));
        assertEquals(0.0, num(rows.get(2), "total_sum_visites_MES"));
        assertEquals("2024/04", rows.get(3).get("agrupacio"));
        assertEquals(7.0, num(rows.get(3), "total_sum_visites_MES"));
    }

    // ============================================================================ getGraficUnIndicadorAmbDescomposicioQuery

    @Test
    void graficUnIndicadorAmbDescomposicio_senseAgrupacioTemporal() {
        IndicadorAgregacio ind = indicador("visites", TableColumnsEnum.SUM, null);
        String sql = dialect().getGraficUnIndicadorAmbDescomposicioQuery(null, ind, "canal", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(2, rows.size());
        assertEquals("presencial", rows.get(0).get("agrupacio"));
        assertEquals(27.0, num(rows.get(0), "sum_fets"));
        assertEquals("web", rows.get(1).get("agrupacio"));
        assertEquals(115.0, num(rows.get(1), "sum_fets"));
    }

    @Test
    void graficUnIndicadorAmbDescomposicio_senseAgrupacioTemporal_average() {
        // Comprova la consulta per indicador amb descomposició sense agrupació temporal (mitjana mensual per dimensió)
        IndicadorAgregacio ind = indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES);
        String sql = dialect().getGraficUnIndicadorAmbDescomposicioQuery(null, ind, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        Map<String, Map<String, Object>> byAgrupacio = rows.stream()
                .collect(java.util.stream.Collectors.toMap(r -> (String) r.get("agrupacio"), r -> r));

        // RRHH: 1 mes (10+20=30) -> avg 30.0; IT: 2 mesos (5 i 7) -> avg 6.0; O'Higgins: 1 mes (100) -> avg 100.0
        assertEquals(30.0, num(byAgrupacio.get("RRHH"), "average_result_visites_MES"));
        assertEquals(6.0, num(byAgrupacio.get("IT"), "average_result_visites_MES"));
        assertEquals(100.0, num(byAgrupacio.get("O'Higgins"), "average_result_visites_MES"));
    }

    /**
     * Executa la consulta de descomposició sense eix temporal per "departament" i retorna, en ordre de files,
     * "agrupacio=valor" llegint el valor per posició (segona columna), com fa FetRepositoryCustomImpl.
     */
    private List<String> descomposicioDepartament(TableColumnsEnum agregacio, PeriodeUnitat unitat) {
        String sql = dialect().getGraficUnIndicadorAmbDescomposicioQuery(null, indicador("visites", agregacio, unitat), "departament", null);
        return query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)).stream()
                .map(row -> {
                    List<Object> valors = new java.util.ArrayList<>(row.values());
                    Object valor = valors.get(1);
                    return valors.get(0) + "=" + (valor == null ? null : ((Number) valor).doubleValue());
                })
                .collect(java.util.stream.Collectors.toList());
    }

    @Test
    void graficUnIndicadorAmbDescomposicio_senseAgrupacioTemporal_initialFinalDifference() {
        assertEquals(List.of("IT=5.0", "O'Higgins=100.0", "RRHH=10.0"), descomposicioDepartament(TableColumnsEnum.INITIAL, null));
        assertEquals(List.of("IT=7.0", "O'Higgins=100.0", "RRHH=20.0"), descomposicioDepartament(TableColumnsEnum.FINAL, null));
        assertEquals(List.of("IT=2.0", "O'Higgins=0.0", "RRHH=10.0"), descomposicioDepartament(TableColumnsEnum.DIFFERENCE, null));
    }

    @Test
    void graficUnIndicadorAmbDescomposicio_senseAgrupacioTemporal_maxIMin() {
        assertEquals(List.of("IT=7.0", "O'Higgins=100.0", "RRHH=20.0"), descomposicioDepartament(TableColumnsEnum.MAX, null));
        assertEquals(List.of("IT=5.0", "O'Higgins=100.0", "RRHH=10.0"), descomposicioDepartament(TableColumnsEnum.MIN, null));
        assertEquals(List.of("IT=7.0", "O'Higgins=100.0", "RRHH=30.0"), descomposicioDepartament(TableColumnsEnum.MAX, PeriodeUnitat.MES));
    }

    // ============================================================================ getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery

    @Test
    void graficUnIndicadorAmbDescomposicioIAgrupacio_perMesIDescomposicio() {
        IndicadorAgregacio ind = indicador("visites", TableColumnsEnum.SUM, null);
        String sql = dialect().getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(
                Map.of("departament", List.of("RRHH")), ind, "canal", PeriodeUnitat.MES, null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        // dept=RRHH -> fet1 (mes1, web, 10) i fet2 (mes1, presencial, 20): mateix mes, descomposicions diferents
        // El calendari sintètic afegeix una fila per a cadascun dels altres 11 mesos (total 13 files)
        assertEquals(13, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals("presencial", rows.get(0).get("descomposicio"));
        assertEquals(20.0, num(rows.get(0), "total_sum_visites_MES"));
        assertEquals("2024/01", rows.get(1).get("agrupacio"));
        assertEquals("web", rows.get(1).get("descomposicio"));
        assertEquals(10.0, num(rows.get(1), "total_sum_visites_MES"));
    }

    // ============================================================================ getGraficVarisIndicadorsQuery

    @Test
    void graficVarisIndicadors_dosIndicadorsSumaMateixaUnitat_agrupatPerMes() {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, null),
                indicador("sessions", TableColumnsEnum.SUM, null));
        String sql = dialect().getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(12, rows.size());
        assertEquals("2024/01", rows.get(0).get("agrupacio"));
        assertEquals(130.0, num(rows.get(0), "total_sum_visites_MES"));
        assertEquals(6.0, num(rows.get(0), "total_sum_sessions_MES"));
        assertEquals("2024/02", rows.get(1).get("agrupacio"));
        assertEquals(5.0, num(rows.get(1), "total_sum_visites_MES"));
        assertEquals(1.0, num(rows.get(1), "total_sum_sessions_MES"));
        assertEquals("2024/03", rows.get(2).get("agrupacio"));
        assertEquals(0.0, num(rows.get(2), "total_sum_visites_MES"));
        assertEquals(0.0, num(rows.get(2), "total_sum_sessions_MES"));
        assertEquals("2024/04", rows.get(3).get("agrupacio"));
        assertEquals(7.0, num(rows.get(3), "total_sum_visites_MES"));
        assertEquals(0.0, num(rows.get(3), "total_sum_sessions_MES"));
    }

    // ============================================================================ getTaulaQuery

    @Test
    void taulaQuery_dosIndicadorsSumaAgrupatPerDimensio() {
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, null),
                indicador("sessions", TableColumnsEnum.SUM, null));
        String sql = dialect().getTaulaQuery(null, indicadors, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(3, rows.size());
        Map<String, Map<String, Object>> byAgrupacio = rows.stream()
                .collect(java.util.stream.Collectors.toMap(r -> (String) r.get("agrupacio"), r -> r));

        assertEquals(30.0, num(byAgrupacio.get("RRHH"), "total_sum_visites"));
        assertEquals(6.0, num(byAgrupacio.get("RRHH"), "total_sum_sessions"));
        assertEquals(12.0, num(byAgrupacio.get("IT"), "total_sum_visites"));
        assertEquals(1.0, num(byAgrupacio.get("IT"), "total_sum_sessions"));
        assertEquals(100.0, num(byAgrupacio.get("O'Higgins"), "total_sum_visites"));
        assertNull(num(byAgrupacio.get("O'Higgins"), "total_sum_sessions"));
    }

    @Test
    void taulaQuery_mixAverageIFirstSeen_generaUnioPerColumnesNoNulles() {
        // hasAverage && hasDataCols -> genaMixedUnionQuery: cada branca de la UNION ALL omple la seva columna i
        // deixa NULL l'altra; el SELECT exterior fa MAX per columna per obtenir una única fila amb totes dues.
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES),
                indicador("sessions", TableColumnsEnum.FIRST_SEEN, null));
        String sql = dialect().getTaulaQuery(Map.of("departament", List.of("RRHH")), indicadors, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(1, rows.size());
        assertEquals("RRHH", rows.get(0).get("agrupacio"));
        // fet1(mes1,10) i fet2(mes1,20) són del mateix mes -> un únic grup de suma 30 -> mitjana = 30
        assertEquals(30.0, num(rows.get(0), "average_result_visites_MES"));
        assertEquals(LocalDate.of(2024, 1, 10), asLocalDate(rows.get(0), "first_seen_sessions_DIA"));
    }

    @Test
    void taulaQuery_mixAverageAmbDiferentsUnitats_generaUnioPerColumnesNoNulles() {
        // hasAverage sense hasDataCols, però amb unitatAgregacio diferents -> genaAvgUnionQuery.
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES),
                indicador("sessions", TableColumnsEnum.AVERAGE, PeriodeUnitat.ANY));
        String sql = dialect().getTaulaQuery(Map.of("departament", List.of("RRHH")), indicadors, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(1, rows.size());
        assertEquals("RRHH", rows.get(0).get("agrupacio"));
        assertEquals(30.0, num(rows.get(0), "average_result_visites_MES"));
        assertEquals(6.0, num(rows.get(0), "average_result_sessions_ANY"));
    }

    // ============================================================================ mètodes getFindByEntornAppId...

    @Test
    void findByEntornAppIdAndTempsDataBetweenAndDimensionValue_retornaNomesLesFilesQueCoincideixen() {
        String sql = dialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionValueQuery();
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)
                .addValue("dimensioCodi", "departament")
                .addValue("dimensioValor", "RRHH"));

        assertEquals(2, rows.size());
        assertEquals(java.util.Set.of(1.0, 2.0), rows.stream().map(r -> num(r, "id")).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void findByEntornAppIdAndTempsDataBetweenAndDimensionValues_ambListaDeValors() {
        String sql = dialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionValuesQuery();
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024)
                .addValue("dimensioCodi", "departament")
                .addValue("dimensioValor", List.of("RRHH", "IT")));

        assertEquals(4, rows.size());
    }

    @Test
    void findByEntornAppIdAndTempsDataAndDimensions_dataExactaAmbFiltreDimensions() {
        String sql = dialect().getFindByEntornAppIdAndTempsDataAndDimensionQuery(Map.of("departament", List.of("RRHH")));
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("entornAppId", 1L)
                .addValue("data", Date.valueOf(LocalDate.of(2024, 1, 10)));
        List<Map<String, Object>> rows = query(sql, params);

        // fet5 també és temps=101 (2024-01-10) però amb departament O'Higgins -> exclòs pel filtre
        assertEquals(1, rows.size());
        assertEquals(1.0, num(rows.get(0), "id"));
    }

    @Test
    void graficUnIndicador_setmanaCreuantAny_usaIsoAnualitatIManteOrdreCronologic() {
        // 2025-01-02 és ISO 2025/01; 2025-12-29 i 2026-01-02 són tots dos ISO 2026/01.
        // Sense iso_anualitat, 2025-01-02 i 2025-12-29 col·lisionarien a 2025/01.
        insertTemps(201L, LocalDate.of(2025, 1, 2), 2025, 1, 1, 1, 2);
        insertTemps(202L, LocalDate.of(2025, 12, 29), 2025, 4, 12, 1, 29);
        insertTemps(203L, LocalDate.of(2026, 1, 2), 2026, 1, 1, 1, 2);
        insertFet(201L, 10L, 201L, "{\"departament\":\"ISO\"}", "{\"visites\":10}");
        insertFet(202L, 10L, 202L, "{\"departament\":\"ISO\"}", "{\"visites\":100}");
        insertFet(203L, 10L, 203L, "{\"departament\":\"ISO\"}", "{\"visites\":130}");

        String sqlSum = dialect().getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.SETMANA), PeriodeUnitat.SETMANA, null);
        List<Map<String, Object>> rowsSum = query(sqlSum,
                baseParams(10L, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 4)));
        Map<String, Double> sumByWeek = rowsSum.stream().collect(java.util.stream.Collectors.toMap(
                r -> (String) r.get("agrupacio"), r -> num(r, "total_sum_visites_SETMANA")));
        assertEquals(10.0, sumByWeek.get("2025/01"));
        assertEquals(230.0, sumByWeek.get("2026/01"));

        String sqlDiff = dialect().getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.DIFFERENCE, null), PeriodeUnitat.SETMANA, null);
        List<Map<String, Object>> rowsDiff = query(sqlDiff,
                baseParams(10L, LocalDate.of(2025, 1, 1), LocalDate.of(2026, 1, 4)));
        Map<String, Double> diffByWeek = new java.util.HashMap<>();
        rowsDiff.forEach(r -> diffByWeek.put((String) r.get("agrupacio"), num(r, "difference_result_visites_DIA")));
        // 2025/01 només té 1 dia (10 - 10 = 0); 2026/01 va de 100 (2025-12-29) a 130 (2026-01-02) -> +30
        assertEquals(0.0, diffByWeek.get("2025/01"));
        assertEquals(30.0, diffByWeek.get("2026/01"));
    }

    @Test
    void taulaQuery_codisColisionantEnSanejar_executaSenseAmbiguitatDeColumna() {
        insertFet(210L, 11L, 101L, "{\"departament\":\"COL\"}", "{\"ind-1\":15,\"ind_1\":25}");
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("ind-1", TableColumnsEnum.SUM, null),
                indicador("ind_1", TableColumnsEnum.SUM, null));
        String sql = dialect().getTaulaQuery(null, indicadors, "departament", null);
        List<Map<String, Object>> rows = query(sql, baseParams(11L, DATA_INICI_2024, DATA_FI_2024));
        assertEquals(1, rows.size());
        assertEquals(15.0, num(rows.get(0), "total_sum_ind_1"));
        assertEquals(25.0, num(rows.get(0), "total_sum_ind_1_2"));
    }

    @Test
    void graficUnIndicadorIVarisIndicadors_average_nomasSubperiodesActiusINullSiBuit() {
        // Dies actius de visites (2024): gen 01-10=110 i 01-20=20 (avg=65.0), feb 02-15=5 (avg=5.0), març sense dades (null), abr 04-05=7 (avg=7.0)
        String sqlUn = dialect().getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA), PeriodeUnitat.MES, null);
        List<Map<String, Object>> rowsUn = query(sqlUn, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));
        assertEquals(12, rowsUn.size());
        assertEquals(65.0, num(rowsUn.get(0), "average_result_visites_DIA"));
        assertEquals(5.0, num(rowsUn.get(1), "average_result_visites_DIA"));
        assertNull(num(rowsUn.get(2), "average_result_visites_DIA"));
        assertEquals(7.0, num(rowsUn.get(3), "average_result_visites_DIA"));

        // Mateix indicador amb SUM(DIA) i AVERAGE(DIA): SUM retorna 0 al març, AVERAGE retorna null i mitjana només dies actius al gener
        List<IndicadorAgregacio> indicadors = List.of(
                indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                indicador("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA));
        String sqlVaris = dialect().getGraficVarisIndicadorsQuery(null, indicadors, PeriodeUnitat.MES, null);
        List<Map<String, Object>> rowsVaris = query(sqlVaris, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));
        assertEquals(12, rowsVaris.size());
        assertEquals(130.0, num(rowsVaris.get(0), "total_sum_visites_DIA"));
        assertEquals(65.0, num(rowsVaris.get(0), "average_result_visites_DIA"));
        assertEquals(0.0, num(rowsVaris.get(2), "total_sum_visites_DIA"));
        assertNull(num(rowsVaris.get(2), "average_result_visites_DIA"));
    }

    @Test
    void graficUnIndicador_rangDatesInvertit_retornaZeroFiles() {
        String sql = dialect().getGraficUnIndicadorQuery(
                null, indicador("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA), PeriodeUnitat.DIA, null);
        List<Map<String, Object>> rows = query(sql,
                baseParams(1L, LocalDate.of(2024, 5, 10), LocalDate.of(2024, 5, 1)));
        assertEquals(0, rows.size());
    }

    @Test
    void findByEntornAppIdAndTempsDataBetweenAndDimensions_multiplesDimensionsAND() {
        String sql = dialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionQuery(
                Map.of("departament", List.of("IT"), "canal", List.of("web")));
        List<Map<String, Object>> rows = query(sql, baseParams(1L, DATA_INICI_2024, DATA_FI_2024));

        assertEquals(1, rows.size());
        assertEquals(3.0, num(rows.get(0), "id"));
    }
}
