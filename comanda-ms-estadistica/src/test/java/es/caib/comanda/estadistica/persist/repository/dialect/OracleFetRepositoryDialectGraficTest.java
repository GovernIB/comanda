package es.caib.comanda.estadistica.persist.repository.dialect;

import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatFiltreSql;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OracleFetRepositoryDialectGraficTest {

    private OracleFetRepositoryDialect dialect;

    @BeforeEach
    void setUp() {
        dialect = new OracleFetRepositoryDialect();
    }

    private static String removeConsecutiveSpaces(String input) {
        if (input == null) return null;
        return input.replaceAll("\\s+", " ").trim();
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("provideGetGraficUnIndicadorQueryTestCases")
    void testGetGraficUnIndicadorQueryParameterized(String testName, Map<String, List<String>> dimensionsFiltre,
                                                    IndicadorAgregacio indicadorAgregacio,
                                                    PeriodeUnitat tempsAgregacio,
                                                    SeguretatFiltreSql seguretat,
                                                    String expectedQuery) {
        // Act
        String query = removeConsecutiveSpaces(dialect.getGraficUnIndicadorQuery(dimensionsFiltre, indicadorAgregacio, tempsAgregacio, seguretat));

        // Assert
        assertNotNull(query);
        assertTrue(query.equals(expectedQuery), "Query should be: " + expectedQuery + "\nActual query: " + query);
        System.out.println("Query: " + query);
    }

    private static Stream<Arguments> provideGetGraficUnIndicadorQueryTestCases() {
        return Stream.of(
            // Test 1: Null dimensions, SUM aggregation, MES period
            Arguments.of(
                "Null dimensions, SUM aggregation, MES period",
                null,
                createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            ),

            // Test 2: Empty dimensions, AVERAGE aggregation, SETMANA period (tempsAgregacio = MES)
            Arguments.of(
                "Empty dimensions, AVERAGE aggregation, SETMANA period",
                new HashMap<>(),
                createIndicadorAgregacio("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.SETMANA),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "AVG(sum_fets_visites_SETMANA) AS average_result_visites_SETMANA " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.iso_anualitat, periodes.trimestre, periodes.mes, periodes.setmana, agg.sum_fets_visites_SETMANA AS sum_fets_visites_SETMANA " +
                    "FROM (SELECT DISTINCT anualitat, iso_anualitat, trimestre, mes, setmana FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_SETMANA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.iso_anualitat = agg.iso_anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes AND periodes.setmana = agg.setmana" +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            ),

            // Test 3: Single dimension with single value, PERCENTAGE aggregation, TRIMESTRE period
            Arguments.of(
                "Single dimension with single value, PERCENTAGE aggregation, TRIMESTRE period",
                Map.of("departament", List.of("RRHH")),
                createIndicadorAgregacio("visites", TableColumnsEnum.PERCENTAGE, PeriodeUnitat.MES),
                PeriodeUnitat.TRIMESTRE,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || trimestre AS agrupacio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre " +
                    "ORDER BY agrupacio")
            ),

            // Test 4: Single dimension with multiple values, FIRST_SEEN aggregation, ANY period
            Arguments.of(
                "Single dimension with multiple values, FIRST_SEEN aggregation, ANY period",
                Map.of("departament", List.of("RRHH", "IT")),
                createIndicadorAgregacio("visites", TableColumnsEnum.FIRST_SEEN, PeriodeUnitat.MES),
                PeriodeUnitat.ANY,
                null,
                removeConsecutiveSpaces("SELECT anualitat AS agrupacio, " +
                    "MIN(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS first_seen_visites_DIA " +
                    "FROM ( " +
                    "SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data) " +
                    "GROUP BY anualitat " +
                    "ORDER BY agrupacio")
            ),

            // Test 5: Multiple dimensions with mixed values, LAST_SEEN aggregation, DIA period
            Arguments.of(
                "Multiple dimensions with mixed values, LAST_SEEN aggregation, DIA period",
                new LinkedHashMap<>() {{
                    put("departament", List.of("RRHH", "IT"));
                    put("area", List.of("Finance"));
                }},
                createIndicadorAgregacio("visites", TableColumnsEnum.LAST_SEEN, PeriodeUnitat.DIA),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "MAX(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS last_seen_visites_DIA " +
                    "FROM ( " +
                    "SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data) " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            ),

            // Test 6: Different indicator code, SUM aggregation, MES period
            Arguments.of(
                "Different indicator code, SUM aggregation, MES period",
                Map.of("departament", List.of("RRHH")),
                createIndicadorAgregacio("sessions", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "SUM(sum_fets_sessions_MES) AS total_sum_sessions_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, COALESCE(agg.sum_fets_sessions_MES, 0) AS sum_fets_sessions_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            )
        );
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("provideGetGraficUnIndicadorAmbDescomposicioQueryWithTempsAgregacioTestCases")
    void testGetGraficUnIndicadorAmbDescomposicioQueryWithTempsAgregacioParameterized(
        String testName,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        String dimensioDescomposicioCodi,
        PeriodeUnitat tempsAgregacio,
        SeguretatFiltreSql seguretat,
        String expectedQuery) {

        // Act
        String query = removeConsecutiveSpaces(dialect.getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(
            dimensionsFiltre,
            indicadorAgregacio,
            dimensioDescomposicioCodi,
            tempsAgregacio,
            seguretat));

        // Assert
        assertNotNull(query);
        assertTrue(query.equals(expectedQuery), "Query should be: " + expectedQuery + "\nActual query: " + query);
        System.out.println("Query: " + query);
    }

    private static Stream<Arguments> provideGetGraficUnIndicadorAmbDescomposicioQueryWithTempsAgregacioTestCases() {
        return Stream.of(
            // Test 1: Null dimensions, SUM aggregation, "aplicacio" descomposicio, MES period
            Arguments.of(
                "Null dimensions, SUM aggregation, 'aplicacio' descomposicio, MES period",
                null,
                createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                "aplicacio",
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, descomposicio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, descomposicio, " +
                    "COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes, JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes, descomposicio " +
                    "ORDER BY agrupacio, descomposicio")
            ),

            // Test 2: Empty dimensions, AVERAGE aggregation, "departament" descomposicio, SETMANA period
            Arguments.of(
                "Empty dimensions, AVERAGE aggregation, 'departament' descomposicio, SETMANA period",
                new HashMap<>(),
                createIndicadorAgregacio("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.SETMANA),
                "departament",
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT periodes.anualitat || '/' || LPAD(periodes.mes, 2, '0') AS agrupacio, res.descomposicio AS descomposicio, " +
                    "res.average_result_visites_SETMANA AS average_result_visites_SETMANA " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT anualitat, trimestre, mes, descomposicio, AVG(sum_fets_visites_SETMANA) AS average_result_visites_SETMANA " +
                    "FROM ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"departament\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_SETMANA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, JSON_VALUE(f.dimensions_json, '$.\"departament\"') " +
                    ") agg GROUP BY anualitat, trimestre, mes, descomposicio ) res " +
                    "ON periodes.anualitat = res.anualitat AND periodes.trimestre = res.trimestre AND periodes.mes = res.mes " +
                    "ORDER BY agrupacio, descomposicio")
            ),

            // Test 3: Single dimension with single value, PERCENTAGE aggregation, "area" descomposicio, TRIMESTRE period
            Arguments.of(
                "Single dimension with single value, PERCENTAGE aggregation, 'area' descomposicio, TRIMESTRE period",
                Map.of("departament", List.of("RRHH")),
                createIndicadorAgregacio("visites", TableColumnsEnum.PERCENTAGE, PeriodeUnitat.MES),
                "area",
                PeriodeUnitat.TRIMESTRE,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || trimestre AS agrupacio, descomposicio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, descomposicio, " +
                    "COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"area\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes, JSON_VALUE(f.dimensions_json, '$.\"area\"') " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre, descomposicio " +
                    "ORDER BY agrupacio, descomposicio")
            ),

            // Test 4: Single dimension with multiple values, FIRST_SEEN aggregation, "usuari" descomposicio, ANY period
            Arguments.of(
                "Single dimension with multiple values, FIRST_SEEN aggregation, 'usuari' descomposicio, ANY period",
                Map.of("departament", List.of("RRHH", "IT")),
                createIndicadorAgregacio("visites", TableColumnsEnum.FIRST_SEEN, PeriodeUnitat.MES),
                "usuari",
                PeriodeUnitat.ANY,
                null,
                removeConsecutiveSpaces("SELECT anualitat AS agrupacio, descomposicio, " +
                    "MIN(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS first_seen_visites_DIA " +
                    "FROM ( " +
                    "SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"usuari\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data, JSON_VALUE(f.dimensions_json, '$.\"usuari\"') " +
                    ") " +
                    "GROUP BY anualitat, descomposicio " +
                    "ORDER BY agrupacio, descomposicio")
            ),

            // Test 5: Multiple dimensions with mixed values, LAST_SEEN aggregation, "aplicacio" descomposicio, DIA period
            Arguments.of(
                "Multiple dimensions with mixed values, LAST_SEEN aggregation, 'aplicacio' descomposicio, DIA period",
                new LinkedHashMap<>() {{
                    put("departament", List.of("RRHH", "IT"));
                    put("area", List.of("Finance"));
                }},
                createIndicadorAgregacio("visites", TableColumnsEnum.LAST_SEEN, PeriodeUnitat.DIA),
                "aplicacio",
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, descomposicio, " +
                    "MAX(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS last_seen_visites_DIA " +
                    "FROM ( " +
                    "SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data, JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') " +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes, descomposicio " +
                    "ORDER BY agrupacio, descomposicio")
            ),

            // Test 6: Different indicator code, SUM aggregation, "departament" descomposicio, MES period
            Arguments.of(
                "Different indicator code, SUM aggregation, 'departament' descomposicio, MES period",
                Map.of("area", List.of("Finance")),
                createIndicadorAgregacio("sessions", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                "departament",
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, descomposicio, " +
                    "SUM(sum_fets_sessions_MES) AS total_sum_sessions_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, descomposicio, " +
                    "COALESCE(agg.sum_fets_sessions_MES, 0) AS sum_fets_sessions_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"departament\"') AS descomposicio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes, JSON_VALUE(f.dimensions_json, '$.\"departament\"') " +
                    ") agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes" +
                    ") " +
                    "GROUP BY anualitat, trimestre, mes, descomposicio " +
                    "ORDER BY agrupacio, descomposicio")
            )
        );
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("provideGetGraficUnIndicadorAmbDescomposicioQueryTestCases")
    void testGetGraficUnIndicadorAmbDescomposicioQueryParameterized(
        String testName,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        String dimensioDescomposicioCodi,
        SeguretatFiltreSql seguretat,
        String expectedQuery) {

        // Act
        String query = removeConsecutiveSpaces(dialect.getGraficUnIndicadorAmbDescomposicioQuery(
            dimensionsFiltre, indicadorAgregacio, dimensioDescomposicioCodi, seguretat));

        // Assert
        assertNotNull(query);
        assertTrue(query.equals(expectedQuery), "Query should be: " + expectedQuery + "\nActual query: " + query);
        System.out.println("Query: " + query);
    }

    private static Stream<Arguments> provideGetGraficUnIndicadorAmbDescomposicioQueryTestCases() {
        return Stream.of(
            // Test 1: Null dimensions, SUM aggregation, "aplicacio" descomposicio
            Arguments.of(
                "Null dimensions, SUM aggregation, 'aplicacio' descomposicio",
                null,
                createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                "aplicacio",
                null,
                removeConsecutiveSpaces("SELECT JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') " +
                    "ORDER BY agrupacio")
            ),

            // Test 2: Empty dimensions, AVERAGE aggregation, "departament" descomposicio
            Arguments.of(
                "Empty dimensions, AVERAGE aggregation, 'departament' descomposicio",
                new HashMap<>(),
                createIndicadorAgregacio("visites", TableColumnsEnum.AVERAGE, PeriodeUnitat.MES),
                "departament",
                null,
                removeConsecutiveSpaces("SELECT agrupacio, AVG(sum_fets_visites_MES) AS average_result_visites_MES " +
                    "FROM ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"departament\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes, JSON_VALUE(f.dimensions_json, '$.\"departament\"') ) sub " +
                    "GROUP BY agrupacio ORDER BY agrupacio")
            ),

            // Test 3: Single dimension with single value, PERCENTAGE aggregation, "area" descomposicio
            Arguments.of(
                "Single dimension with single value, PERCENTAGE aggregation, 'area' descomposicio",
                Map.of("departament", List.of("RRHH")),
                createIndicadorAgregacio("visites", TableColumnsEnum.PERCENTAGE, PeriodeUnitat.MES),
                "area",
                null,
                removeConsecutiveSpaces("SELECT JSON_VALUE(f.dimensions_json, '$.\"area\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY JSON_VALUE(f.dimensions_json, '$.\"area\"') " +
                    "ORDER BY agrupacio")
            ),

            // Test 4: Single dimension with multiple values, FIRST_SEEN aggregation, "usuari" descomposicio
            Arguments.of(
                "Single dimension with multiple values, FIRST_SEEN aggregation, 'usuari' descomposicio",
                Map.of("departament", List.of("RRHH", "IT")),
                createIndicadorAgregacio("visites", TableColumnsEnum.FIRST_SEEN, PeriodeUnitat.MES),
                "usuari",
                null,
                removeConsecutiveSpaces("SELECT agrupacio, MIN(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS first_seen_visites_DIA " +
                    "FROM ( SELECT t.data, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"usuari\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "GROUP BY t.data, JSON_VALUE(f.dimensions_json, '$.\"usuari\"') ) sub " +
                    "GROUP BY agrupacio ORDER BY agrupacio")
            ),

            // Test 5: Multiple dimensions with mixed values, LAST_SEEN aggregation, "aplicacio" descomposicio
            Arguments.of(
                "Multiple dimensions with mixed values, LAST_SEEN aggregation, 'aplicacio' descomposicio",
                new LinkedHashMap<>() {{
                    put("departament", List.of("RRHH", "IT"));
                    put("area", List.of("Finance"));
                }},
                createIndicadorAgregacio("visites", TableColumnsEnum.LAST_SEEN, PeriodeUnitat.MES),
                "aplicacio",
                null,
                removeConsecutiveSpaces("SELECT agrupacio, MAX(CASE WHEN sum_fets_visites_DIA IS NOT NULL THEN data END) AS last_seen_visites_DIA " +
                    "FROM ( SELECT t.data, " +
                    "JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY t.data, JSON_VALUE(f.dimensions_json, '$.\"aplicacio\"') ) sub " +
                    "GROUP BY agrupacio ORDER BY agrupacio")
            ),

            // Test 6: Different indicator code, SUM aggregation, "departament" descomposicio
            Arguments.of(
                "Different indicator code, SUM aggregation, 'departament' descomposicio",
                Map.of("area", List.of("Finance")),
                createIndicadorAgregacio("sessions", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                "departament",
                null,
                removeConsecutiveSpaces("SELECT JSON_VALUE(f.dimensions_json, '$.\"departament\"') AS agrupacio, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId " +
                    "AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY JSON_VALUE(f.dimensions_json, '$.\"departament\"') " +
                    "ORDER BY agrupacio")
            )
        );
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("provideGetGraficVarisIndicadorsQueryTestCases")
    void testGetGraficVarisIndicadorsQueryParameterized(
        String testName,
        Map<String, List<String>> dimensionsFiltre,
        List<IndicadorAgregacio> indicadorsAgregacio,
        PeriodeUnitat tempsAgregacio,
        SeguretatFiltreSql seguretat,
        String expectedQuery) {

        // Act
        String query = removeConsecutiveSpaces(dialect.getGraficVarisIndicadorsQuery(dimensionsFiltre, indicadorsAgregacio, tempsAgregacio, seguretat));

        // Assert
        assertNotNull(query);
        assertTrue(query.equals(expectedQuery), "Query should be: " + expectedQuery + "\nActual query: " + query);
        System.out.println("Query: " + query);
    }

    private static Stream<Arguments> provideGetGraficVarisIndicadorsQueryTestCases() {
        return Stream.of(
            // Test 1: Null dimensions, single indicator with SUM aggregation, MES period
            Arguments.of(
                "Null dimensions, single indicator with SUM aggregation, MES period",
                null,
                List.of(createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES)),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.trimestre, periodes.mes, " +
                    "COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes ) " +
                    "agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes) " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            ),

            // Test 2: Empty dimensions, multiple indicators with same aggregation unit, SETMANA period
            Arguments.of(
                "Empty dimensions, multiple indicators with same aggregation unit, SETMANA period",
                new HashMap<>(),
                List.of(
                    createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.SETMANA),
                    createIndicadorAgregacio("sessions", TableColumnsEnum.AVERAGE, PeriodeUnitat.SETMANA)
                ),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "SUM(sum_fets_visites_SETMANA) AS total_sum_visites_SETMANA, " +
                    "AVG(sum_fets_sessions_SETMANA) AS average_result_sessions_SETMANA " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.iso_anualitat, periodes.trimestre, periodes.mes, periodes.setmana, " +
                    "COALESCE(agg.sum_fets_visites_SETMANA, 0) AS sum_fets_visites_SETMANA, " +
                    "agg.sum_fets_sessions_SETMANA AS sum_fets_sessions_SETMANA " +
                    "FROM (SELECT DISTINCT anualitat, iso_anualitat, trimestre, mes, setmana FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_SETMANA, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_SETMANA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana ) " +
                    "agg ON periodes.anualitat = agg.anualitat AND periodes.iso_anualitat = agg.iso_anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes AND periodes.setmana = agg.setmana) " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            ),

            // Test 3: Single dimension, mixed aggregations requiring UNION (SUM MES + FIRST_SEEN)
            Arguments.of(
                "Single dimension, mixed aggregations requiring UNION (SUM MES + FIRST_SEEN)",
                Map.of("departament", List.of("RRHH")),
                List.of(
                    createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                    createIndicadorAgregacio("sessions", TableColumnsEnum.FIRST_SEEN, PeriodeUnitat.MES)
                ),
                PeriodeUnitat.TRIMESTRE,
                null,
                removeConsecutiveSpaces("SELECT agrupacio, " +
                    "MAX(total_sum_visites_MES) as total_sum_visites_MES, " +
                    "MAX(first_seen_sessions_DIA) as first_seen_sessions_DIA " +
                    "FROM (" +
                    "SELECT anualitat || '/' || trimestre AS agrupacio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES, " +
                    "CAST(NULL AS DATE) AS first_seen_sessions_DIA " +
                    "FROM ( SELECT periodes.anualitat, periodes.trimestre, periodes.mes, " +
                    "COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes ) " +
                    "agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes) " +
                    "GROUP BY anualitat, trimestre " +
                    "UNION ALL " +
                    "SELECT anualitat || '/' || trimestre AS agrupacio, " +
                    "CAST(NULL AS NUMBER) AS total_sum_visites_MES, " +
                    "MIN(CASE WHEN sum_fets_sessions_DIA IS NOT NULL THEN data END) AS first_seen_sessions_DIA " +
                    "FROM ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') = 'RRHH' " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data) " +
                    "GROUP BY anualitat, trimestre) " +
                    "GROUP BY agrupacio ORDER BY agrupacio")
            ),

            // Test 4: Single dimension, mixed aggregations requiring UNION (SUM MES + LAST_SEEN)
            Arguments.of(
                "Single dimension, mixed aggregations requiring UNION (SUM MES + LAST_SEEN)",
                Map.of("departament", List.of("RRHH", "IT")),
                List.of(
                    createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.MES),
                    createIndicadorAgregacio("sessions", TableColumnsEnum.LAST_SEEN, PeriodeUnitat.MES)
                ),
                PeriodeUnitat.ANY,
                null,
                removeConsecutiveSpaces("SELECT agrupacio, " +
                    "MAX(total_sum_visites_MES) as total_sum_visites_MES, " +
                    "MAX(last_seen_sessions_DIA) as last_seen_sessions_DIA " +
                    "FROM (" +
                    "SELECT anualitat AS agrupacio, " +
                    "SUM(sum_fets_visites_MES) AS total_sum_visites_MES, " +
                    "CAST(NULL AS DATE) AS last_seen_sessions_DIA " +
                    "FROM ( SELECT periodes.anualitat, periodes.trimestre, periodes.mes, " +
                    "COALESCE(agg.sum_fets_visites_MES, 0) AS sum_fets_visites_MES " +
                    "FROM (SELECT DISTINCT anualitat, trimestre, mes FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, t.trimestre, t.mes, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_MES " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "GROUP BY t.anualitat, t.trimestre, t.mes ) " +
                    "agg ON periodes.anualitat = agg.anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes) " +
                    "GROUP BY anualitat " +
                    "UNION ALL " +
                    "SELECT anualitat AS agrupacio, " +
                    "CAST(NULL AS NUMBER) AS total_sum_visites_MES, " +
                    "MAX(CASE WHEN sum_fets_sessions_DIA IS NOT NULL THEN data END) AS last_seen_sessions_DIA " +
                    "FROM ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, t.data, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia, t.data) " +
                    "GROUP BY anualitat) " +
                    "GROUP BY agrupacio ORDER BY agrupacio")
            ),

            // Test 5: Multiple dimensions, same aggregation unit (DIA)
            Arguments.of(
                "Multiple dimensions with mixed values, multiple indicators with same aggregation unit, DIA period",
                new LinkedHashMap<>() {{
                    put("departament", List.of("RRHH", "IT"));
                    put("area", List.of("Finance"));
                }},
                List.of(
                    createIndicadorAgregacio("visites", TableColumnsEnum.SUM, PeriodeUnitat.DIA),
                    createIndicadorAgregacio("sessions", TableColumnsEnum.PERCENTAGE, PeriodeUnitat.DIA)
                ),
                PeriodeUnitat.MES,
                null,
                removeConsecutiveSpaces("SELECT anualitat || '/' || LPAD(mes, 2, '0') AS agrupacio, " +
                    "SUM(sum_fets_visites_DIA) AS total_sum_visites_DIA, " +
                    "SUM(sum_fets_sessions_DIA) AS total_sum_sessions_DIA " +
                    "FROM ( " +
                    "SELECT periodes.anualitat, periodes.iso_anualitat, periodes.trimestre, periodes.mes, periodes.setmana, periodes.dia, " +
                    "COALESCE(agg.sum_fets_visites_DIA, 0) AS sum_fets_visites_DIA, " +
                    "COALESCE(agg.sum_fets_sessions_DIA, 0) AS sum_fets_sessions_DIA " +
                    "FROM (SELECT DISTINCT anualitat, iso_anualitat, trimestre, mes, setmana, dia FROM (" +
                    "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
                    "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
                    "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
                    ") cal) periodes " +
                    "LEFT JOIN ( SELECT t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')) AS iso_anualitat, t.trimestre, t.mes, t.setmana, t.dia, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"visites\"' RETURNING NUMBER)) AS sum_fets_visites_DIA, " +
                    "SUM(JSON_VALUE(f.indicadors_json, '$.\"sessions\"' RETURNING NUMBER)) AS sum_fets_sessions_DIA " +
                    "FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id " +
                    "WHERE f.entorn_app_id = :entornAppId AND t.data BETWEEN :dataInici AND :dataFi " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"departament\"') IN ('RRHH','IT') " +
                    "AND JSON_VALUE(f.dimensions_json, '$.\"area\"') = 'Finance' " +
                    "GROUP BY t.anualitat, TO_NUMBER(TO_CHAR(t.data, 'IYYY')), t.trimestre, t.mes, t.setmana, t.dia ) " +
                    "agg ON periodes.anualitat = agg.anualitat AND periodes.iso_anualitat = agg.iso_anualitat AND periodes.trimestre = agg.trimestre AND periodes.mes = agg.mes AND periodes.setmana = agg.setmana AND periodes.dia = agg.dia) " +
                    "GROUP BY anualitat, trimestre, mes " +
                    "ORDER BY agrupacio")
            )
        );
    }

    static IndicadorAgregacio createIndicadorAgregacio(String indicadorCodi, TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio) {
        IndicadorAgregacio indicadorAgregacio = new IndicadorAgregacio();
        indicadorAgregacio.setIndicadorCodi(indicadorCodi);
        indicadorAgregacio.setAgregacio(agregacio);
        indicadorAgregacio.setUnitatAgregacio(unitatAgregacio);
        return indicadorAgregacio;
    }
}
