package es.caib.comanda.estadistica.persist.repository.dialect;

import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorFormulaTermeResolt;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatFiltreSql;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementació PostgreSQL de FetRepositoryDialect.
 * Proporciona les consultes SQL específiques per a la base de dades PostgreSQL,
 * mantenint la mateixa lògica, estructura i comentaris en català que la implementació d'Oracle.
 *
 * INCLOU: Suport per a SeguretatFiltreSql i protecció contra injecció SQL (escapeSqlLiteral).
 */
@Component
public class PostgreSQLFetRepositoryDialect implements FetRepositoryDialect {

    private static final String BASE_JOIN = " FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id ";
    private static final String BASE_WHERE_ENTORN = " WHERE f.entorn_app_id = :entornAppId ";
    private static final String FILTER_BETWEEN = " AND t.data BETWEEN :dataInici AND :dataFi ";
    private static final String FILTER_DATE = " AND t.data = :data ";
    private static final String BASE_WHERE = BASE_WHERE_ENTORN + FILTER_BETWEEN;

    // Sintaxi específica de PostgreSQL per a l'extracció i conversió de valors JSON a numèric
    private static final String SUM_INDICADOR_TEMPLATE = " SUM((f.indicadors_json::jsonb->>'%s')::numeric) AS sum_fets";
    private static final String DIMENSION_VALUE_TEMPLATE = " f.dimensions_json::jsonb->>'%s' ";
    private static final String INDICADOR_VALUE_EXPR_TEMPLATE = "(f.indicadors_json::jsonb->>'%s')::numeric";
    /** Columna per ordenar els dies quan la subconsulta interna agrupa per t.data (consulta simple i taula). */
    private static final String ORDRE_DIA_DATA = "data";
    /** Columnes per ordenar els dies quan la subconsulta interna és el calendari sintètic (gràfics). */
    private static final String ORDRE_DIA_CALENDARI = "anualitat, mes, dia";
    /** Prefix de la columna de valor sense COALESCE quan conviu amb la mateixa columna amb COALESCE. */
    private static final String RAW_FETS = "raw_fets";

    @Override
    public String getFindByEntornAppIdAndTempsDataBetweenAndDimensionValueQuery() {
        return "SELECT f.*" + BASE_JOIN + BASE_WHERE + " AND f.dimensions_json::jsonb->>:dimensioCodi = :dimensioValor";
    }

    @Override
    public String getFindByEntornAppIdAndTempsDataBetweenAndDimensionValuesQuery() {
        return "SELECT f.* " + BASE_JOIN + BASE_WHERE + " AND f.dimensions_json::jsonb->>:dimensioCodi IN (:dimensioValor)";
    }

    @Override
    public String getFindByEntornAppIdAndTempsDataAndDimensionQuery(Map<String, List<String>> dimensionsFiltre) {
        return "SELECT f.* " + BASE_JOIN + BASE_WHERE_ENTORN + FILTER_DATE + generateDimensionConditions(dimensionsFiltre);
    }

    @Override
    public String getFindByEntornAppIdAndTempsDataBetweenAndDimensionQuery(Map<String, List<String>> dimensionsFiltre) {
        return "SELECT f.* " + BASE_JOIN + BASE_WHERE + generateDimensionConditions(dimensionsFiltre);
    }

    @Override
    public String getSimpleQuery(Map<String, List<String>> dimensionsFiltre, IndicadorAgregacio indicadorAgregacio, SeguretatFiltreSql seguretat) {
        // 1. Filtres
        String queryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);

        String indicadorCodi = indicadorAgregacio.getIndicadorCodi();
        TableColumnsEnum agregacio = indicadorAgregacio.getAgregacio();

        // Resolem la unitat efectiva (les agregacions diàries sempre operen a nivell de DIA, i MAX/MIN sense unitat també)
        PeriodeUnitat effectiveUnitat = resolveUnitat(indicadorAgregacio, null);

        // 2. Agrupació interna
        String innerGroupingCols = getInnerGroupingColsForSingle(agregacio, effectiveUnitat);
        String innerSelectCols = innerGroupingCols.isEmpty() ? "" : innerGroupingCols + ", ";
        String innerGroupBy = innerGroupingCols.isEmpty() ? "" : " GROUP BY " + innerGroupingCols;

