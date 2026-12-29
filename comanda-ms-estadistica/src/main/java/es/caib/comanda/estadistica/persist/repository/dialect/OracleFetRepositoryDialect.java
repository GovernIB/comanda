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
 * Implementació d'Oracle del FetRepositoryDialect.
 * Proveeix consultes SQL específiques per a la base de dades Oracle.
 * Gestiona la construcció de consultes per obtenir estadístiques i fets amb diferents nivells d'agrupació i filtres dimensionals.
 */
@Component
public class OracleFetRepositoryDialect implements FetRepositoryDialect {

    private static final String BASE_JOIN = " FROM com_est_fet f JOIN com_est_temps t ON f.temps_id = t.id ";
    private static final String BASE_WHERE_ENTORN = " WHERE f.entorn_app_id = :entornAppId ";
    private static final String FILTER_BETWEEN = " AND t.data BETWEEN :dataInici AND :dataFi ";
    private static final String FILTER_DATE = " AND t.data = :data ";
    private static final String BASE_WHERE = BASE_WHERE_ENTORN + FILTER_BETWEEN;
    private static final String SUM_INDICADOR_TEMPLATE = " SUM(JSON_VALUE(f.indicadors_json, '$.\"%s\"' RETURNING NUMBER)) AS sum_fets";
    private static final String DIMENSION_VALUE_TEMPLATE = " JSON_VALUE(f.dimensions_json, '$.\"%s\"') ";
    private static final String INDICADOR_VALUE_EXPR_TEMPLATE = "JSON_VALUE(f.indicadors_json, '$.\"%s\"' RETURNING NUMBER)";
    private static final int MAX_IDENTIFIER_LENGTH = 128;
    private static final int ORACLE_MAX_IN_ELEMENTS = 1000;
    /** Columna per ordenar els dies quan la subconsulta interna agrupa per t.data (consulta simple i taula). */
    private static final String ORDRE_DIA_DATA = "data";
    /** Columnes per ordenar els dies quan la subconsulta interna és el calendari sintètic (gràfics). */
    private static final String ORDRE_DIA_CALENDARI = "anualitat, mes, dia";
    /** Expressió SQL per obtenir l'any de setmana ISO a partir de {@code t.data} (sense alterar {@code t.anualitat}). */
    private static final String ISO_ANUALITAT_EXPR = "TO_NUMBER(TO_CHAR(t.data, 'IYYY'))";
    private static final String ISO_ANUALITAT_SELECT = ISO_ANUALITAT_EXPR + " AS iso_anualitat";
    /** Prefix de la columna de valor sense COALESCE quan conviu amb la mateixa columna amb COALESCE. */
    private static final String RAW_FETS = "raw_fets";

    @Override
    public String getFindByEntornAppIdAndTempsDataBetweenAndDimensionValueQuery() {
        return "SELECT f.*" + BASE_JOIN + BASE_WHERE + " AND REGEXP_SUBSTR(f.dimensions_json, '\"' || :dimensioCodi || '\"[[:space:]]*:[[:space:]]*\"([^\"]*)\"', 1, 1, NULL, 1) = :dimensioValor";
    }

