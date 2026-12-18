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
    private static final NumberFormat NUMBER_FORMAT = NumberFormat.getInstance(Locale.ENGLISH);

    static {
        NUMBER_FORMAT.setMaximumFractionDigits(2);
        NUMBER_FORMAT.setMinimumFractionDigits(0);
		NUMBER_FORMAT.setGroupingUsed(false);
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

        TableColumnsEnum agregacio = indicadorAgregacio.getAgregacio();

        String sql = dialectFactory.getDialect().getSimpleQuery(dimensionsFiltre, indicadorAgregacio, seguretat);

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("entornAppId", entornAppId);
        query.setParameter("dataInici", dataInici);
        query.setParameter("dataFi", dataFi);

        return formatCellValue(query.getSingleResult(), agregacio);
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
                        "agrupacio", Objects.toString(rowArray[0]),
                        null, null,
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[1], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, indicadorAgregacio.getIndicadorCodi());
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
                        "agrupacio", Objects.toString(rowArray[0]),
                        "descomposicio", Objects.toString(rowArray[1]),
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[2], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, indicadorAgregacio.getIndicadorCodi());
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
                        "agrupacio", Objects.toString(rowArray[0]),
                        null, null,
                        indicadorAgregacio.getIndicadorCodi(), formatCellValue(rowArray[1], indicadorAgregacio.getAgregacio())))
                .collect(Collectors.toList());

        if (TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio())) {
            result = calculatePercentages(result, indicadorAgregacio.getIndicadorCodi());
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

        return processPercentages(result,
                columnesConsulta.getIndicadorsPercentatge(),
                columnesConsulta.getIndicadorsFiltrats(),
                columnesConsulta.getColumnNames(),
                indicadorsAgregacio);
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

            return processPercentages(result,
                    columnesConsulta.getIndicadorsPercentatge(),
                    columnesConsulta.getIndicadorsFiltrats(),
                    columnesConsulta.getColumnNames(),
                    indicadorsAgregacio);
        } catch (Exception e) {
            throw new ReportGenerationException(DashboardItem.class, e.getMessage(), e.getCause());
        }
    }

    private List<Map<String, String>> processPercentages(List<Map<String, String>> result,
                                    List<IndicadorAgregacio> indicadorsPercentatge,
                                    List<IndicadorAgregacio> filteredIndicadors,
                                    String[] columnNames,
                                    List<IndicadorAgregacio> allIndicadors) {
        for (IndicadorAgregacio indPerc : indicadorsPercentatge) {
            int percIndex = allIndicadors.indexOf(indPerc);
            String percColumnName = columnNames[percIndex + 1];
            if (filteredIndicadors.contains(indPerc)) {
                // Calcular percentatges per indicadors sense altres agregacions
                result = calculatePercentages(result, percColumnName);
            } else {
                // Càlcul percentatges a partir d'altres agregacions
                result = calculateDependentPercentages(result, indPerc, allIndicadors, columnNames);
            }
        }
        return result;
    }

    private List<Map<String, String>> calculatePercentages(List<Map<String, String>> result, String columnName) {
        double total = result.stream()
                .mapToDouble(row -> parseRowValue(row, columnName))
                .sum();
        if (total == 0) {
            return result;
        }
        return result.stream()
            .map(row -> {
                Map<String, String> newRow = new HashMap<>(row);
                double value = parseRowValue(row, columnName);
                newRow.put(columnName, NUMBER_FORMAT.format((value / total) * 100));
                return newRow;
            })
            .collect(Collectors.toList());
    }

    private List<Map<String, String>> calculateDependentPercentages(List<Map<String, String>> result,
                                               IndicadorAgregacio indPerc,
                                               List<IndicadorAgregacio> allIndicadors,
                                               String[] columnNames) {
        int percIndex = allIndicadors.indexOf(indPerc);
        int baseIndex = findBaseIndex(indPerc, allIndicadors);
        if (baseIndex < 0) {
            return result;
        }
        String baseColumnName = columnNames[baseIndex + 1];
        String percColumnName = columnNames[percIndex + 1];
        double total = result.stream()
                .mapToDouble(row -> parseRowValue(row, baseColumnName))
                .sum();
        return result.stream()
            .map(row -> {
                Map<String, String> newRow = new HashMap<>(row);
                double baseValue = parseRowValue(row, baseColumnName);
                String resultValue = (total == 0) ? "0" : NUMBER_FORMAT.format((baseValue / total) * 100);
                newRow.put(percColumnName, resultValue);
                return newRow;
            })
            .collect(Collectors.toList());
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

    private double parseRowValue(Map<String, String> row, String columnName) {
        String value = row.get(columnName);
        if (value == null || value.isBlank()) {
            return 0;
        }
        try {
            return Double.parseDouble(value.replace(",", "."));
        } catch (NumberFormatException e) {
            // Pot passar si la columna base d'un percentatge no és numèrica (p. ex. FIRST_SEEN/LAST_SEEN, una data)
            // en widgets guardats abans de la validació que ho impedeix. Es tracta com a 0 en lloc de trencar la consulta.
            log.warn("Valor no numèric a la columna {} en calcular un percentatge: {}", columnName, value);
            return 0;
        }
    }


    // Helper per convertir una fila del resultat de la query en un map
    private Map<String, String> convertRowToMap(Object[] rowArray, String[] columnNames, List<IndicadorAgregacio> indicadorsAgregacio, List<Integer> indexColumnesFiltrades) {
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put(ColumnesConsulta.GROUP_COLUMN_NAME, Objects.toString(rowArray[0], null));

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
     * en agregacions sense valor per defecte (MAX, MIN, INITIAL, FINAL, DIFFERENCE, FIRST_SEEN, LAST_SEEN).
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
        if (valor instanceof Number) {
            return NUMBER_FORMAT.format(((Number) valor).doubleValue());
        }
        return valor.toString();
    }

    @Getter
    private static class ColumnesConsulta {
        private static final String GROUP_COLUMN_NAME = "agrupacio";

        List<IndicadorAgregacio> allIndicadors;
        List<IndicadorAgregacio> indicadorsPercentatge;
        List<IndicadorAgregacio> indicadorsFiltrats;
        String[] columnNames;
        String[] columnNamesForQuery;
        List<Integer> indexColumnesFiltrades;

        public ColumnesConsulta(List<IndicadorAgregacio> allIndicadors) {
            this.allIndicadors = allIndicadors;
            this.indicadorsPercentatge = filterIndicadorsPercentatge(allIndicadors);
            this.indicadorsFiltrats = filterIndicadorsQuery(allIndicadors);
            this.columnNames = generateColumnNames(allIndicadors);
            this.columnNamesForQuery = generateFilteredColumnNames(columnNames, indicadorsFiltrats, allIndicadors);
            this.indexColumnesFiltrades = getFilteredColumnIndexes(columnNames, columnNamesForQuery);
        }

        private List<IndicadorAgregacio> filterIndicadorsPercentatge(List<IndicadorAgregacio> indicadors) {
            return indicadors.stream()
                    .filter(i -> TableColumnsEnum.PERCENTAGE.equals(i.getAgregacio()))
                    .collect(Collectors.toList());
        }

        private List<IndicadorAgregacio> filterIndicadorsQuery(List<IndicadorAgregacio> indicadors) {
            Map<String, List<IndicadorAgregacio>> porCodigo = indicadors.stream()
                .collect(Collectors.groupingBy(IndicadorAgregacio::getIndicadorCodi));
            return indicadors.stream()
                .filter(i -> {
                    if (!TableColumnsEnum.PERCENTAGE.equals(i.getAgregacio())) {
                        return true;
                    }
                    List<IndicadorAgregacio> delMismoCodigo = porCodigo.get(i.getIndicadorCodi());
                    boolean teColumnaSum = delMismoCodigo.stream()
                        .anyMatch(j -> TableColumnsEnum.SUM.equals(j.getAgregacio()));
                    return !teColumnaSum;
                })
                .collect(Collectors.toList());
        }

        private String[] generateColumnNames(List<IndicadorAgregacio> indicadors) {
            List<String> columnNames = new ArrayList<>();
            columnNames.add(GROUP_COLUMN_NAME);
            for (int i = 1; i <= indicadors.size(); i++) {
                columnNames.add("col" + i);
            }
            return columnNames.toArray(new String[0]);
        }

        private String[] generateFilteredColumnNames(String[] columnNames, List<IndicadorAgregacio> filteredIndicadors, List<IndicadorAgregacio> allIndicadors) {
            String[] result = new String[filteredIndicadors.size() + 1];
            result[0] = GROUP_COLUMN_NAME;
            int queryIndex = 1;
            for (int i = 1; i < columnNames.length; i++) {
                if (filteredIndicadors.contains(allIndicadors.get(i - 1))) {
                    result[queryIndex++] = columnNames[i];
                }
            }
            return result;
        }

        private List<Integer> getFilteredColumnIndexes(String[] columnNames, String[] columnNamesForQuery) {
            List<Integer> indexList = new ArrayList<>();
            for (int i = 0; i < columnNames.length; i++) {
                if (isColumnPresent(columnNamesForQuery, columnNames[i])) {
                    indexList.add(i);
                }
            }
            // Eliminal la columna de agrupació
            indexList.remove(0);
            return indexList;
        }

        private boolean isColumnPresent(String[] filteredColumnNames, String columnName) {
            return Arrays.asList(filteredColumnNames).contains(columnName);
        }
    }

}