        // 3. Càlculs (utilitzem effectiveUnitat per al sufix). Si l'indicador és una FORMULA, getSumIndicadorQuery
        // resol els seus termesFormula en lloc de cercar el codi de la fórmula directament al JSON de fets (on mai
        // hi apareix, perquè només s'hi registren els indicadors SIMPLE que la componen).
        String querySelect = getSimpleQuerySelect(agregacio, indicadorCodi, effectiveUnitat, ORDRE_DIA_DATA);
        String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorCodi, effectiveUnitat);

        // 4. Assemblatge
        return "SELECT " + querySelect + " FROM ( SELECT " + innerSelectCols + innerSumSelect +
            BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy + ")";
    }

    @Override
    public String getGraficUnIndicadorQuery(Map<String, List<String>> dimensionsFiltre, IndicadorAgregacio indicadorAgregacio,
                                            PeriodeUnitat tempsAgregacio, SeguretatFiltreSql seguretat) {
        String queryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);
        String innerGroupingCols = getChartInnerGroupingCols(indicadorAgregacio, tempsAgregacio);
        String innerSelectCols = innerGroupingCols.isEmpty() ? "" : innerGroupingCols + ", ";
        String innerGroupBy = innerGroupingCols.isEmpty() ? "" : " GROUP BY " + innerGroupingCols;

        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true).replace("t.", "");
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);

        PeriodeUnitat effectiveUnitat = resolveUnitat(indicadorAgregacio, tempsAgregacio);
        TableColumnsEnum realAgregacio = getRealGraficAgregacio(indicadorAgregacio.getAgregacio(), indicadorAgregacio.getUnitatAgregacio(), tempsAgregacio);
        String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);
        String outerSelect = getSimpleQuerySelect(realAgregacio, indicadorAgregacio.getIndicadorCodi(), effectiveUnitat, ORDRE_DIA_CALENDARI);

        if (TableColumnsEnum.FIRST_SEEN.equals(indicadorAgregacio.getAgregacio()) ||
            TableColumnsEnum.LAST_SEEN.equals(indicadorAgregacio.getAgregacio())) {

            return "SELECT " + queryAgrupacio + " AS agrupacio, " + outerSelect +
                " FROM ( SELECT " + innerSelectCols + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy + ") " +
                " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
        }

        PeriodeUnitat innerUnitat = getChartInnerUnitat(indicadorAgregacio, tempsAgregacio);
        String periodeCamps = innerGroupingCols.replace("t.", "");
        String suffix = getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + outerSelect +
            " FROM ( SELECT " +
            qualifyColumns("periodes", periodeCamps) + ", " +
            getCalendariValorColumn(indicadorAgregacio, suffix) + " " +
            " FROM " + getPeriodesRangeQuery(innerUnitat) + " periodes " +
            " LEFT JOIN ( SELECT " + innerGroupingCols + ", " + innerSumSelect +
            BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
    }

    @Override
    public String getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(Map<String, List<String>> dimensionsFiltre,
                                                                        IndicadorAgregacio indicadorAgregacio, String dimensioDescomposicioCodi, PeriodeUnitat tempsAgregacio, SeguretatFiltreSql seguretat) {
        // 1. Filtres i agrupacions base
        String queryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);
        String queryDescomposicio = getDimensionValueQuery(dimensioDescomposicioCodi);

        // 2. Estructura d'agrupació
        String innerGroupingCols = getChartInnerGroupingCols(indicadorAgregacio, tempsAgregacio);
        String innerGroupBy = innerGroupingCols.isEmpty() ? " GROUP BY " + queryDescomposicio : " GROUP BY " + innerGroupingCols + ", " + queryDescomposicio;
        String innerSelectCols = innerGroupingCols.isEmpty() ? "" : innerGroupingCols + ", ";

        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true).replace("t.", "");
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);

        // 3. Càlculs
        PeriodeUnitat effectiveUnitat = resolveUnitat(indicadorAgregacio, tempsAgregacio);
        TableColumnsEnum realAgregacio = getRealGraficAgregacio(indicadorAgregacio.getAgregacio(), indicadorAgregacio.getUnitatAgregacio(), tempsAgregacio);

        String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);
        String outerSelect = getSimpleQuerySelect(realAgregacio, indicadorAgregacio.getIndicadorCodi(), effectiveUnitat, ORDRE_DIA_CALENDARI);

        // 4. Assemblatge
        if (TableColumnsEnum.FIRST_SEEN.equals(indicadorAgregacio.getAgregacio()) ||
            TableColumnsEnum.LAST_SEEN.equals(indicadorAgregacio.getAgregacio())) {
            return "SELECT " + queryAgrupacio + " AS agrupacio, descomposicio, " + outerSelect +
                " FROM ( SELECT " + innerSelectCols + queryDescomposicio + " AS descomposicio, " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy + ") " +
                " GROUP BY " + outerGroupingCols + ", descomposicio ORDER BY agrupacio, descomposicio";
        }

        PeriodeUnitat innerUnitat = getChartInnerUnitat(indicadorAgregacio, tempsAgregacio);
        String periodeCamps = innerGroupingCols.replace("t.", "");
        String suffix = getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);

        return "SELECT " + queryAgrupacio + " AS agrupacio, descomposicio, " + outerSelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", descomposicio, " +
            getCalendariValorColumn(indicadorAgregacio, suffix) + " " +
            " FROM " + getPeriodesRangeQuery(innerUnitat) + " periodes " +
            " LEFT JOIN ( SELECT " + innerGroupingCols + ", " + queryDescomposicio + " AS descomposicio, " + innerSumSelect +
            BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols + ", descomposicio ORDER BY agrupacio, descomposicio";
    }

    @Override
    public String getGraficUnIndicadorAmbDescomposicioQuery(Map<String, List<String>> dimensionsFiltre, IndicadorAgregacio indicadorAgregacio,
                                                            String dimensioDescomposicioCodi, SeguretatFiltreSql seguretat) {
        // 1. Filtres i dimensions
        String queryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);
        String queryDescomposicio = getDimensionValueQuery(dimensioDescomposicioCodi);

        // 2. Noves agregacions (MAX, MIN, INITIAL, FINAL, DIFFERENCE): subconsulta que suma per dia (o per unitat
        // d'agregació si és MAX/MIN amb unitat) i per descomposició; la consulta externa aplica l'agregació.
        if (ignoraDiesSenseDades(indicadorAgregacio)) {
            String indicadorCodi = indicadorAgregacio.getIndicadorCodi();
            PeriodeUnitat unitat = resolveUnitat(indicadorAgregacio, null);
            String innerGroupingCols = getInnerGroupingCols(indicadorAgregacio);
            String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorCodi, unitat);
            String querySelect = getSimpleQuerySelect(indicadorAgregacio.getAgregacio(), indicadorCodi, unitat, ORDRE_DIA_DATA);
            return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerGroupingCols + ", " + queryDescomposicio + " AS agrupacio, " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + innerGroupingCols + ", " + queryDescomposicio + ") GROUP BY agrupacio ORDER BY agrupacio";
        }

        // 3. Assemblatge (consulta plana, sense subconsulta)
        return "SELECT " + queryDescomposicio + " AS agrupacio, " + getSumIndicadorQuery(indicadorAgregacio) +
            BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + queryDescomposicio + " ORDER BY agrupacio";
    }

    @Override
    public String getGraficVarisIndicadorsQuery(Map<String, List<String>> dimensionsFiltre, List<IndicadorAgregacio> indicadorsAgregacio,
                                                PeriodeUnitat tempsAgregacio, SeguretatFiltreSql seguretat) {
        Map<String, List<IndicadorAgregacio>> indicadorsPerGrup = indicadorsAgregacio.stream()
            .collect(Collectors.groupingBy(ind -> getChartGroupingKey(ind, tempsAgregacio)));

        String fullQueryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);

        if (indicadorsPerGrup.size() == 1) {
            return generateGraficSingleGroupQuery(fullQueryConditions, indicadorsPerGrup.values().iterator().next(), tempsAgregacio);
        }

        String unionSubqueries = indicadorsPerGrup.values().stream()
            .map(grup -> generateGraficUnionSubquery(fullQueryConditions, grup, tempsAgregacio, indicadorsAgregacio))
            .collect(Collectors.joining(" UNION ALL "));

        return generateGraficUnionQuery(indicadorsAgregacio, unionSubqueries, tempsAgregacio);
    }

    @Override
    public String getTaulaQuery(Map<String, List<String>> dimensionsFiltre, List<IndicadorAgregacio> indicadorsAgregacio,
                                String dimensioAgrupacioCodi, SeguretatFiltreSql seguretat) {
        Map<String, List<IndicadorAgregacio>> indicadorsPerGrup = indicadorsAgregacio.stream()
            .collect(Collectors.groupingBy(this::getInnerGroupingCols));

        String fullQueryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);

        if (indicadorsPerGrup.size() == 1) {
            return generateTaulaQuerySingleGroup(fullQueryConditions, indicadorsPerGrup.values().iterator().next(), dimensioAgrupacioCodi);
        }

        String unionSubqueries = indicadorsPerGrup.values().stream()
            .map(grup -> generateUnionSubquery(fullQueryConditions, grup, dimensioAgrupacioCodi, indicadorsAgregacio))
            .collect(Collectors.joining(" UNION ALL "));

        return generaUnionQuery(indicadorsAgregacio, unionSubqueries);
    }

    // ====================================================================================
    // UTILS DE AGRUPACIÓ I TEMPS
    // ====================================================================================

    /**
     * Unitat efectiva d'un indicador: les agregacions diàries (FIRST_SEEN, LAST_SEEN, INITIAL, FINAL, DIFFERENCE)
     * sempre operen a nivell de DIA; MAX/MIN sense unitat d'agregació operen sobre els valors diaris (encara que hi
     * hagi agrupació temporal); la resta usen la seva unitat d'agregació o, si no en tenen, la unitat per defecte.
     */
    private static PeriodeUnitat resolveUnitat(IndicadorAgregacio ind, PeriodeUnitat defaultUnitat) {
        TableColumnsEnum agregacio = ind.getAgregacio();
        if (agregacio != null && agregacio.isDiaria()) {
            return PeriodeUnitat.DIA;
        }
        if (ind.getUnitatAgregacio() != null) {
            return ind.getUnitatAgregacio();
        }
        if (agregacio == TableColumnsEnum.MAX || agregacio == TableColumnsEnum.MIN) {
            return PeriodeUnitat.DIA;
        }
        return defaultUnitat;
    }

    /** Indica si l'agregació ignora els dies sense dades (no s'han de convertir a 0 amb COALESCE). */
    private static boolean ignoraDiesSenseDades(IndicadorAgregacio ind) {
        return ind.getAgregacio() != null && ind.getAgregacio().isIgnoraDiesSenseDades();
    }

    private String getTimeGroupingColumns(PeriodeUnitat unitat, boolean fallbackToDaily) {
        PeriodeUnitat u = unitat != null ? unitat : (fallbackToDaily ? PeriodeUnitat.DIA : null);
        if (u == null) return "";

        switch (u) {
            case DIA: return "t.anualitat, t.trimestre, t.mes, t.setmana, t.dia";
            case SETMANA: return "t.anualitat, t.trimestre, t.mes, t.setmana";
            case MES: return "t.anualitat, t.trimestre, t.mes";
            case TRIMESTRE: return "t.anualitat, t.trimestre";
            case ANY: return "t.anualitat";
            default: return "t.anualitat, t.trimestre, t.mes, t.setmana, t.dia";
        }
    }

    private String getInnerGroupingCols(IndicadorAgregacio ind) {
        if (ind.getAgregacio() == TableColumnsEnum.FIRST_SEEN || ind.getAgregacio() == TableColumnsEnum.LAST_SEEN) {
            return "t.data";
        }
        if (ignoraDiesSenseDades(ind)) {
            // Noves agregacions: a nivell de dia s'agrupa per t.data (necessari per ordenar inicial/final)
            PeriodeUnitat unitat = resolveUnitat(ind, null);
            return unitat == PeriodeUnitat.DIA ? "t.data" : getTimeGroupingColumns(unitat, false);
        }
        return getTimeGroupingColumns(ind.getUnitatAgregacio(), false);
    }

    private String getInnerGroupingColsForSingle(TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio) {
        if (agregacio == TableColumnsEnum.FIRST_SEEN || agregacio == TableColumnsEnum.LAST_SEEN || unitatAgregacio == PeriodeUnitat.DIA) {
            return "t.data";
        }
        return getTimeGroupingColumns(unitatAgregacio, false);
    }

    private String getChartInnerGroupingCols(IndicadorAgregacio ind, PeriodeUnitat defaultTemps) {
        return getTimeGroupingColumns(getChartInnerUnitat(ind, defaultTemps), false);
    }

    private PeriodeUnitat getChartInnerUnitat(IndicadorAgregacio ind, PeriodeUnitat defaultTemps) {
        PeriodeUnitat effectiveUnitat = resolveUnitat(ind, defaultTemps);
        PeriodeUnitat innerUnitat = defaultTemps;

        if (effectiveUnitat != null && getPeriodLevel(effectiveUnitat) < getPeriodLevel(defaultTemps)) {
            innerUnitat = effectiveUnitat;
        }

        return innerUnitat;
    }

    private String getChartGroupingKey(IndicadorAgregacio ind, PeriodeUnitat defaultTemps) {
        if (ind.getAgregacio() == TableColumnsEnum.FIRST_SEEN || ind.getAgregacio() == TableColumnsEnum.LAST_SEEN) {
            return "t.data";
        }
        PeriodeUnitat unitat = resolveUnitat(ind, defaultTemps);
        return getTimeGroupingColumns(unitat, false);
    }

    // ====================================================================================
    // GENERACIÓ DE CONSULTES DE TAULA (UNION)
    // ====================================================================================

    private String generateTaulaQuerySingleGroup(String queryConditions, List<IndicadorAgregacio> indicadors, String dimensioAgrupacioCodi) {
        // 1. Estructura base
        String queryAgrupacio = getDimensionValueQuery(dimensioAgrupacioCodi);
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), null);

        // 2. Agrupació interna
        String innerGroupingCols = getInnerGroupingCols(indicadors.get(0));
        String innerSelectCols = innerGroupingCols.isEmpty() ? "" : innerGroupingCols + ", ";
        String innerGroupBy = innerGroupingCols.isEmpty() ? "GROUP BY " + queryAgrupacio : "GROUP BY " + innerGroupingCols + ", " + queryAgrupacio;

        // 3. Càlculs
        String querySelect = indicadors.stream().map(ind -> getSimpleQuerySelect(ind.getAgregacio(), ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_DATA)).collect(Collectors.joining(", "));
        String subQuerySelects = getTaulaSubQuerySelects(indicadors, groupUnitat);

        // 4. Assemblatge
        return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerSelectCols + queryAgrupacio + " AS agrupacio, " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    private String generateUnionSubquery(String queryConditions, List<IndicadorAgregacio> indicadors, String dimensioAgrupacioCodi, List<IndicadorAgregacio> ordenOriginal) {
        if (indicadors.isEmpty()) return "";

        // 1. Estructura base
        String queryAgrupacio = getDimensionValueQuery(dimensioAgrupacioCodi);
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), null);

        // 2. Agrupació interna
        String innerGroupingCols = getInnerGroupingCols(indicadors.get(0));
        String innerSelectCols = innerGroupingCols.isEmpty() ? "" : innerGroupingCols + ", ";
        String innerGroupBy = innerGroupingCols.isEmpty() ? "GROUP BY " + queryAgrupacio : "GROUP BY " + innerGroupingCols + ", " + queryAgrupacio;

        // 3. Càlculs
        String querySelect = ordenOriginal.stream().map(ind -> {
            if (indicadors.contains(ind)) {
                return getSimpleQuerySelect(ind.getAgregacio(), ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_DATA);
            }
            String suffix = getIndicadorSuffix(ind.getIndicadorCodi(), resolveUnitat(ind, null));
            return "null AS " + getResultAlias(ind.getAgregacio()) + suffix;
        }).collect(Collectors.joining(", "));

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, groupUnitat);

        // 4. Assemblatge
        return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerSelectCols + queryAgrupacio + " AS agrupacio, " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") GROUP BY agrupacio";
    }

    private static String generaUnionQuery(List<IndicadorAgregacio> allIndicadors, String unionSubqueries) {
        // 1. Càlculs de columnes externes
        Set<String> allResultColumns = allIndicadors.stream().map(ind -> {
            String suffix = getIndicadorSuffix(ind.getIndicadorCodi(), resolveUnitat(ind, null));
            return getResultAlias(ind.getAgregacio()) + suffix;
        }).collect(Collectors.toCollection(LinkedHashSet::new));

        String outerSelect = allResultColumns.stream().map(col -> "MAX(" + col + ") as " + col).collect(Collectors.joining(", "));

        // 2. Assemblatge
        return "SELECT agrupacio, " + outerSelect + " FROM (" + unionSubqueries + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    // ====================================================================================
    // GENERACIÓ DE CONSULTES DE GRÀFIC (UNION)
    // ====================================================================================

    private String generateGraficSingleGroupQuery(String queryConditions, List<IndicadorAgregacio> indicadors, PeriodeUnitat tempsAgregacio) {
        // 1. Estructura base
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), tempsAgregacio);
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);
        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true).replace("t.", "");

        // 2. Agrupació interna
        String innerGroupingCols = getChartInnerGroupingCols(indicadors.get(0), tempsAgregacio);
        String innerGroupBy = innerGroupingCols.isEmpty() ? "" : "GROUP BY " + innerGroupingCols;

        // 3. Càlculs
        String querySelect = indicadors.stream().map(ind -> {
            TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
            return getSimpleQuerySelect(realAgregacio, ind.getIndicadorCodi(), resolveUnitat(ind, tempsAgregacio), ORDRE_DIA_CALENDARI,
                getCalendariValorColumnName(ind, indicadors, resolveUnitat(ind, tempsAgregacio)));
        }).collect(Collectors.joining(", "));

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, groupUnitat);

        // 4. Assemblatge
        boolean hasDataCols = indicadors.stream().anyMatch(ind -> TableColumnsEnum.FIRST_SEEN.equals(ind.getAgregacio()) || TableColumnsEnum.LAST_SEEN.equals(ind.getAgregacio()));
        if (hasDataCols) {
            return "SELECT agrupacio, " + querySelect +
                " FROM ( SELECT " + innerGroupingCols + ", " + queryAgrupacio + " AS agrupacio, " + subQuerySelects +
                BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") " +
                " GROUP BY agrupacio ORDER BY agrupacio";
        }

        PeriodeUnitat innerUnitat = getChartInnerUnitat(indicadors.get(0), tempsAgregacio);
        String periodeCamps = innerGroupingCols.replace("t.", "");
        String coalesceCols = getTaulaSubQueryCoalesceColumns(indicadors, groupUnitat);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", " + coalesceCols +
            " FROM " + getPeriodesRangeQuery(innerUnitat) + " periodes " +
            " LEFT JOIN ( SELECT " + innerGroupingCols + ", " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
    }

    private String generateGraficUnionSubquery(String queryConditions, List<IndicadorAgregacio> indicadors, PeriodeUnitat tempsAgregacio, List<IndicadorAgregacio> ordenOriginal) {
        if (indicadors.isEmpty()) return "";

        // 1. Estructura base
        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true).replace("t.", "");
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), tempsAgregacio);

        // 2. Agrupació interna
        String innerGroupingCols = getChartInnerGroupingCols(indicadors.get(0), tempsAgregacio);
        String innerGroupBy = innerGroupingCols.isEmpty() ? "" : "GROUP BY " + innerGroupingCols;

        // 3. Càlculs
        String querySelect = ordenOriginal.stream().map(ind -> {
            TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
            if (indicadors.contains(ind)) {
                return getSimpleQuerySelect(realAgregacio, ind.getIndicadorCodi(), resolveUnitat(ind, tempsAgregacio), ORDRE_DIA_CALENDARI,
                    getCalendariValorColumnName(ind, indicadors, resolveUnitat(ind, tempsAgregacio)));
            }
            String suffix = getIndicadorSuffix(ind.getIndicadorCodi(), resolveUnitat(ind, tempsAgregacio));
            return "null AS " + getResultAlias(realAgregacio) + suffix;
        }).collect(Collectors.joining(", "));

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, groupUnitat);

        // 4. Assemblatge
        boolean hasDataCols = indicadors.stream().anyMatch(ind -> TableColumnsEnum.FIRST_SEEN.equals(ind.getAgregacio()) || TableColumnsEnum.LAST_SEEN.equals(ind.getAgregacio()));
        if (hasDataCols) {
            return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
                " FROM ( SELECT " + innerGroupingCols + ", " + subQuerySelects + BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") " +
                " GROUP BY " + outerGroupingCols;
        }

        PeriodeUnitat innerUnitat = getChartInnerUnitat(indicadors.get(0), tempsAgregacio);
        String periodeCamps = innerGroupingCols.replace("t.", "");
        String coalesceCols = getTaulaSubQueryCoalesceColumns(indicadors, groupUnitat);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", " + coalesceCols +
            " FROM " + getPeriodesRangeQuery(innerUnitat) + " periodes " +
            " LEFT JOIN ( SELECT " + innerGroupingCols + ", " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols;
    }

    private String generateGraficUnionQuery(List<IndicadorAgregacio> allIndicadors, String unionSubqueries, PeriodeUnitat tempsAgregacio) {
        // 1. Càlculs de columnes externes
        Set<String> allResultColumns = allIndicadors.stream().map(ind -> {
            TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
            String suffix = getIndicadorSuffix(ind.getIndicadorCodi(), resolveUnitat(ind, tempsAgregacio));
            return getResultAlias(realAgregacio) + suffix;
        }).collect(Collectors.toCollection(LinkedHashSet::new));

        String outerSelect = allResultColumns.stream().map(col -> "MAX(" + col + ") as " + col).collect(Collectors.joining(", "));

        // 2. Assemblatge
        return "SELECT agrupacio, " + outerSelect + " FROM (" + unionSubqueries + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    /**
     * Genera les columnes de valor de la subconsulta del calendari sintètic. Per a les agregacions existents
     * s'envolten amb COALESCE(..., 0) per garantir que els períodes sense dades mostrin 0 en lloc de NULL; per a les
     * que ignoren els dies sense dades (MAX, MIN, INITIAL, FINAL, DIFFERENCE) es deixa el NULL del LEFT JOIN. Es
     * decideix per indicador: si un mateix indicador necessita totes dues variants, la columna sense COALESCE
     * s'anomena raw_fets.
     */
    private String getTaulaSubQueryCoalesceColumns(List<IndicadorAgregacio> indicadorsAgregacio, PeriodeUnitat unitatParaSuffix) {
        Map<String, List<IndicadorAgregacio>> perCodi = new LinkedHashMap<>();
        indicadorsAgregacio.forEach(ind -> perCodi.computeIfAbsent(ind.getIndicadorCodi(), k -> new ArrayList<>()).add(ind));
        return perCodi.values().stream()
            .map(grup -> {
                String suffix = getIndicadorSuffix(grup.get(0).getIndicadorCodi(), unitatParaSuffix);
                boolean ambCoalesce = grup.stream().anyMatch(ind -> !ignoraDiesSenseDades(ind));
                boolean senseCoalesce = grup.stream().anyMatch(PostgreSQLFetRepositoryDialect::ignoraDiesSenseDades);
                List<String> columnes = new ArrayList<>();
                if (ambCoalesce) {
                    columnes.add("COALESCE(agg.sum_fets" + suffix + ", 0) AS sum_fets" + suffix);
                }
                if (senseCoalesce) {
                    columnes.add("agg.sum_fets" + suffix + " AS " + (ambCoalesce ? RAW_FETS : "sum_fets") + suffix);
                }
                return String.join(", ", columnes);
            })
            .collect(Collectors.joining(", "));
    }

    /**
     * Nom de la columna de valor (sense sufix) que ha de llegir la consulta externa per a un indicador d'un grup
     * que passa pel calendari sintètic (vegeu {@link #getTaulaSubQueryCoalesceColumns}).
     */
    private static String getCalendariValorColumnName(IndicadorAgregacio ind, List<IndicadorAgregacio> grup, PeriodeUnitat unitat) {
        String suffix = getIndicadorSuffix(ind.getIndicadorCodi(), unitat);
        if (ignoraDiesSenseDades(ind) && grup.stream().anyMatch(altre ->
                Objects.equals(altre.getIndicadorCodi(), ind.getIndicadorCodi()) && !ignoraDiesSenseDades(altre))) {
            return RAW_FETS + suffix;
        }
        return "sum_fets" + suffix;
    }

    /** Columna de valor del calendari sintètic per a un únic indicador (amb COALESCE només si no ignora els dies sense dades). */
    private static String getCalendariValorColumn(IndicadorAgregacio ind, String suffix) {
        return ignoraDiesSenseDades(ind)
            ? "agg.sum_fets" + suffix + " AS sum_fets" + suffix
            : "COALESCE(agg.sum_fets" + suffix + ", 0) AS sum_fets" + suffix;
    }

    // ====================================================================================
    // UTILS DE FORMAT I SELECT
    // ====================================================================================

    private String getTaulaSubQuerySelects(List<IndicadorAgregacio> indicadorsAgregacio, PeriodeUnitat unitatParaSuffix) {
        Map<String, IndicadorAgregacio> unics = new LinkedHashMap<>();
        indicadorsAgregacio.forEach(ind -> unics.putIfAbsent(ind.getIndicadorCodi(), ind));
        return unics.values().stream()
            .map(ind -> getSumIndicadorQuery(ind) + getIndicadorSuffix(ind.getIndicadorCodi(), unitatParaSuffix))
            .collect(Collectors.joining(", "));
    }

    private String getSimpleQuerySelect(TableColumnsEnum agregacio, String indicadorCodi, PeriodeUnitat unitat, String ordreDia) {
        return getSimpleQuerySelect(agregacio, indicadorCodi, unitat, ordreDia, "sum_fets" + getIndicadorSuffix(indicadorCodi, unitat));
    }

    /**
     * Expressió de la consulta externa per a una agregació.
     *
     * @param ordreDia columnes que ordenen els dies de la subconsulta interna (per a INITIAL, FINAL i DIFFERENCE)
     * @param valor columna de la subconsulta interna amb el valor de l'indicador
     */
    private String getSimpleQuerySelect(TableColumnsEnum agregacio, String indicadorCodi, PeriodeUnitat unitat, String ordreDia, String valor) {
        String suffix = getIndicadorSuffix(indicadorCodi, unitat);
        String alias = " AS " + getResultAlias(agregacio) + suffix;
        switch (agregacio) {
            case AVERAGE: return "AVG(" + valor + ")" + alias;
            case FIRST_SEEN: return "CASE WHEN SUM(" + valor + ") > 0 THEN MIN(data) ELSE NULL END" + alias;
            case LAST_SEEN: return "CASE WHEN SUM(" + valor + ") > 0 THEN MAX(data) ELSE NULL END" + alias;
            case MAX: return "MAX(" + valor + ")" + alias;
            case MIN: return "MIN(" + valor + ")" + alias;
            case INITIAL: return getValorInicial(valor, ordreDia) + alias;
            case FINAL: return getValorFinal(valor, ordreDia) + alias;
            case DIFFERENCE: return getValorFinal(valor, ordreDia) + " - " + getValorInicial(valor, ordreDia) + alias;
            default: return "SUM(" + valor + ")" + alias;
        }
    }

    /** Valor del primer dia amb valor no nul (el FILTER descarta els dies amb valor NULL). */
    private static String getValorInicial(String valor, String ordreDia) {
        return "(ARRAY_AGG(" + valor + " ORDER BY " + ordreDia + ") FILTER (WHERE " + valor + " IS NOT NULL))[1]";
    }

    /** Valor del darrer dia amb valor no nul (el FILTER descarta els dies amb valor NULL). */
    private static String getValorFinal(String valor, String ordreDia) {
        String ordreDesc = Arrays.stream(ordreDia.split(",\\s*")).map(c -> c.trim() + " DESC").collect(Collectors.joining(", "));
        return "(ARRAY_AGG(" + valor + " ORDER BY " + ordreDesc + ") FILTER (WHERE " + valor + " IS NOT NULL))[1]";
    }

    private static String getResultAlias(TableColumnsEnum agregacio) {
        return agregacio != null ? agregacio.getResultAlias() : TableColumnsEnum.SUM.getResultAlias();
    }

    private static String getIndicadorSuffix(String indicadorCodi, PeriodeUnitat unitat) {
        String base = indicadorCodi != null ? "_" + indicadorCodi : "";
        return unitat != null ? base + "_" + unitat.name() : base;
    }

    private static String getSumIndicadorQuery(String indicadorCodi) {
        return String.format(SUM_INDICADOR_TEMPLATE, indicadorCodi);
    }

    /**
     * Com {@link #getSumIndicadorQuery(String)}, però si l'indicador és una FORMULA (té termesFormula), en
     * lloc d'un únic JSON_VALUE genera la suma/resta dels JSON_VALUE de tots els seus indicadors component
     * -dins del mateix SUM(...), perquè el càlcul es faci fila a fila abans d'agregar-.
     */
    private static String getSumIndicadorQuery(IndicadorAgregacio indicadorAgregacio) {
        List<IndicadorFormulaTermeResolt> termes = indicadorAgregacio != null ? indicadorAgregacio.getTermesFormula() : null;
        if (termes == null || termes.isEmpty()) {
            return getSumIndicadorQuery(indicadorAgregacio.getIndicadorCodi());
        }
        String expressio = termes.stream()
            .map(terme -> (OperadorFormulaEnum.RESTA.equals(terme.getOperador()) ? "- " : "+ ")
                + String.format(INDICADOR_VALUE_EXPR_TEMPLATE, terme.getIndicadorCodi()))
            .collect(Collectors.joining(" "));
        if (expressio.startsWith("+ ")) {
            expressio = expressio.substring(2);
        }
        return " SUM(" + expressio + ") AS sum_fets";
    }

    private static String getDimensionValueQuery(String dimensioCodi) {
        return String.format(DIMENSION_VALUE_TEMPLATE, dimensioCodi);
    }

    static String generateDimensionConditions(Map<String, List<String>> dimensionsFiltre) {
        if (dimensionsFiltre == null || dimensionsFiltre.isEmpty()) return "";
        return dimensionsFiltre.entrySet().stream()
            .filter(entry -> entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty())
            .map(entry -> {
                String codi = escapeSqlLiteral(entry.getKey());
                List<String> valors = entry.getValue();
                if (valors.size() == 1) {
                    return " AND " + getDimensionValueQuery(codi) + "= '" + escapeSqlLiteral(valors.get(0)) + "' ";
                } else {
                    String valorsStr = valors.stream().map(valor -> "'" + escapeSqlLiteral(valor) + "'").collect(Collectors.joining(","));
                    return " AND " + getDimensionValueQuery(codi) + " IN (" + valorsStr + ") ";
                }
            }).collect(Collectors.joining(" "));
    }

    private static String generateGraficAgrupacioConditions(PeriodeUnitat tempsAgregacio) {
        // NOTA: S'afegeix ::text a LPAD per garantir compatibilitat estricta a PostgreSQL
        switch (tempsAgregacio) {
            case SETMANA: return "anualitat || '/' || LPAD(setmana::text, 2, '0')";
            case MES: return "anualitat || '/' || LPAD(mes::text, 2, '0')";
            case TRIMESTRE: return "anualitat || '/' || trimestre";
            case ANY: return "anualitat";
            default: return "anualitat || '/' || LPAD(mes::text, 2, '0') || '/' || LPAD(dia::text, 2, '0')";
        }
    }

    private int getPeriodLevel(PeriodeUnitat unitat) {
        if (unitat == null) return 0;
        switch (unitat) {
            case DIA: return 1;
            case SETMANA: return 2;
            case MES: return 3;
            case TRIMESTRE: return 4;
            case ANY: return 5;
            default: return 0;
        }
    }

    private TableColumnsEnum getRealGraficAgregacio(TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio, PeriodeUnitat tempsAgregacio) {
        if (agregacio == TableColumnsEnum.AVERAGE && unitatAgregacio != null && tempsAgregacio != null) {
            if (getPeriodLevel(unitatAgregacio) > getPeriodLevel(tempsAgregacio)) {
                return TableColumnsEnum.SUM;
            }
        }
        return agregacio;
    }

    // ====================================================================================
    // SEGURETAT I PROTECCIÓ SQL
    // ====================================================================================

    /**
     * Genera la condició de seguretat d'entitat/òrgan.
     * Si la restricció és aplicable però no hi ha valors permesos, denega l'accés (fail-closed: "AND 1 = 0").
     */
    private static String generateSecurityCondition(SeguretatFiltreSql seguretat) {
        if (seguretat == null || !seguretat.isActiva()) {
            return "";
        }
        List<String> clausules = new java.util.ArrayList<>();
        if (seguretat.getDimensioEntitatCodi() != null && seguretat.getValorsEntitatPermesos() != null && !seguretat.getValorsEntitatPermesos().isEmpty()) {
            clausules.add(buildSecurityInClause(seguretat.getDimensioEntitatCodi(), seguretat.getValorsEntitatPermesos()));
        }
        if (seguretat.getDimensioOrganCodi() != null && seguretat.getValorsOrganPermesos() != null && !seguretat.getValorsOrganPermesos().isEmpty()) {
            clausules.add(buildSecurityInClause(seguretat.getDimensioOrganCodi(), seguretat.getValorsOrganPermesos()));
        }
        if (clausules.isEmpty()) {
            return " AND 1 = 0 "; // Denega la consulta si hi ha seguretat activa però sense permisos
        }
        return " AND (" + String.join(" OR ", clausules) + ") ";
    }

    /**
     * Construeix una clàusula IN per a la seguretat, escapant els valors.
     */
    private static String buildSecurityInClause(String dimensioCodi, List<String> valors) {
        String valorsStr = valors.stream().map(v -> "'" + escapeSqlLiteral(v) + "'").collect(Collectors.joining(","));
        return getDimensionValueQuery(escapeSqlLiteral(dimensioCodi)) + " IN (" + valorsStr + ")";
    }

    /**
     * Escapa cometes simples per evitar SQL Injection.
     * Els valors de dimensions poden venir de fonts externes i no són de confiança directa.
     */
    private static String escapeSqlLiteral(String value) {
        return value == null ? null : value.replace("'", "''");
    }

    private String getPeriodesRangeQuery(PeriodeUnitat unitat) {
        String cols = getTimeGroupingColumns(unitat, false).replace("t.", "");
        // generate_series genera un dia per cada dia entre dataInici i dataFi
        return "(SELECT DISTINCT " + cols + " FROM (" +
            "SELECT EXTRACT(YEAR FROM d)::int AS anualitat, EXTRACT(QUARTER FROM d)::int AS trimestre, " +
            "EXTRACT(MONTH FROM d)::int AS mes, EXTRACT(WEEK FROM d)::int AS setmana, EXTRACT(DAY FROM d)::int AS dia " +
            "FROM generate_series(:dataInici, :dataFi, '1 day'::interval) d" +
            ") cal)";
    }

    private static String qualifyColumns(String tableAlias, String columns) {
        return java.util.Arrays.stream(columns.split(",\\s*"))
            .map(c -> tableAlias + "." + c.trim())
            .collect(Collectors.joining(", "));
    }

    private static String getPeriodesJoinCondition(String leftAlias, String rightAlias, String columns) {
        return java.util.Arrays.stream(columns.split(",\\s*"))
            .map(c -> leftAlias + "." + c.trim() + " = " + rightAlias + "." + c.trim())
            .collect(Collectors.joining(" AND "));
    }
}