    @Override
    public String getFindByEntornAppIdAndTempsDataBetweenAndDimensionValuesQuery() {
        return "SELECT f.* " + BASE_JOIN + BASE_WHERE + " AND REGEXP_SUBSTR(f.dimensions_json, '\"' || :dimensioCodi || '\"[[:space:]]*:[[:space:]]*\"([^\"]*)\"', 1, 1, NULL, 1) IN (:dimensioValor)";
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
        String innerGroupingAliases = getInnerGroupingColsForSingle(agregacio, effectiveUnitat);
        String innerSelectCols = innerGroupingAliases.isEmpty() ? "" : toInnerSelectCols(innerGroupingAliases) + ", ";
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "" : " GROUP BY " + toInnerGroupByCols(innerGroupingAliases);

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
        String innerGroupingAliases = getChartInnerGroupingCols(indicadorAgregacio, tempsAgregacio);
        String innerSelectExprs = toInnerSelectCols(innerGroupingAliases);
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "" : " GROUP BY " + toInnerGroupByCols(innerGroupingAliases);

        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true);
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);

        PeriodeUnitat effectiveUnitat = resolveChartUnitat(indicadorAgregacio, tempsAgregacio);
        TableColumnsEnum realAgregacio = getRealGraficAgregacio(indicadorAgregacio.getAgregacio(), indicadorAgregacio.getUnitatAgregacio(), tempsAgregacio);
        String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);
        String outerSelect = getSimpleQuerySelect(realAgregacio, indicadorAgregacio.getIndicadorCodi(), effectiveUnitat, ORDRE_DIA_CALENDARI);

        if (TableColumnsEnum.FIRST_SEEN.equals(indicadorAgregacio.getAgregacio()) ||
            TableColumnsEnum.LAST_SEEN.equals(indicadorAgregacio.getAgregacio())) {
            String dataInnerAliases = innerGroupingAliases.isEmpty() ? "data" : innerGroupingAliases + ", data";
            return "SELECT " + queryAgrupacio + " AS agrupacio, " + outerSelect +
                " FROM ( SELECT " + toInnerSelectCols(dataInnerAliases) + ", " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + toInnerGroupByCols(dataInnerAliases) + ") " +
                " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
        }

        String periodeCamps = innerGroupingAliases;
        String suffix = getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + outerSelect +
            " FROM ( SELECT " +
            qualifyColumns("periodes", periodeCamps) + ", " +
            getCalendariValorColumn(realAgregacio, suffix) + " " +
            " FROM " + getPeriodesRangeQueryByCols(periodeCamps) + " periodes " +
            " LEFT JOIN ( SELECT " + innerSelectExprs + ", " + innerSumSelect +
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
        String innerGroupingAliases = getChartInnerGroupingCols(indicadorAgregacio, tempsAgregacio);
        String innerSelectExprs = toInnerSelectCols(innerGroupingAliases);
        String innerGroupByExprs = toInnerGroupByCols(innerGroupingAliases);
        String innerGroupBy = innerGroupByExprs.isEmpty() ? " GROUP BY " + queryDescomposicio : " GROUP BY " + innerGroupByExprs + ", " + queryDescomposicio;

        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true);
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);

        // 3. Càlculs
        PeriodeUnitat effectiveUnitat = resolveChartUnitat(indicadorAgregacio, tempsAgregacio);
        TableColumnsEnum realAgregacio = getRealGraficAgregacio(indicadorAgregacio.getAgregacio(), indicadorAgregacio.getUnitatAgregacio(), tempsAgregacio);

        String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);
        String outerSelect = getSimpleQuerySelect(realAgregacio, indicadorAgregacio.getIndicadorCodi(), effectiveUnitat, ORDRE_DIA_CALENDARI);

        // 4. Assemblatge
        if (TableColumnsEnum.FIRST_SEEN.equals(indicadorAgregacio.getAgregacio()) ||
            TableColumnsEnum.LAST_SEEN.equals(indicadorAgregacio.getAgregacio())) {
            String dataInnerAliases = innerGroupingAliases.isEmpty() ? "data" : innerGroupingAliases + ", data";
            return "SELECT " + queryAgrupacio + " AS agrupacio, descomposicio, " + outerSelect +
                " FROM ( SELECT " + toInnerSelectCols(dataInnerAliases) + ", " + queryDescomposicio + " AS descomposicio, " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + toInnerGroupByCols(dataInnerAliases) + ", " + queryDescomposicio + ") " +
                " GROUP BY " + outerGroupingCols + ", descomposicio ORDER BY agrupacio, descomposicio";
        }

        String suffix = getIndicadorSuffix(indicadorAgregacio.getIndicadorCodi(), effectiveUnitat);

        // Per a agregacions que ignoren els dies sense dades, agregam abans del LEFT JOIN amb el calendari
        // per evitar generar files fantasma (descomposicio = NULL) als períodes amb dades parcials.
        if (ignoraDiesSenseDades(realAgregacio)) {
            String resultCol = getResultAlias(realAgregacio) + suffix;
            String outerAgrupacio = generateGraficAgrupacioConditions("periodes", tempsAgregacio);
            return "SELECT " + outerAgrupacio + " AS agrupacio, res.descomposicio AS descomposicio, res." + resultCol + " AS " + resultCol +
                " FROM " + getPeriodesRangeQuery(tempsAgregacio) + " periodes " +
                " LEFT JOIN ( SELECT " + outerGroupingCols + ", descomposicio, " + outerSelect +
                " FROM ( SELECT " + innerSelectExprs + ", " + queryDescomposicio + " AS descomposicio, " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + innerGroupBy +
                " ) agg GROUP BY " + outerGroupingCols + ", descomposicio ) res " +
                " ON " + getPeriodesJoinCondition("periodes", "res", outerGroupingCols) +
                " ORDER BY agrupacio, descomposicio";
        }

        String periodeCamps = innerGroupingAliases;

        return "SELECT " + queryAgrupacio + " AS agrupacio, descomposicio, " + outerSelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", descomposicio, " +
            getCalendariValorColumn(realAgregacio, suffix) + " " +
            " FROM " + getPeriodesRangeQueryByCols(periodeCamps) + " periodes " +
            " LEFT JOIN ( SELECT " + innerSelectExprs + ", " + queryDescomposicio + " AS descomposicio, " + innerSumSelect +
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

        // 2. Agregacions que requereixen pre-agregació temporal (AVERAGE, MAX, MIN, INITIAL, FINAL, DIFFERENCE, FIRST_SEEN, LAST_SEEN)
        TableColumnsEnum agregacio = indicadorAgregacio.getAgregacio();
        if (ignoraDiesSenseDades(indicadorAgregacio)
                || TableColumnsEnum.FIRST_SEEN.equals(agregacio)
                || TableColumnsEnum.LAST_SEEN.equals(agregacio)) {
            String indicadorCodi = indicadorAgregacio.getIndicadorCodi();
            PeriodeUnitat unitat = resolveUnitat(indicadorAgregacio, null);
            String innerGroupingAliases = getInnerGroupingCols(indicadorAgregacio);
            String innerSelectCols = innerGroupingAliases.isEmpty() ? "" : toInnerSelectCols(innerGroupingAliases) + ", ";
            String innerGroupBy = innerGroupingAliases.isEmpty() ? queryDescomposicio : toInnerGroupByCols(innerGroupingAliases) + ", " + queryDescomposicio;
            String innerSumSelect = getSumIndicadorQuery(indicadorAgregacio) + getIndicadorSuffix(indicadorCodi, unitat);
            String querySelect = getSimpleQuerySelect(agregacio, indicadorCodi, unitat, ORDRE_DIA_DATA);
            return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerSelectCols + queryDescomposicio + " AS agrupacio, " + innerSumSelect +
                BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + innerGroupBy + ") sub GROUP BY agrupacio ORDER BY agrupacio";
        }

        // 3. Assemblatge (consulta plana, sense subconsulta)
        return "SELECT " + queryDescomposicio + " AS agrupacio, " + getSumIndicadorQuery(indicadorAgregacio) +
            BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + queryDescomposicio + " ORDER BY agrupacio";
    }

    @Override
    public String getGraficVarisIndicadorsQuery(Map<String, List<String>> dimensionsFiltre, List<IndicadorAgregacio> indicadorsAgregacio,
              PeriodeUnitat tempsAgregacio, SeguretatFiltreSql seguretat) {
        List<String> uniqueAliases = buildUniqueResultAliases(indicadorsAgregacio, tempsAgregacio);
        Map<String, List<Integer>> indicesPerGrup = new LinkedHashMap<>();
        for (int i = 0; i < indicadorsAgregacio.size(); i++) {
            String key = getChartGroupingKey(indicadorsAgregacio.get(i), tempsAgregacio);
            indicesPerGrup.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
        }
        String fullQueryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);

        if (indicesPerGrup.size() == 1) {
            return generateGraficSingleGroupQuery(fullQueryConditions, indicadorsAgregacio, uniqueAliases, tempsAgregacio);
        }

        String unionSubqueries = indicesPerGrup.values().stream()
            .map(grupIndices -> generateGraficUnionSubquery(fullQueryConditions, grupIndices, tempsAgregacio, indicadorsAgregacio, uniqueAliases))
            .collect(Collectors.joining(" UNION ALL "));

        return generateGraficUnionQuery(uniqueAliases, unionSubqueries);
    }

    @Override
    public String getTaulaQuery(Map<String, List<String>> dimensionsFiltre, List<IndicadorAgregacio> indicadorsAgregacio,
              String dimensioAgrupacioCodi, SeguretatFiltreSql seguretat) {
        List<String> uniqueAliases = buildUniqueResultAliases(indicadorsAgregacio, null);
        Map<String, List<Integer>> indicesPerGrup = new LinkedHashMap<>();
        for (int i = 0; i < indicadorsAgregacio.size(); i++) {
            String key = getInnerGroupingCols(indicadorsAgregacio.get(i));
            indicesPerGrup.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
        }
        String fullQueryConditions = generateDimensionConditions(dimensionsFiltre) + generateSecurityCondition(seguretat);

        if (indicesPerGrup.size() == 1) {
            return generateTaulaQuerySingleGroup(fullQueryConditions, indicadorsAgregacio, uniqueAliases, dimensioAgrupacioCodi);
        }

        String unionSubqueries = indicesPerGrup.values().stream()
            .map(grupIndices -> generateUnionSubquery(fullQueryConditions, grupIndices, dimensioAgrupacioCodi, indicadorsAgregacio, uniqueAliases))
            .collect(Collectors.joining(" UNION ALL "));

        return generaUnionQuery(uniqueAliases, unionSubqueries);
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
        return ignoraDiesSenseDades(ind != null ? ind.getAgregacio() : null);
    }

    private static boolean ignoraDiesSenseDades(TableColumnsEnum agregacio) {
        return agregacio != null && agregacio.isIgnoraDiesSenseDades();
    }

    private PeriodeUnitat resolveChartUnitat(IndicadorAgregacio ind, PeriodeUnitat tempsAgregacio) {
        PeriodeUnitat unitat = resolveUnitat(ind, tempsAgregacio);
        TableColumnsEnum agregacio = ind.getAgregacio();
        if (agregacio != null && agregacio.isUnitatAgregacioPermesa() && unitat != null && tempsAgregacio != null
                && getPeriodLevel(unitat) > getPeriodLevel(tempsAgregacio)) {
            return tempsAgregacio;
        }
        return unitat;
    }

    private List<String> buildUniqueResultAliases(List<IndicadorAgregacio> indicadors, PeriodeUnitat tempsAgregacio) {
        Set<String> usedLower = new HashSet<>();
        List<String> aliases = new ArrayList<>(indicadors.size());
        for (IndicadorAgregacio ind : indicadors) {
            TableColumnsEnum effectiveAgregacio = tempsAgregacio != null
                ? getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio)
                : ind.getAgregacio();
            PeriodeUnitat effectiveUnitat = tempsAgregacio != null
                ? resolveChartUnitat(ind, tempsAgregacio)
                : resolveUnitat(ind, null);
            String baseAlias = getResultAlias(effectiveAgregacio) + getIndicadorSuffix(ind.getIndicadorCodi(), effectiveUnitat);
            String candidate = truncateIdentifier(baseAlias, MAX_IDENTIFIER_LENGTH);
            int seq = 2;
            while (usedLower.contains(candidate.toLowerCase(Locale.ROOT))) {
                candidate = truncateIdentifier(baseAlias + "_" + seq++, MAX_IDENTIFIER_LENGTH);
            }
            usedLower.add(candidate.toLowerCase(Locale.ROOT));
            aliases.add(candidate);
        }
        return aliases;
    }

    /**
     * Construeix un mapa {@code indicadorCodi -> sufix SQL únic} per als àlies interns de subconsulta,
     * evitant col·lisions quan dos codis d'indicador distints es sanegen o es trunquen al mateix identificador
     * (p. ex. {@code ind-1} i {@code ind_1}, o {@code indA} i {@code inda} en SQL insensible a majúscules).
     */
    private static Map<String, String> buildUniqueInnerSuffixes(List<IndicadorAgregacio> indicadors, PeriodeUnitat unitat) {
        Map<String, String> suffixes = new LinkedHashMap<>();
        Set<String> usedLower = new HashSet<>();
        int maxSuffixLen = MAX_IDENTIFIER_LENGTH - 24;
        for (IndicadorAgregacio ind : indicadors) {
            String codi = ind.getIndicadorCodi();
            if (suffixes.containsKey(codi)) {
                continue;
            }
            String baseSuffix = getIndicadorSuffix(codi, unitat);
            String candidate = baseSuffix;
            int seq = 2;
            while (usedLower.contains(candidate.toLowerCase(Locale.ROOT))) {
                String disambiguated = baseSuffix + "_" + seq++;
                String stripped = disambiguated.startsWith("_") ? disambiguated.substring(1) : disambiguated;
                candidate = disambiguated.length() > maxSuffixLen
                    ? "_" + truncateIdentifier(stripped, maxSuffixLen - 1)
                    : disambiguated;
            }
            usedLower.add(candidate.toLowerCase(Locale.ROOT));
            suffixes.put(codi, candidate);
        }
        return suffixes;
    }

    private static String sanitizeIdentifierPart(String value) {
        if (value == null) return "";
        return value.replaceAll("[^a-zA-Z0-9_]", "_");
    }

    private static String truncateIdentifier(String identifier, int maxLength) {
        if (identifier == null || identifier.length() <= maxLength) {
            return identifier;
        }
        String hash = Integer.toHexString(identifier.hashCode());
        int prefixLen = Math.max(1, maxLength - hash.length() - 1);
        return identifier.substring(0, prefixLen) + "_" + hash;
    }

    private static String getTypedNull(TableColumnsEnum agregacio) {
        if (TableColumnsEnum.FIRST_SEEN.equals(agregacio) || TableColumnsEnum.LAST_SEEN.equals(agregacio)) {
            return "CAST(NULL AS DATE)";
        }
        return "CAST(NULL AS NUMBER)";
    }

    private String getTimeGroupingColumns(PeriodeUnitat unitat, boolean fallbackToDaily) {
        PeriodeUnitat u = unitat != null ? unitat : (fallbackToDaily ? PeriodeUnitat.DIA : null);
        if (u == null) return "";

        switch (u) {
            case DIA: return "anualitat, iso_anualitat, trimestre, mes, setmana, dia";
            case SETMANA: return "iso_anualitat, setmana";
            case MES: return "anualitat, trimestre, mes";
            case TRIMESTRE: return "anualitat, trimestre";
            case ANY: return "anualitat";
            default: return "anualitat, iso_anualitat, trimestre, mes, setmana, dia";
        }
    }

    private static String toInnerSelectCols(String aliasCols) {
        if (aliasCols == null || aliasCols.isEmpty()) return "";
        return Arrays.stream(aliasCols.split(",\\s*"))
            .map(String::trim)
            .map(c -> "iso_anualitat".equals(c) ? ISO_ANUALITAT_SELECT : "t." + c)
            .collect(Collectors.joining(", "));
    }

    private static String toInnerGroupByCols(String aliasCols) {
        if (aliasCols == null || aliasCols.isEmpty()) return "";
        return Arrays.stream(aliasCols.split(",\\s*"))
            .map(String::trim)
            .map(c -> "iso_anualitat".equals(c) ? ISO_ANUALITAT_EXPR : "t." + c)
            .collect(Collectors.joining(", "));
    }

    private String getInnerGroupingCols(IndicadorAgregacio ind) {
        if (ind.getAgregacio() == TableColumnsEnum.FIRST_SEEN || ind.getAgregacio() == TableColumnsEnum.LAST_SEEN) {
            return "data";
        }
        if (ignoraDiesSenseDades(ind)) {
            // Noves agregacions: a nivell de dia s'agrupa per t.data (necessari per ordenar inicial/final)
            PeriodeUnitat unitat = resolveUnitat(ind, null);
            return unitat == PeriodeUnitat.DIA ? "data" : getTimeGroupingColumns(unitat, false);
        }
        return getTimeGroupingColumns(ind.getUnitatAgregacio(), false);
    }

    private String getInnerGroupingColsForSingle(TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio) {
        if (agregacio == TableColumnsEnum.FIRST_SEEN || agregacio == TableColumnsEnum.LAST_SEEN || unitatAgregacio == PeriodeUnitat.DIA) {
            return "data";
        }
        return getTimeGroupingColumns(unitatAgregacio, false);
    }

    private String getChartInnerGroupingCols(IndicadorAgregacio ind, PeriodeUnitat defaultTemps) {
        PeriodeUnitat innerUnitat = getChartInnerUnitat(ind, defaultTemps);
        if (innerUnitat == PeriodeUnitat.SETMANA) {
            if (defaultTemps == PeriodeUnitat.MES) {
                return "anualitat, iso_anualitat, trimestre, mes, setmana";
            }
            if (defaultTemps == PeriodeUnitat.TRIMESTRE) {
                return "anualitat, iso_anualitat, trimestre, setmana";
            }
            if (defaultTemps == PeriodeUnitat.ANY) {
                return "anualitat, iso_anualitat, setmana";
            }
        }
        return getTimeGroupingColumns(innerUnitat, false);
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
            return "data";
        }
        PeriodeUnitat unitat = getChartInnerUnitat(ind, defaultTemps);
        return getTimeGroupingColumns(unitat, false);
    }

    // ====================================================================================
    // GENERACIÓ DE CONSULTES DE TAULA (UNION)
    // ====================================================================================

    private String generateTaulaQuerySingleGroup(String queryConditions, List<IndicadorAgregacio> indicadors, List<String> uniqueAliases, String dimensioAgrupacioCodi) {
        // 1. Estructura base
        String queryAgrupacio = getDimensionValueQuery(dimensioAgrupacioCodi);
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), null);

        // 2. Agrupació interna
        String innerGroupingAliases = getInnerGroupingCols(indicadors.get(0));
        String innerSelectCols = innerGroupingAliases.isEmpty() ? "" : toInnerSelectCols(innerGroupingAliases) + ", ";
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "GROUP BY " + queryAgrupacio : "GROUP BY " + toInnerGroupByCols(innerGroupingAliases) + ", " + queryAgrupacio;

        // 3. Càlculs
        Map<String, String> innerSuffixes = buildUniqueInnerSuffixes(indicadors, groupUnitat);
        List<String> selectParts = new ArrayList<>(indicadors.size());
        for (int i = 0; i < indicadors.size(); i++) {
            IndicadorAgregacio ind = indicadors.get(i);
            selectParts.add(getSimpleQuerySelect(ind.getAgregacio(), ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_DATA,
                "sum_fets" + innerSuffixes.get(ind.getIndicadorCodi()), uniqueAliases.get(i)));
        }
        String querySelect = String.join(", ", selectParts);
        String subQuerySelects = getTaulaSubQuerySelects(indicadors, innerSuffixes);

        // 4. Assemblatge
        return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerSelectCols + queryAgrupacio + " AS agrupacio, " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    private String generateUnionSubquery(String queryConditions, List<Integer> grupIndices, String dimensioAgrupacioCodi, List<IndicadorAgregacio> ordenOriginal, List<String> uniqueAliases) {
        if (grupIndices.isEmpty()) return "";

        List<IndicadorAgregacio> indicadors = grupIndices.stream().map(ordenOriginal::get).collect(Collectors.toList());
        Set<Integer> grupIndexSet = new HashSet<>(grupIndices);

        // 1. Estructura base
        String queryAgrupacio = getDimensionValueQuery(dimensioAgrupacioCodi);
        PeriodeUnitat groupUnitat = resolveUnitat(indicadors.get(0), null);

        // 2. Agrupació interna
        String innerGroupingAliases = getInnerGroupingCols(indicadors.get(0));
        String innerSelectCols = innerGroupingAliases.isEmpty() ? "" : toInnerSelectCols(innerGroupingAliases) + ", ";
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "GROUP BY " + queryAgrupacio : "GROUP BY " + toInnerGroupByCols(innerGroupingAliases) + ", " + queryAgrupacio;

        // 3. Càlculs
        Map<String, String> innerSuffixes = buildUniqueInnerSuffixes(indicadors, groupUnitat);
        List<String> selectParts = new ArrayList<>(ordenOriginal.size());
        for (int i = 0; i < ordenOriginal.size(); i++) {
            IndicadorAgregacio ind = ordenOriginal.get(i);
            String alias = uniqueAliases.get(i);
            if (grupIndexSet.contains(i)) {
                selectParts.add(getSimpleQuerySelect(ind.getAgregacio(), ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_DATA,
                    "sum_fets" + innerSuffixes.get(ind.getIndicadorCodi()), alias));
            } else {
                selectParts.add(getTypedNull(ind.getAgregacio()) + " AS " + alias);
            }
        }
        String querySelect = String.join(", ", selectParts);

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, innerSuffixes);

        // 4. Assemblatge
        return "SELECT agrupacio, " + querySelect + " FROM ( SELECT " + innerSelectCols + queryAgrupacio + " AS agrupacio, " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy + ") GROUP BY agrupacio";
    }

    private static String generaUnionQuery(List<String> uniqueAliases, String unionSubqueries) {
        // 1. Càlculs de columnes externes
        String outerSelect = uniqueAliases.stream().map(col -> "MAX(" + col + ") as " + col).collect(Collectors.joining(", "));

        // 2. Assemblatge
        return "SELECT agrupacio, " + outerSelect + " FROM (" + unionSubqueries + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    // ====================================================================================
    // GENERACIÓ DE CONSULTES DE GRÀFIC (UNION)
    // ====================================================================================

    private String generateGraficSingleGroupQuery(String queryConditions, List<IndicadorAgregacio> indicadors, List<String> uniqueAliases, PeriodeUnitat tempsAgregacio) {
        // 1. Estructura base
        PeriodeUnitat groupUnitat = resolveChartUnitat(indicadors.get(0), tempsAgregacio);
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);
        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true);

        // 2. Agrupació interna
        String innerGroupingAliases = getChartInnerGroupingCols(indicadors.get(0), tempsAgregacio);
        String innerSelectExprs = toInnerSelectCols(innerGroupingAliases);
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "" : "GROUP BY " + toInnerGroupByCols(innerGroupingAliases);

        // 3. Càlculs
        Map<String, String> innerSuffixes = buildUniqueInnerSuffixes(indicadors, groupUnitat);
        List<String> selectParts = new ArrayList<>(indicadors.size());
        for (int i = 0; i < indicadors.size(); i++) {
            IndicadorAgregacio ind = indicadors.get(i);
            TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
            selectParts.add(getSimpleQuerySelect(realAgregacio, ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_CALENDARI,
                getCalendariValorColumnName(ind, indicadors, innerSuffixes, tempsAgregacio), uniqueAliases.get(i)));
        }
        String querySelect = String.join(", ", selectParts);

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, innerSuffixes);

        // 4. Assemblatge
        boolean hasDataCols = indicadors.stream().anyMatch(ind -> TableColumnsEnum.FIRST_SEEN.equals(ind.getAgregacio()) || TableColumnsEnum.LAST_SEEN.equals(ind.getAgregacio()));
        if (hasDataCols) {
            String dataInnerAliases = innerGroupingAliases.isEmpty() ? "data" : innerGroupingAliases + ", data";
            return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
                " FROM ( SELECT " + toInnerSelectCols(dataInnerAliases) + ", " + subQuerySelects +
                BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + toInnerGroupByCols(dataInnerAliases) + ") " +
                " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
        }

        String periodeCamps = innerGroupingAliases;
        String coalesceCols = getTaulaSubQueryCoalesceColumns(indicadors, innerSuffixes, tempsAgregacio);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", " + coalesceCols +
            " FROM " + getPeriodesRangeQueryByCols(periodeCamps) + " periodes " +
            " LEFT JOIN ( SELECT " + innerSelectExprs + ", " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols + " ORDER BY agrupacio";
    }

    private String generateGraficUnionSubquery(String queryConditions, List<Integer> grupIndices, PeriodeUnitat tempsAgregacio, List<IndicadorAgregacio> ordenOriginal, List<String> uniqueAliases) {
        if (grupIndices.isEmpty()) return "";

        List<IndicadorAgregacio> indicadors = grupIndices.stream().map(ordenOriginal::get).collect(Collectors.toList());
        Set<Integer> grupIndexSet = new HashSet<>(grupIndices);

        // 1. Estructura base
        String outerGroupingCols = getTimeGroupingColumns(tempsAgregacio, true);
        String queryAgrupacio = generateGraficAgrupacioConditions(tempsAgregacio);
        PeriodeUnitat groupUnitat = resolveChartUnitat(indicadors.get(0), tempsAgregacio);

        // 2. Agrupació interna
        String innerGroupingAliases = getChartInnerGroupingCols(indicadors.get(0), tempsAgregacio);
        String innerSelectExprs = toInnerSelectCols(innerGroupingAliases);
        String innerGroupBy = innerGroupingAliases.isEmpty() ? "" : "GROUP BY " + toInnerGroupByCols(innerGroupingAliases);

        // 3. Càlculs
        Map<String, String> innerSuffixes = buildUniqueInnerSuffixes(indicadors, groupUnitat);
        List<String> selectParts = new ArrayList<>(ordenOriginal.size());
        for (int i = 0; i < ordenOriginal.size(); i++) {
            IndicadorAgregacio ind = ordenOriginal.get(i);
            TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
            String alias = uniqueAliases.get(i);
            if (grupIndexSet.contains(i)) {
                selectParts.add(getSimpleQuerySelect(realAgregacio, ind.getIndicadorCodi(), groupUnitat, ORDRE_DIA_CALENDARI,
                    getCalendariValorColumnName(ind, indicadors, innerSuffixes, tempsAgregacio), alias));
            } else {
                selectParts.add(getTypedNull(realAgregacio) + " AS " + alias);
            }
        }
        String querySelect = String.join(", ", selectParts);

        String subQuerySelects = getTaulaSubQuerySelects(indicadors, innerSuffixes);

        // 4. Assemblatge
        boolean hasDataCols = indicadors.stream().anyMatch(ind -> TableColumnsEnum.FIRST_SEEN.equals(ind.getAgregacio()) || TableColumnsEnum.LAST_SEEN.equals(ind.getAgregacio()));
        if (hasDataCols) {
            String dataInnerAliases = innerGroupingAliases.isEmpty() ? "data" : innerGroupingAliases + ", data";
            return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
                " FROM ( SELECT " + toInnerSelectCols(dataInnerAliases) + ", " + subQuerySelects + BASE_JOIN + BASE_WHERE + queryConditions + " GROUP BY " + toInnerGroupByCols(dataInnerAliases) + ") " +
                " GROUP BY " + outerGroupingCols;
        }

        String periodeCamps = innerGroupingAliases;
        String coalesceCols = getTaulaSubQueryCoalesceColumns(indicadors, innerSuffixes, tempsAgregacio);

        return "SELECT " + queryAgrupacio + " AS agrupacio, " + querySelect +
            " FROM ( SELECT " + qualifyColumns("periodes", periodeCamps) + ", " + coalesceCols +
            " FROM " + getPeriodesRangeQueryByCols(periodeCamps) + " periodes " +
            " LEFT JOIN ( SELECT " + innerSelectExprs + ", " + subQuerySelects +
            BASE_JOIN + BASE_WHERE + queryConditions + " " + innerGroupBy +
            " ) agg ON " + getPeriodesJoinCondition("periodes", "agg", periodeCamps) +
            ") " +
            " GROUP BY " + outerGroupingCols;
    }

    private String generateGraficUnionQuery(List<String> uniqueAliases, String unionSubqueries) {
        // 1. Càlculs de columnes externes
        String outerSelect = uniqueAliases.stream().map(col -> "MAX(" + col + ") as " + col).collect(Collectors.joining(", "));

        // 2. Assemblatge
        return "SELECT agrupacio, " + outerSelect + " FROM (" + unionSubqueries + ") GROUP BY agrupacio ORDER BY agrupacio";
    }

    /**
     * Genera les columnes de valor de la subconsulta del calendari sintètic. Per a les agregacions additives (SUM,
     * PERCENTAGE) s'envolten amb COALESCE(..., 0) per garantir que els períodes sense dades mostrin 0 en lloc de NULL;
     * per a les que ignoren els dies sense dades (AVERAGE, MAX, MIN, INITIAL, FINAL, DIFFERENCE) es deixa el NULL del
     * LEFT JOIN. Es decideix per indicador: si un mateix indicador necessita totes dues variants, la columna sense
     * COALESCE s'anomena raw_fets.
     */
    private String getTaulaSubQueryCoalesceColumns(List<IndicadorAgregacio> indicadorsAgregacio, Map<String, String> innerSuffixes, PeriodeUnitat tempsAgregacio) {
        Map<String, List<IndicadorAgregacio>> perCodi = new LinkedHashMap<>();
        indicadorsAgregacio.forEach(ind -> perCodi.computeIfAbsent(ind.getIndicadorCodi(), k -> new ArrayList<>()).add(ind));
        return perCodi.values().stream()
            .map(grup -> {
                String suffix = innerSuffixes.get(grup.get(0).getIndicadorCodi());
                boolean ambCoalesce = grup.stream().anyMatch(ind -> !ignoraDiesSenseDades(getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio)));
                boolean senseCoalesce = grup.stream().anyMatch(ind -> ignoraDiesSenseDades(getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio)));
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
    private String getCalendariValorColumnName(IndicadorAgregacio ind, List<IndicadorAgregacio> grup, Map<String, String> innerSuffixes, PeriodeUnitat tempsAgregacio) {
        String suffix = innerSuffixes.get(ind.getIndicadorCodi());
        TableColumnsEnum realAgregacio = getRealGraficAgregacio(ind.getAgregacio(), ind.getUnitatAgregacio(), tempsAgregacio);
        if (ignoraDiesSenseDades(realAgregacio) && grup.stream().anyMatch(altre ->
                Objects.equals(altre.getIndicadorCodi(), ind.getIndicadorCodi())
                    && !ignoraDiesSenseDades(getRealGraficAgregacio(altre.getAgregacio(), altre.getUnitatAgregacio(), tempsAgregacio)))) {
            return RAW_FETS + suffix;
        }
        return "sum_fets" + suffix;
    }

    /** Columna de valor del calendari sintètic per a un únic indicador (amb COALESCE només si no ignora els dies sense dades). */
    private static String getCalendariValorColumn(TableColumnsEnum agregacio, String suffix) {
        return ignoraDiesSenseDades(agregacio)
            ? "agg.sum_fets" + suffix + " AS sum_fets" + suffix
            : "COALESCE(agg.sum_fets" + suffix + ", 0) AS sum_fets" + suffix;
    }

    // ====================================================================================
    // UTILS DE FORMAT I SELECT
    // ====================================================================================

    private String getTaulaSubQuerySelects(List<IndicadorAgregacio> indicadorsAgregacio, Map<String, String> innerSuffixes) {
        Map<String, IndicadorAgregacio> unics = new LinkedHashMap<>();
        indicadorsAgregacio.forEach(ind -> unics.putIfAbsent(ind.getIndicadorCodi(), ind));
        return unics.values().stream()
            .map(ind -> getSumIndicadorQuery(ind) + innerSuffixes.get(ind.getIndicadorCodi()))
            .collect(Collectors.joining(", "));
    }

    private String getSimpleQuerySelect(TableColumnsEnum agregacio, String indicadorCodi, PeriodeUnitat unitat, String ordreDia) {
        return getSimpleQuerySelect(agregacio, indicadorCodi, unitat, ordreDia, "sum_fets" + getIndicadorSuffix(indicadorCodi, unitat));
    }

    private String getSimpleQuerySelect(TableColumnsEnum agregacio, String indicadorCodi, PeriodeUnitat unitat, String ordreDia, String valor) {
        String suffix = getIndicadorSuffix(indicadorCodi, unitat);
        return getSimpleQuerySelect(agregacio, indicadorCodi, unitat, ordreDia, valor, getResultAlias(agregacio) + suffix);
    }

    /**
     * Expressió de la consulta externa per a una agregació.
     *
     * @param ordreDia columnes que ordenen els dies de la subconsulta interna (per a INITIAL, FINAL i DIFFERENCE)
     * @param valor columna de la subconsulta interna amb el valor de l'indicador
     * @param resultAlias àlies de resultat de la columna (ja desambiguat si cal)
     */
    private String getSimpleQuerySelect(TableColumnsEnum agregacio, String indicadorCodi, PeriodeUnitat unitat, String ordreDia, String valor, String resultAlias) {
        String alias = " AS " + resultAlias;
        switch (agregacio) {
            case AVERAGE: return "AVG(" + valor + ")" + alias;
            case FIRST_SEEN: return "MIN(CASE WHEN " + valor + " IS NOT NULL THEN data END)" + alias;
            case LAST_SEEN: return "MAX(CASE WHEN " + valor + " IS NOT NULL THEN data END)" + alias;
            case MAX: return "MAX(" + valor + ")" + alias;
            case MIN: return "MIN(" + valor + ")" + alias;
            case INITIAL: return getValorInicial(valor, ordreDia) + alias;
            case FINAL: return getValorFinal(valor, ordreDia) + alias;
            case DIFFERENCE: return getValorFinal(valor, ordreDia) + " - " + getValorInicial(valor, ordreDia) + alias;
            default: return "SUM(" + valor + ")" + alias;
        }
    }

    /** Valor del primer dia amb valor no nul (els dies amb valor NULL s'ordenen al final). */
    private static String getValorInicial(String valor, String ordreDia) {
        return "MAX(" + valor + ") KEEP (DENSE_RANK FIRST ORDER BY CASE WHEN " + valor + " IS NULL THEN 1 ELSE 0 END, " + ordreDia + ")";
    }

    /** Valor del darrer dia amb valor no nul (els dies amb valor NULL s'ordenen al principi). */
    private static String getValorFinal(String valor, String ordreDia) {
        return "MAX(" + valor + ") KEEP (DENSE_RANK LAST ORDER BY CASE WHEN " + valor + " IS NULL THEN 0 ELSE 1 END, " + ordreDia + ")";
    }

    private static String getResultAlias(TableColumnsEnum agregacio) {
        return agregacio != null ? agregacio.getResultAlias() : TableColumnsEnum.SUM.getResultAlias();
    }

    private static String getIndicadorSuffix(String indicadorCodi, PeriodeUnitat unitat) {
        String base = indicadorCodi != null ? "_" + sanitizeIdentifierPart(indicadorCodi) : "";
        String suffix = unitat != null ? base + "_" + unitat.name() : base;
        // Assegura que sum_fets<suffix> / <resultAlias><suffix> no superin el límit d'identificador
        int maxSuffixLen = MAX_IDENTIFIER_LENGTH - 24;
        return suffix.length() > maxSuffixLen ? "_" + truncateIdentifier(suffix.substring(1), maxSuffixLen - 1) : suffix;
    }

    private static String getSumIndicadorQuery(String indicadorCodi) {
        return String.format(SUM_INDICADOR_TEMPLATE, escapeOracleJsonPathKey(indicadorCodi));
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
        if (termes.size() == 1) {
            IndicadorFormulaTermeResolt terme = termes.get(0);
            String expr = String.format(INDICADOR_VALUE_EXPR_TEMPLATE, escapeOracleJsonPathKey(terme.getIndicadorCodi()));
            return " SUM(" + (OperadorFormulaEnum.RESTA.equals(terme.getOperador()) ? "- " + expr : expr) + ") AS sum_fets";
        }
        // Evitam la propagació de NULL quan una fila de fets només té alguns dels termes de la fórmula,
        // preservant NULL quan cap dels termes és present al fet (per no convertir fets aliens en 0).
        String notNullCondition = termes.stream()
            .map(terme -> String.format(INDICADOR_VALUE_EXPR_TEMPLATE, escapeOracleJsonPathKey(terme.getIndicadorCodi())) + " IS NOT NULL")
            .collect(Collectors.joining(" OR "));
        String expressio = termes.stream()
            .map(terme -> (OperadorFormulaEnum.RESTA.equals(terme.getOperador()) ? "- " : "+ ")
                + "COALESCE(" + String.format(INDICADOR_VALUE_EXPR_TEMPLATE, escapeOracleJsonPathKey(terme.getIndicadorCodi())) + ", 0)")
            .collect(Collectors.joining(" "));
        if (expressio.startsWith("+ ")) {
            expressio = expressio.substring(2);
        }
        return " SUM(CASE WHEN " + notNullCondition + " THEN " + expressio + " ELSE NULL END) AS sum_fets";
    }

    private static String getDimensionValueQuery(String dimensioCodi) {
        return String.format(DIMENSION_VALUE_TEMPLATE, escapeOracleJsonPathKey(dimensioCodi));
    }

    static String generateDimensionConditions(Map<String, List<String>> dimensionsFiltre) {
        if (dimensionsFiltre == null || dimensionsFiltre.isEmpty()) return "";
        return dimensionsFiltre.entrySet().stream()
            .filter(entry -> entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty())
            .map(entry -> {
                String codi = entry.getKey();
                List<String> valors = entry.getValue();
                if (valors.size() == 1) {
                    return " AND " + getDimensionValueQuery(codi) + "= '" + escapeSqlLiteral(valors.get(0)) + "' ";
                } else {
                    return " AND " + buildInClause(getDimensionValueQuery(codi), valors) + " ";
                }
            }).collect(Collectors.joining(" "));
    }

    private static String generateGraficAgrupacioConditions(PeriodeUnitat tempsAgregacio) {
        return generateGraficAgrupacioConditions(null, tempsAgregacio);
    }

    private static String generateGraficAgrupacioConditions(String tableAlias, PeriodeUnitat tempsAgregacio) {
        String p = tableAlias != null && !tableAlias.isEmpty() ? tableAlias + "." : "";
        switch (tempsAgregacio) {
            case SETMANA: return p + "iso_anualitat || '/' || LPAD(" + p + "setmana, 2, '0')";
            case MES: return p + "anualitat || '/' || LPAD(" + p + "mes, 2, '0')";
            case TRIMESTRE: return p + "anualitat || '/' || " + p + "trimestre";
            case ANY: return p + "anualitat";
            default: return p + "anualitat || '/' || LPAD(" + p + "mes, 2, '0') || '/' || LPAD(" + p + "dia, 2, '0')";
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

    /**
     * Conserva l'agregació original del gràfic sense degradar-la a SUM quan {@code unitatAgregacio > tempsAgregacio}:
     * {@link #resolveChartUnitat} i {@link #getChartInnerUnitat} ja limiten la unitat efectiva a {@code tempsAgregacio},
     * preservant així la semàntica de nuls ({@link TableColumnsEnum#isIgnoraDiesSenseDades()}) per a AVERAGE, MAX i MIN.
     */
    private TableColumnsEnum getRealGraficAgregacio(TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio, PeriodeUnitat tempsAgregacio) {
        return agregacio;
    }

    /**
     * Genera la condición de seguridad de entidad/órgano.
     * Si la restricción es aplicable pero no hay valores permitidos, deniega el acceso (fail-closed: "AND 1 = 0").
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
            return " AND 1 = 0 "; // Deniega la consulta si hay seguridad activa pero sin permisos
        }
        return " AND (" + String.join(" OR ", clausules) + ") ";
    }
    /**
     * Construye una cláusula IN para la seguridad, escapando los valores.
     */
    private static String buildSecurityInClause(String dimensioCodi, List<String> valors) {
        return buildInClause(getDimensionValueQuery(dimensioCodi), valors);
    }

    /**
     * Construeix una clàusula IN compatible amb el límit d'Oracle de 1000 elements per llista (ORA-01795).
     */
    private static String buildInClause(String columnExpr, List<String> valors) {
        if (valors.size() <= ORACLE_MAX_IN_ELEMENTS) {
            String valorsStr = valors.stream().map(v -> "'" + escapeSqlLiteral(v) + "'").collect(Collectors.joining(","));
            return columnExpr + " IN (" + valorsStr + ")";
        }
        List<String> chunks = new ArrayList<>();
        for (int i = 0; i < valors.size(); i += ORACLE_MAX_IN_ELEMENTS) {
            List<String> sub = valors.subList(i, Math.min(i + ORACLE_MAX_IN_ELEMENTS, valors.size()));
            String subStr = sub.stream().map(v -> "'" + escapeSqlLiteral(v) + "'").collect(Collectors.joining(","));
            chunks.add(columnExpr + " IN (" + subStr + ")");
        }
        return "(" + String.join(" OR ", chunks) + ")";
    }

    /**
     * Escapa comillas simples para evitar SQL Injection.
     * Los valores de dimensiones pueden venir de fuentes externas y no son de confianza directa.
     */
    private static String escapeSqlLiteral(String value) {
        return value == null ? null : value.replace("'", "''");
    }

    /**
     * Escapa una clau JSON per a la seva interpolació segura dins un path SQL/JSON d'Oracle ({@code '$."..."'}).
     * Escapa barres invertides, cometes dobles i caràcters de control ASCII (RFC 8259 / ORA-40442) del path JSON,
     * i finalment cometes simples del literal SQL.
     */
    private static String escapeOracleJsonPathKey(String key) {
        if (key == null) return null;
        StringBuilder sb = new StringBuilder(key.length() + 8);
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"':  sb.append("\\\""); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return escapeSqlLiteral(sb.toString());
    }

    /**
     * Genera un calendari sintètic amb tots els períodes (dies) entre :dataInici i :dataFi.
     * S'agrupa per DISTINCT per evitar duplicats si hi ha salts, i extreu les columnes de temps
     * exactament com ho fa la taula com_est_temps.
     */
    private String getPeriodesRangeQuery(PeriodeUnitat unitat) {
        return getPeriodesRangeQueryByCols(getTimeGroupingColumns(unitat, false));
    }

    private String getPeriodesRangeQueryByCols(String cols) {
        return "(SELECT DISTINCT " + cols + " FROM (" +
            "SELECT EXTRACT(YEAR FROM d) AS anualitat, TO_NUMBER(TO_CHAR(d,'IYYY')) AS iso_anualitat, TO_NUMBER(TO_CHAR(d,'Q')) AS trimestre, " +
            "EXTRACT(MONTH FROM d) AS mes, TO_NUMBER(TO_CHAR(d,'IW')) AS setmana, EXTRACT(DAY FROM d) AS dia " +
            "FROM (SELECT :dataInici + LEVEL - 1 AS d FROM dual WHERE :dataInici <= :dataFi CONNECT BY LEVEL <= (:dataFi - :dataInici + 1))" +
            ") cal)";
    }

    /** Prefixa cada columna d'una llista (ex: "anualitat, mes") amb un alias de taula (ex: "periodes.anualitat, periodes.mes"). */
    private static String qualifyColumns(String tableAlias, String columns) {
        return java.util.Arrays.stream(columns.split(",\\s*"))
            .map(c -> tableAlias + "." + c.trim())
            .collect(Collectors.joining(", "));
    }

    /** Genera la condició d'igualtat per al LEFT JOIN entre el calendari i l'agregació real. */
    private static String getPeriodesJoinCondition(String leftAlias, String rightAlias, String columns) {
        return java.util.Arrays.stream(columns.split(",\\s*"))
            .map(c -> leftAlias + "." + c.trim() + " = " + rightAlias + "." + c.trim())
            .collect(Collectors.joining(" AND "));
    }
}
