package es.caib.comanda.estadistica.persist.repository;

import es.caib.comanda.estadistica.logic.intf.model.consulta.IndicadorAgregacio;
import es.caib.comanda.estadistica.logic.intf.model.consulta.SeguretatFiltreSql;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardItem;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.persist.entity.estadistiques.FetEntity;
import es.caib.comanda.estadistica.persist.repository.dialect.FetRepositoryDialectFactory;
import es.caib.comanda.ms.logic.intf.exception.ReportGenerationException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.sql.Timestamp;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementació de l'interfície personalitzada FetRepositoryCustom. Proporciona funcionalitats específiques per
 * consultar entitats de tipus FetEntity utilitzant consultes SQL personalitzades segons el dialecte configurat.
 *
 * Aquesta classe utilitza EntityManager per executar consultes natives SQL que inclouen criteris de filtre com
 * l'identificador de l'entorn de l'aplicació, rangs de dates i valors de dimensions especificats.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class FetRepositoryCustomImpl implements FetRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    private final FetRepositoryDialectFactory dialectFactory;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final ThreadLocal<NumberFormat> NUMBER_FORMAT = ThreadLocal.withInitial(() -> {
        NumberFormat nf = NumberFormat.getInstance(Locale.ENGLISH);
        nf.setMaximumFractionDigits(2);
        nf.setMinimumFractionDigits(0);
        nf.setGroupingUsed(false);
        return nf;
    });

    private static String formatNumber(BigDecimal value) {
        if (value == null) {
            return null;
        }
        String formatted = NUMBER_FORMAT.get().format(value);
        return "-0".equals(formatted) ? "0" : formatted;
    }

    private static String formatNumber(double value) {
        if (!Double.isFinite(value)) {
            return null;
        }
        String formatted = NUMBER_FORMAT.get().format(value);
        return "-0".equals(formatted) ? "0" : formatted;
    }


    @Override
    public List<FetEntity> findByEntornAppIdAndTempsDataBetweenAndDimensionValue(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            String dimensioCodi,
            String dimensioValor) {

        String sql = dialectFactory.getDialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionValueQuery();

        Query query = entityManager.createNativeQuery(sql, FetEntity.class);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);
        query.setParameter("dimensioCodi", dimensioCodi);
        query.setParameter("dimensioValor", dimensioValor);

        return query.getResultList();
    }

    @Override
    public List<FetEntity> findByEntornAppIdAndTempsDataBetweenAndDimensionValues(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            String dimensioCodi,
            List<String> valors) {

        String sql = dialectFactory.getDialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionValuesQuery();

        Query query = entityManager.createNativeQuery(sql, FetEntity.class);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);
        query.setParameter("dimensioCodi", dimensioCodi);
        query.setParameter("dimensioValor", valors);

        return query.getResultList();
    }

    @Override
    public List<FetEntity> findByEntornAppIdAndTempsDataAndDimensions(
            Long entornAppId,
            LocalDate data,
            Map<String, List<String>> dimensionsFiltre) {

        String sql = dialectFactory.getDialect().getFindByEntornAppIdAndTempsDataAndDimensionQuery(dimensionsFiltre);

        Query query = entityManager.createNativeQuery(sql, FetEntity.class);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("data", data);

        return query.getResultList();
    }

    @Override
    public List<FetEntity> findByEntornAppIdAndTempsDataBetweenAndDimensions(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre) {

        String sql = dialectFactory.getDialect().getFindByEntornAppIdAndTempsDataBetweenAndDimensionQuery(dimensionsFiltre);

        Query query = entityManager.createNativeQuery(sql, FetEntity.class);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        return query.getResultList();
    }

    @Override
    public String getValorSimpleAgregat(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre,
            IndicadorAgregacio indicadorAgregacio,
            SeguretatFiltreSql seguretat) {

        Object singleResult = executeValorSimpleAgregatQuery(
            entornAppId, dataInici, dataFi, dimensionsFiltre, indicadorAgregacio, seguretat);
        return formatCellValue(singleResult, indicadorAgregacio.getAgregacio());
    }

    @Override
    public String getValorSimpleAgregatNullable(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre,
            IndicadorAgregacio indicadorAgregacio,
            SeguretatFiltreSql seguretat) {

        Object singleResult = executeValorSimpleAgregatQuery(
            entornAppId, dataInici, dataFi, dimensionsFiltre, indicadorAgregacio, seguretat);
        return cellFormat(singleResult);
    }

    @Override
    public BigDecimal getValorSimpleAgregatRaw(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre,
            IndicadorAgregacio indicadorAgregacio,
            SeguretatFiltreSql seguretat) {

        Object singleResult = executeValorSimpleAgregatQuery(
            entornAppId, dataInici, dataFi, dimensionsFiltre, indicadorAgregacio, seguretat);
        String colName = indicadorAgregacio != null ? indicadorAgregacio.getIndicadorCodi() : "valor";
        return extractRawBigDecimalNullable(singleResult, colName);
    }

    private Object executeValorSimpleAgregatQuery(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre,
            IndicadorAgregacio indicadorAgregacio,
            SeguretatFiltreSql seguretat) {

        String sql = dialectFactory.getDialect().getSimpleQuery(dimensionsFiltre, indicadorAgregacio, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        return query.getSingleResult();
    }

    @Override
    public List<Map<String, String>> getValorsGraficUnIndicador(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        PeriodeUnitat tempsAgregacio,
        SeguretatFiltreSql seguretat) {

        String sql = dialectFactory.getDialect().getGraficUnIndicadorQuery(dimensionsFiltre, indicadorAgregacio, tempsAgregacio, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        List<Object[]> resultList = query.getResultList();
        if (resultList.isEmpty()) {
            return new ArrayList<>(); // Retorna un Map buit si no hi ha resultats
        }

        List<Map<String, String>> result = resultList.stream()
                .map(rowArray -> filaNullable(
                        "agrupacio", Objects.toString(rowArray[0], null),
                        null, null,
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[1], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, resultList, 1, indicadorAgregacio.getIndicadorCodi(), null);
        }
        return result;
    }

    @Override
    public List<Map<String, String>> getValorsGraficUnIndicadorAmbDescomposicio(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        String dimensioDescomposicioCodi,
        PeriodeUnitat tempsAgregacio,
        SeguretatFiltreSql seguretat) {

        String sql = dialectFactory.getDialect().getGraficUnIndicadorAmbDescomposicioAndAgrupacioQuery(dimensionsFiltre, indicadorAgregacio, dimensioDescomposicioCodi, tempsAgregacio, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        List<Object[]> resultList = query.getResultList();
        if (resultList.isEmpty()) {
            return new ArrayList<>(); // Retorna un Map buit si no hi ha resultats
        }

        List<Map<String, String>> result = resultList.stream()
                .map(rowArray -> filaNullable(
                        "agrupacio", Objects.toString(rowArray[0], null),
                        "descomposicio", Objects.toString(rowArray[1], null),
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[2], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, resultList, 2, indicadorAgregacio.getIndicadorCodi(), "descomposicio");
        }
        return result;
    }

    @Override
    public List<Map<String, String>> getValorsGraficUnIndicadorAmbDescomposicio(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        String dimensioDescomposicioCodi,
        SeguretatFiltreSql seguretat) {

        String sql = dialectFactory.getDialect().getGraficUnIndicadorAmbDescomposicioQuery(dimensionsFiltre, indicadorAgregacio, dimensioDescomposicioCodi, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        List<Object[]> resultList = query.getResultList();
        if (resultList.isEmpty()) {
            return new ArrayList<>(); // Retorna un Map buit si no hi ha resultats
        }

        List<Map<String, String>> result = resultList.stream()
                .map(rowArray -> filaNullable(
                        "agrupacio", Objects.toString(rowArray[0], null),
                        null, null,
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[1], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, resultList, 1, indicadorAgregacio.getIndicadorCodi(), "agrupacio");
        }
        return result;
    }

    @Override
    public List<Map.Entry<String, BigDecimal>> getValorsGraficUnIndicadorAmbDescomposicioRaw(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre,
        IndicadorAgregacio indicadorAgregacio,
        String dimensioDescomposicioCodi,
        SeguretatFiltreSql seguretat) {

        String sql = dialectFactory.getDialect().getGraficUnIndicadorAmbDescomposicioQuery(dimensionsFiltre, indicadorAgregacio, dimensioDescomposicioCodi, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        @SuppressWarnings("unchecked")
        List<Object[]> resultList = query.getResultList();
        if (resultList.isEmpty()) {
            return new ArrayList<>();
        }

        String colName = indicadorAgregacio != null ? indicadorAgregacio.getIndicadorCodi() : "valor";
        List<Map.Entry<String, BigDecimal>> result = new ArrayList<>(resultList.size());
        for (Object[] rowArray : resultList) {
            String agrupacio = Objects.toString(rowArray[0], null);
            BigDecimal value = extractRawBigDecimalNullable(rowArray[1], colName);
            result.add(new AbstractMap.SimpleImmutableEntry<>(agrupacio, value));
        }
        return result;
    }

    @Override
    public List<Map<String, String>> getValorsGraficVarisIndicadors(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre,
        List<IndicadorAgregacio> indicadorsAgregacio,
        PeriodeUnitat tempsAgregacio,
        SeguretatFiltreSql seguretat) {

        ColumnesConsulta columnesConsulta = new ColumnesConsulta(indicadorsAgregacio);
        String sql = dialectFactory.getDialect().getGraficVarisIndicadorsQuery(dimensionsFiltre, columnesConsulta.getIndicadorsFiltrats(), tempsAgregacio, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        List<Object[]> resultList = query.getResultList();
        if (resultList.isEmpty()) {
            return new ArrayList<>(); // Retorna un Map buit si no hi ha resultats
        }

        List<Map<String, String>> result = resultList.stream()
                .map(rowArray -> convertRowToMap(
                        rowArray,
                        columnesConsulta.getColumnNames(),
                        indicadorsAgregacio,
                        columnesConsulta.getIndexColumnesFiltrades()))
                .collect(Collectors.toList());

        return processPercentages(result, resultList, columnesConsulta, indicadorsAgregacio);
    }

    @Override
    public List<Map<String, String>> getValorsTaulaAgregat(
            Long entornAppId,
            LocalDate dataInici,
            LocalDate dataFi,
            Map<String, List<String>> dimensionsFiltre,
            List<IndicadorAgregacio> indicadorsAgregacio,
            String dimensioAgrupacioCodi,
            SeguretatFiltreSql seguretat) throws ReportGenerationException {

        try {
            ColumnesConsulta columnesConsulta = new ColumnesConsulta(indicadorsAgregacio);
            String sql = dialectFactory.getDialect().getTaulaQuery(dimensionsFiltre, columnesConsulta.getIndicadorsFiltrats(), dimensioAgrupacioCodi, seguretat);

            Query query = entityManager.createNativeQuery(sql);
            query.setParameter("entornAppId", entornAppId);
            query.setParameter("dataInici", dataInici);
            query.setParameter("dataFi", dataFi);

            List<Object[]> resultList = query.getResultList();
            if (resultList.isEmpty()) {
                return new ArrayList<>(); // Retorna un Map buit si no hi ha resultats
            }

            List<Map<String, String>> result = resultList.stream()
                    .map(rowArray -> convertRowToMap(
                            rowArray,
                            columnesConsulta.getColumnNames(),
                            indicadorsAgregacio,
                            columnesConsulta.getIndexColumnesFiltrades()))
                    .collect(Collectors.toList());

            return processPercentages(result, resultList, columnesConsulta, indicadorsAgregacio);
        } catch (Exception e) {
            throw new ReportGenerationException(DashboardItem.class, e.getMessage(), e);
        }
    }

    private List<Map<String, String>> processPercentages(List<Map<String, String>> result,
                                    List<Object[]> resultList,
                                    ColumnesConsulta columnesConsulta,
                                    List<IndicadorAgregacio> allIndicadors) {
        String[] columnNames = columnesConsulta.getColumnNames();
        List<Integer> filteredIndices = columnesConsulta.getIndexColumnesFiltrades();
        for (int percIndex : columnesConsulta.getIndexColumnesPercentatge()) {
            String percColumnName = columnNames[percIndex + 1];
            int filteredPos = filteredIndices.indexOf(percIndex + 1);
            if (filteredPos >= 0) {
                // Calcular percentatges per indicadors sense altres agregacions SUM (directament sobre els valors SQL sense arrodonir)
                result = calculatePercentages(result, resultList, 1 + filteredPos, percColumnName, null);
            } else {
                // Càlcul percentatges a partir dels valors SQL sense arrodonir de la columna SUM del mateix indicador
                result = calculateDependentPercentages(result, resultList, percIndex, allIndicadors, filteredIndices, columnNames);
            }
        }
        return result;
    }

    private List<Map<String, String>> calculatePercentages(List<Map<String, String>> result,
                                                           List<Object[]> resultList,
                                                           int rawColumnIndex,
                                                           String columnName,
                                                           String requiredNonNullKey) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < result.size(); i++) {
            Map<String, String> row = result.get(i);
            if (requiredNonNullKey != null && row.get(requiredNonNullKey) == null) {
                continue;
            }
            total = total.add(extractRawBigDecimal(resultList.get(i)[rawColumnIndex], columnName));
        }
        boolean totalEsZero = total.compareTo(BigDecimal.ZERO) == 0;
        List<Map<String, String>> updated = new ArrayList<>(result.size());
        for (int i = 0; i < result.size(); i++) {
            Map<String, String> row = result.get(i);
            Map<String, String> newRow = new LinkedHashMap<>(row);
            if (requiredNonNullKey != null && row.get(requiredNonNullKey) == null) {
                newRow.put(columnName, null);
            } else {
                BigDecimal value = extractRawBigDecimal(resultList.get(i)[rawColumnIndex], columnName);
                String formatted = totalEsZero
                        ? "0"
                        : formatNumber(value.multiply(HUNDRED).divide(total, MathContext.DECIMAL128));
                newRow.put(columnName, formatted);
            }
            updated.add(newRow);
        }
        return updated;
    }

    private List<Map<String, String>> calculateDependentPercentages(List<Map<String, String>> result,
                                               List<Object[]> resultList,
                                               int percIndex,
                                               List<IndicadorAgregacio> allIndicadors,
                                               List<Integer> filteredIndices,
                                               String[] columnNames) {
        IndicadorAgregacio indPerc = allIndicadors.get(percIndex);
        int baseIndex = findBaseIndex(indPerc, allIndicadors);
        if (baseIndex < 0) {
            return result;
        }
        int baseFilteredPos = filteredIndices.indexOf(baseIndex + 1);
        if (baseFilteredPos < 0) {
            return result;
        }
        String percColumnName = columnNames[percIndex + 1];
        return calculatePercentages(result, resultList, 1 + baseFilteredPos, percColumnName, null);
    }

    private int findBaseIndex(IndicadorAgregacio indPerc, List<IndicadorAgregacio> allIndicadors) {
        for (int i = 0; i < allIndicadors.size(); i++) {
            if (Objects.equals(allIndicadors.get(i).getIndicadorCodi(), indPerc.getIndicadorCodi())
                    && TableColumnsEnum.SUM.equals(allIndicadors.get(i).getAgregacio())) {
                return i;
            }
        }
        return -1;
    }

    private BigDecimal extractRawBigDecimal(Object rawValue, String columnName) {
        BigDecimal value = extractRawBigDecimalNullable(rawValue, columnName);
        return value != null ? value : BigDecimal.ZERO;
    }

    private BigDecimal extractRawBigDecimalNullable(Object rawValue, String columnName) {
        if (rawValue == null) {
            return null;
        }
        if (rawValue instanceof BigDecimal) {
            return (BigDecimal) rawValue;
        }
        if (rawValue instanceof BigInteger) {
            return new BigDecimal((BigInteger) rawValue);
        }
        if (rawValue instanceof Long || rawValue instanceof Integer || rawValue instanceof Short || rawValue instanceof Byte) {
            return BigDecimal.valueOf(((Number) rawValue).longValue());
        }
        if (rawValue instanceof Double) {
            double d = (Double) rawValue;
            if (!Double.isFinite(d)) {
                log.warn("Valor no finit a la columna {} en calcular un percentatge: {}", columnName, d);
                return null;
            }
            return BigDecimal.valueOf(d);
        }
        if (rawValue instanceof Float) {
            float f = (Float) rawValue;
            if (!Float.isFinite(f)) {
                log.warn("Valor no finit a la columna {} en calcular un percentatge: {}", columnName, f);
                return null;
            }
            return new BigDecimal(Float.toString(f));
        }
        if (rawValue instanceof Number) {
            double d = ((Number) rawValue).doubleValue();
            if (!Double.isFinite(d)) {
                log.warn("Valor no finit a la columna {} en calcular un percentatge: {}", columnName, rawValue);
                return null;
            }
            return BigDecimal.valueOf(d);
        }
        String value = rawValue.toString().trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(value.replace(",", "."));
        } catch (NumberFormatException e) {
            log.warn("Valor no numèric a la columna {} en calcular un percentatge: {}", columnName, value);
            return null;
        }
    }


    // Helper per convertir una fila del resultat de la query en un map
    private Map<String, String> convertRowToMap(Object[] rowArray, String[] columnNames, List<IndicadorAgregacio> indicadorsAgregacio, List<Integer> indexColumnesFiltrades) {
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put(ColumnesConsulta.GROUP_COLUMN_NAME, Objects.toString(rowArray[0], null));
        for (int i = 1; i < columnNames.length; i++) {
            fila.put(columnNames[i], null);
        }

        int rowIndex = 1; // Índex per accedir al valor corresponent
        for (int colIndex : indexColumnesFiltrades) {
            IndicadorAgregacio indicador = indicadorsAgregacio.get(colIndex - 1);
            var value = formatCellValue(rowArray[rowIndex], indicador.getAgregacio());
            fila.put(columnNames[colIndex], value);
            rowIndex++; // Incrementem de manera explícita després del processament
        }
        return fila;
    }

    /**
     * Construeix una fila tolerant a valors nuls (Map.of llança NullPointerException). Els valors poden ser nuls
     * en agregacions sense valor per defecte (AVERAGE, MAX, MIN, INITIAL, FINAL, DIFFERENCE, FIRST_SEEN, LAST_SEEN).
     * La parella (k2, v2) s'omet si k2 és null.
     */
    private Map<String, String> filaNullable(String k1, String v1, String k2, String v2, String k3, String v3) {
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put(k1, v1);
        if (k2 != null) {
            fila.put(k2, v2);
        }
        fila.put(k3, v3);
        return fila;
    }

    private String formatCellValue(Object cellValue, TableColumnsEnum agregacio) {
        if (cellValue == null) {
            boolean sensePerDefecte = TableColumnsEnum.FIRST_SEEN.equals(agregacio)
                    || TableColumnsEnum.LAST_SEEN.equals(agregacio)
                    || (agregacio != null && agregacio.isIgnoraDiesSenseDades());
            return sensePerDefecte ? null : "0";
        }
        return cellFormat(cellValue);
    }

    private String cellFormat(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof String && ((String) valor).isEmpty()) {
            return null;
        }
        if (valor instanceof Timestamp) {
            return ((Timestamp) valor).toLocalDateTime().toLocalDate().format(DATE_FORMATTER);
        }
        if (valor instanceof java.sql.Date) {
            return ((java.sql.Date) valor).toLocalDate().format(DATE_FORMATTER);
        }
        if (valor instanceof LocalDate) {
            return ((LocalDate) valor).format(DATE_FORMATTER);
        }
        if (valor instanceof BigDecimal) {
            return formatNumber((BigDecimal) valor);
        }
        if (valor instanceof BigInteger) {
            return formatNumber(new BigDecimal((BigInteger) valor));
        }
        if (valor instanceof Long || valor instanceof Integer || valor instanceof Short || valor instanceof Byte) {
            return formatNumber(BigDecimal.valueOf(((Number) valor).longValue()));
        }
        if (valor instanceof Double) {
            double d = (Double) valor;
            if (!Double.isFinite(d)) {
                log.warn("Valor no finit rebut en formatar cel·la: {}", d);
                return null;
            }
            return formatNumber(d);
        }
        if (valor instanceof Float) {
            float f = (Float) valor;
            if (!Float.isFinite(f)) {
                log.warn("Valor no finit rebut en formatar cel·la: {}", f);
                return null;
            }
            return formatNumber(f);
        }
        if (valor instanceof Number) {
            return formatNumber(((Number) valor).doubleValue());
        }
        return valor.toString();
    }

    @Getter
    private static class ColumnesConsulta {
        private static final String GROUP_COLUMN_NAME = "agrupacio";

        List<IndicadorAgregacio> allIndicadors;
        List<Integer> indexColumnesPercentatge;
        List<IndicadorAgregacio> indicadorsFiltrats;
        String[] columnNames;
        List<Integer> indexColumnesFiltrades;

        public ColumnesConsulta(List<IndicadorAgregacio> allIndicadors) {
            this.allIndicadors = allIndicadors;
            this.columnNames = generateColumnNames(allIndicadors);
            this.indexColumnesPercentatge = new ArrayList<>();
            this.indicadorsFiltrats = new ArrayList<>();
            this.indexColumnesFiltrades = new ArrayList<>();

            Set<String> codisAmbSum = allIndicadors.stream()
                .filter(i -> TableColumnsEnum.SUM.equals(i.getAgregacio()))
                .map(IndicadorAgregacio::getIndicadorCodi)
                .collect(Collectors.toSet());

            for (int i = 0; i < allIndicadors.size(); i++) {
                IndicadorAgregacio ind = allIndicadors.get(i);
                boolean esPercentatge = TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio());
                if (esPercentatge) {
                    this.indexColumnesPercentatge.add(i);
                }
                if (!esPercentatge || !codisAmbSum.contains(ind.getIndicadorCodi())) {
                    this.indicadorsFiltrats.add(ind);
                    this.indexColumnesFiltrades.add(i + 1);
                }
            }
        }

        private String[] generateColumnNames(List<IndicadorAgregacio> indicadors) {
            List<String> columnNames = new ArrayList<>();
            columnNames.add(GROUP_COLUMN_NAME);
            for (int i = 1; i <= indicadors.size(); i++) {
                columnNames.add("col" + i);
            }
            return columnNames.toArray(new String[0]);
        }
    }

}
