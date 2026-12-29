package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.estadistica.logic.helper.PeriodeResolverHelper.PeriodeDates;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisuals;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsGrafic;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsSimple;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsTaula;
import es.caib.comanda.estadistica.logic.intf.model.consulta.*;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardItem;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Fet;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Temps;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.TipusDimensioEnum;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteGroupType;
import es.caib.comanda.estadistica.logic.intf.model.paleta.WidgetStyleScope;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.*;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaGrupPaletesEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaTaulaWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.*;
import es.caib.comanda.ms.logic.intf.exception.ReportGenerationException;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang3.NotImplementedException;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.*;
import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;

/**
 * Lògica comuna per a obtenir i consultar informació estadística de les apps.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConsultaEstadisticaHelper {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private static final int CODI_IN_QUERY_BATCH_SIZE = 900;

    private final FetRepository fetRepository;
    private final DashboardItemRepository dashboardItemRepository;
    private final UnitatOrganitzativaRepository unitatOrganitzativaRepository;
    private final DimensioRepository dimensioRepository;
    private final IndicadorRepository indicadorRepository;
    private final IndicadorFormulaTermeRepository indicadorFormulaTermeRepository;

    private final AtributsVisualsHelper atributsVisualsHelper;
    private final DashboardStyleResolverHelper dashboardStyleResolverHelper;
    private final EstadisticaClientHelper estadisticaClientHelper;
    private final DashboardSeguretatHelper dashboardSeguretatHelper;
    private final OrganitzativaTreeHelper organitzativaTreeHelper;
    private final es.caib.comanda.ms.logic.helper.AuthenticationHelper authenticationHelper;

    private static DateTimeFormatter DMYYYY_FORMATTER = DateTimeFormatter.ofPattern("d/M/yyyy");

    /**
     * Si l'indicador (codi, entornAppId) és de tipus FORMULA, resol els seus termes (codi de l'indicador
     * component + operador) perquè la capa de generació de SQL (FetRepositoryDialect) pugui expandir-lo
     * a una suma/resta de JSON_VALUE en lloc d'un únic valor. Retorna null per a indicadors SIMPLE (o
     * inexistents), en què la consulta es genera igual que sempre.
     */
    private List<IndicadorFormulaTermeResolt> resoldreTermesFormula(String indicadorCodi, Long entornAppId) {
        if (indicadorCodi == null || entornAppId == null) {
            return null;
        }
        IndicadorEntity indicador = indicadorRepository.findByCodiAndEntornAppId(indicadorCodi, entornAppId).orElse(null);
        if (indicador == null) {
            log.warn("Indicador '{}' no trobat a l'entornAppId={}; no es poden resoldre termes de fórmula", indicadorCodi, entornAppId);
            return null;
        }
        if (indicador.getTipus() != IndicadorTipus.FORMULA) {
            return null;
        }
        List<IndicadorFormulaTermeEntity> termes = indicadorFormulaTermeRepository.findByIndicadorFormulaIdOrderByOrdreAsc(indicador.getId());
        if (termes == null || termes.isEmpty()) {
            log.warn("Indicador fórmula '{}' (id={}) a entornAppId={} no té termes definits", indicadorCodi, indicador.getId(), entornAppId);
            return null;
        }
        return termes.stream()
            .map(terme -> IndicadorFormulaTermeResolt.builder()
                .indicadorCodi(terme.getIndicadorComponent().getCodi())
                .operador(terme.getOperador())
                .build())
            .collect(Collectors.toList());
    }

    /**
     * Resol l'indicador d'un widget gràfic segons el seu rol dins la llista d'indicadors. Per a
     * DOS_INDICADORS, la llista pot contenir dos elements (VALOR i MAXIM) l'ordre dels quals no està
     * garantit per JPA en un @OneToMany sense @OrderBy després d'una recàrrega des de BD, per la qual cosa
     * no es pot confiar en la posició (get(0)) per identificar quin és quin. Per a la resta de tipusDades,
     * el rol no s'utilitza i es manté el comportament existent (primer element de la llista).
     */
    private IndicadorTaulaEntity resolveIndicadorInfoPerRol(EstadisticaGraficWidgetEntity widget, IndicadorRolEnum rol) {
        if (widget.getIndicadorsInfo() == null || widget.getIndicadorsInfo().isEmpty()) {
            return null;
        }
        if (!DOS_INDICADORS.equals(widget.getTipusDades())) {
            return widget.getIndicadorsInfo().get(0);
        }
        return widget.getIndicadorsInfo().stream()
            .filter(Objects::nonNull)
            .filter(ind -> rol.equals(ind.getRol()))
            .findFirst()
            .orElseGet(() -> rol == IndicadorRolEnum.VALOR
                ? widget.getIndicadorsInfo().stream()
                    .filter(Objects::nonNull)
                    .filter(ind -> !IndicadorRolEnum.MAXIM.equals(ind.getRol()))
                    .findFirst()
                    .orElse(null)
                : null);
    }


    // CONSULTA ESTADISTIQUES
    // ///////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////

    /**
     * Recupera una llista de fets estadístics corresponents a un entorn d'aplicació específic i a un període de dates especificat.
     * Els fets estadístics inclouen informació agregada relativa a dimensions, indicadors i temps associats.
     *
     * @param entornAppId Identificador de l'entorn d'aplicació pel qual es volen recuperar els fets estadístics.
     * @param dataInici   Data d'inici del període pel qual es volen recuperar els fets estadístics.
     * @param dataFi      Data de finalització del període pel qual es volen recuperar els fets estadístics.
     * @return Una llista d'objectes {@link Fet} que representen els fets estadístics associats al període i entorn especificats.
     */
    @Transactional(readOnly = true)
    public List<Fet> getEstadistiquesPeriode(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi) {

        // Get statistics directly from the database using JSON_VALUE and JSON_TABLE
        List<FetEntity> fets = fetRepository.findByEntornAppIdAndTempsDataBetween(
            entornAppId,
            dataInici,
            dataFi);
//                nivellAgrupacio.name());

        // Convert to DTOs
        return toFets(fets);
    }

    /**
     * Recupera una llista de fets estadístics corresponents a un entorn d'aplicació específic i a un període de dates especificat,
     * tenint en compte un conjunt de dimensions filtrades. Si no es proporcionen filtres de dimensions, es fa una crida a la funcionalitat
     * estàndard que no té en compte dimensions (mètode {@link #getEstadistiquesPeriode}).
     *
     * @param entornAppId      Identificador de l'entorn d'aplicació pel qual es volen recuperar els fets estadístics.
     * @param dataInici        Data d'inici del període pel qual es volen recuperar els fets estadístics.
     * @param dataFi           Data de finalització del període pel qual es volen recuperar els fets estadístics.
     * @param dimensionsFiltre Un mapa que conté les dimensions a filtrar, on la clau és el nom de la dimensió i el valor és
     *                         una llista de valors que s'han de considerar per aquesta dimensió.
     * @return Una llista d'objectes {@link Fet} que representen els fets estadístics associats al període, l'entorn i
     * les dimensions especificades en els filtres.
     */
    @Transactional(readOnly = true)
    public List<Fet> getEstadistiquesPeriodeAmbDimensions(
        Long entornAppId,
        LocalDate dataInici,
        LocalDate dataFi,
        Map<String, List<String>> dimensionsFiltre) {

        // If no dimensions filter is provided, use the standard method
        if (dimensionsFiltre == null || dimensionsFiltre.isEmpty()) {
            return getEstadistiquesPeriode(entornAppId, dataInici, dataFi);
        }

        // Get statistics directly from the database using JSON_VALUE and JSON_TABLE
        List<FetEntity> fets = fetRepository.findByEntornAppIdAndTempsDataBetweenAndDimensions(
            entornAppId,
            dataInici,
            dataFi,
            dimensionsFiltre);
//                nivellAgrupacio.name());

        // Convert to DTOs
        return toFets(fets);
    }

    // La clau de cache HA d'incloure l'usuari: el resultat depèn dels seus permisos d'entitat/òrgan (vegeu
    // DashboardSeguretatHelper), així que usuaris diferents no es poden compartir la mateixa entrada de cache.
    // Perquè una crida JPA fallida d'aquí no emmascari la traça real amb UnexpectedRollbackException, l'excepció
    // ha de propagar-se fins a dalt en lloc de capturar-se dins la mateixa transacció.
    @Transactional(readOnly = true)
    @Cacheable(
        value = DASHBOARD_WIDGET_CACHE,
        // Alerta al editar la cache key, s'han d'actualitzar els evicts relacionats
        key = "#dashboardItem.id + '_' + "
            + "#temaFosc + '_' + "
            + "(#filtreSeleccio != null ? #filtreSeleccio.cacheKey() : '') + '_' + "
            + "(@dashboardSeguretatHelper.isExempt() ? '' : @authenticationHelper.getCurrentUserName() + '_') + "
            + "T(java.time.LocalDate).now()")
    public InformeWidgetItem getDadesWidget(DashboardItemEntity dashboardItem,
                                            boolean temaFosc,
                                            DashboardFiltreSeleccio filtreSeleccio) {

        try {
            // Recarregam l'item, ja que estem en una nova transacció.
            dashboardItem = dashboardItemRepository.findById(dashboardItem.getId()).orElseThrow();
            WidgetTipus tipus = determineWidgetType(dashboardItem);
            DadesComunsWidgetConsulta dadesComunsConsulta = getDadesComunsConsulta(dashboardItem, temaFosc, filtreSeleccio);

            SeguretatDadesResultat seguretat = dashboardSeguretatHelper.resoldre(dadesComunsConsulta.getEntornAppId());
            if (seguretat.isSensePermisos()) {
                return buildSenseAccesItem(dashboardItem, tipus);
            }
            SeguretatFiltreSql filtreSql = seguretat.getFiltreSql();

            switch (tipus) {
                case SIMPLE:
                    return getDadesWidgetSimple(dashboardItem, dadesComunsConsulta, filtreSeleccio, filtreSql);
                case GRAFIC:
                    return getDadesWidgetGrafic(dashboardItem, dadesComunsConsulta, filtreSeleccio, filtreSql);
                case TAULA:
                    return getDadesWidgetTaula(dashboardItem, dadesComunsConsulta, filtreSeleccio, filtreSql);
            }
        } catch (ReportGenerationException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error obtnint dades de dashboard widget: " + e.getMessage(), e);
            throw new ReportGenerationException(DashboardItem.class, dashboardItem != null ? dashboardItem.getId() : null, null, e.getMessage(), e);
        }

        throw new ReportGenerationException(DashboardItem.class, dashboardItem != null ? dashboardItem.getId() : null, null, "Tipus de widget incorrecte");
    }

    /**
     * Item "buit" retornat quan l'usuari no té cap permís d'entitat ni d'òrgan enlloc del sistema (vegeu
     * DashboardSeguretatHelper) - el frontend ha de mostrar un missatge informatiu en lloc d'intentar renderitzar
     * dades (que, deliberadament, no s'arriben ni a consultar).
     */
    private InformeWidgetItem buildSenseAccesItem(DashboardItemEntity dashboardItem, WidgetTipus tipus) {
        return InformeWidgetItem.builder()
            .dashboardItemId(dashboardItem.getId())
            .widgetId(dashboardItem.getWidget().getId())
            .tipus(tipus)
            .titol(dashboardItem.getWidget().getTitol())
            .posX(dashboardItem.getPosX())
            .posY(dashboardItem.getPosY())
            .width(dashboardItem.getWidth())
            .height(dashboardItem.getHeight())
            .destacat(Boolean.TRUE.equals(dashboardItem.getDestacat()))
            .senseAccesDades(true)
            .build();
    }

    private InformeWidgetItem getDadesWidgetSimple(DashboardItemEntity dashboardItem,
                                                   DadesComunsWidgetConsulta dadesComunsConsulta,
                                                   DashboardFiltreSeleccio filtreSeleccio,
                                                   SeguretatFiltreSql seguretat) {

        EstadisticaSimpleWidgetEntity widget = (EstadisticaSimpleWidgetEntity) dashboardItem.getWidget();
        if (widget.getIndicadorInfo() == null || widget.getIndicadorInfo().getIndicador() == null) {
            throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetSimpleSenseIndicador"));
        }
        TableColumnsEnum agregacio = widget.getIndicadorInfo().getAgregacio();
//        Format format = widget.getIndicadorInfo().getIndicador().getFormat();
        boolean compararPeriodeAnterior = widget.isCompararPeriodeAnterior() && !TableColumnsEnum.FIRST_SEEN.equals(agregacio) && !TableColumnsEnum.LAST_SEEN.equals(agregacio);
        String valorConsulta = calculateValorSimple(widget, dadesComunsConsulta.getPeriodeDates(), dadesComunsConsulta.getEntornAppId(), filtreSeleccio, seguretat);
        PeriodeDates periodePrevi = compararPeriodeAnterior
            ? PeriodeResolverHelper.resolvePreviousPeriod(widget.getPeriode(), dadesComunsConsulta.getPeriodeDates())
            : null;
        String valorConsultaPrevia = compararPeriodeAnterior
            ? calculateCanviPercentual(widget, valorConsulta, periodePrevi, dadesComunsConsulta.getEntornAppId(), filtreSeleccio, seguretat)
            : null;

        return InformeWidgetSimpleItem.builder()
            .dashboardItemId(dashboardItem.getId())
            .widgetId(dashboardItem.getWidget().getId())
            .tipus(WidgetTipus.SIMPLE)
            .entornCodi(dadesComunsConsulta.getEntornCodi())
            .titol(widget.getTitol())
            .valor(valorConsulta)
            .unitat(widget.getUnitat())
            .descripcio(widget.getDescripcio())
            .canviPercentual(valorConsultaPrevia)
            .atributsVisuals((AtributsVisualsSimple) dadesComunsConsulta.getAtributsVisuals())
            .posX(dashboardItem.getPosX())
            .posY(dashboardItem.getPosY())
            .width(dashboardItem.getWidth())
            .height(dashboardItem.getHeight())
            .destacat(Boolean.TRUE.equals(dashboardItem.getDestacat()))
            .build();
    }

    private InformeWidgetItem getDadesWidgetGrafic(DashboardItemEntity dashboardItem,
                                                   DadesComunsWidgetConsulta dadesComunsConsulta,
                                                   DashboardFiltreSeleccio filtreSeleccio,
                                                   SeguretatFiltreSql seguretat) {

        EstadisticaGraficWidgetEntity widget = (EstadisticaGraficWidgetEntity) dashboardItem.getWidget();
        PeriodeUnitat tempsAgrupacio = widget.getTempsAgrupacio();
        // Mapa de dimensions per filtrar la consulta (pròpies del widget + selecció de filtres del dashboard)
        Map<String, List<String>> dimensionsFiltre = resolveDimensionsFiltre(widget, dadesComunsConsulta.getEntornAppId(), filtreSeleccio);

        List<Map<String, String>> labels = new ArrayList<>();
        List<Map<String, String>> files = new ArrayList<>();
        List<TableColumnsEnum> agregacionsConsulta = new ArrayList<>();

        if (UN_INDICADOR.equals(widget.getTipusDades()) || UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades()) || DOS_INDICADORS.equals(widget.getTipusDades())) {

            IndicadorTaulaEntity indicadorInfo = resolveIndicadorInfoPerRol(widget, IndicadorRolEnum.VALOR);
            if (indicadorInfo == null || indicadorInfo.getIndicador() == null) {
                throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetGraficSenseIndicador"));
            }
            IndicadorAgregacio indicadorAgregacio = IndicadorAgregacio.builder()
                .indicadorCodi(indicadorInfo.getIndicador().getCodi())
                .agregacio(indicadorInfo.getAgregacio())
                .unitatAgregacio(indicadorInfo.getUnitatAgregacio())
                .termesFormula(resoldreTermesFormula(indicadorInfo.getIndicador().getCodi(), dadesComunsConsulta.getEntornAppId()))
                .build();
            agregacionsConsulta.add(indicadorInfo.getAgregacio());

            if (UN_INDICADOR.equals(widget.getTipusDades())) {
                labels.add(Map.of("id", "agrupacio", "label", getLabelAgrupacioTemporal(tempsAgrupacio)));
                labels.add(Map.of("id", indicadorAgregacio.getIndicadorCodi(), "label", StringUtils.defaultString(indicadorInfo.getTitol())));
                if (TipusGraficEnum.GAUGE_CHART.equals(widget.getTipusGrafic())) {
                    files = resolveGaugeChartUnIndicador(
                        dadesComunsConsulta.getEntornAppId(),
                        dadesComunsConsulta.getPeriodeDates(),
                        dimensionsFiltre,
                        indicadorAgregacio,
                        seguretat);
                } else {
                    files = fetRepository.getValorsGraficUnIndicador(
                        dadesComunsConsulta.getEntornAppId(),
                        dadesComunsConsulta.getPeriodeDates().getStart(),
                        dadesComunsConsulta.getPeriodeDates().getEnd(),
                        dimensionsFiltre,
                        indicadorAgregacio,
                        tempsAgrupacio,
                        seguretat);
                }
                // files: [{'agrupacio': '', 'indicadorAgregacio.getIndicadorCodi()': ''}]

            } else if (UN_INDICADOR_AMB_DESCOMPOSICIO.equals(widget.getTipusDades())) {

                DimensioEntity descomposicioDimensio = widget.getDescomposicioDimensio();
                if (descomposicioDimensio == null) {
                    throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetGraficSenseDimensio"));
                }
                // Els gràfics circulars (PIE_CHART) sempre mostren un únic valor per categoria de descomposició
                // sobre tot el període: consultar directament sense agrupació temporal evita sumar en Java
                // agregacions no additives (MAX, MIN, AVERAGE, INITIAL, FINAL, DIFFERENCE).
                boolean agruparPerDimensioDescomposicio = Boolean.TRUE.equals(widget.getAgruparPerDimensioDescomposicio())
                    || TipusGraficEnum.PIE_CHART.equals(widget.getTipusGrafic());
                if (agruparPerDimensioDescomposicio) {
                    labels.add(Map.of("id", "agrupacio", "label", StringUtils.defaultString(descomposicioDimensio.getNom())));
                    labels.add(Map.of("id", indicadorAgregacio.getIndicadorCodi(), "label", StringUtils.defaultString(indicadorInfo.getTitol())));
                    boolean esPiePercentage = TipusGraficEnum.PIE_CHART.equals(widget.getTipusGrafic())
                        && TableColumnsEnum.PERCENTAGE.equals(indicadorAgregacio.getAgregacio());
                    if (esPiePercentage) {
                        IndicadorAgregacio queryIndicador = IndicadorAgregacio.builder()
                            .indicadorCodi(indicadorAgregacio.getIndicadorCodi())
                            .agregacio(TableColumnsEnum.SUM)
                            .unitatAgregacio(indicadorAgregacio.getUnitatAgregacio())
                            .termesFormula(indicadorAgregacio.getTermesFormula())
                            .build();
                        List<Map.Entry<String, BigDecimal>> rawFiles = fetRepository.getValorsGraficUnIndicadorAmbDescomposicioRaw(
                            dadesComunsConsulta.getEntornAppId(),
                            dadesComunsConsulta.getPeriodeDates().getStart(),
                            dadesComunsConsulta.getPeriodeDates().getEnd(),
                            dimensionsFiltre,
                            queryIndicador,
                            descomposicioDimensio.getCodi(),
                            seguretat);
                        files = normalizePiePercentages(rawFiles, "agrupacio", indicadorAgregacio.getIndicadorCodi());
                    } else {
                        files = fetRepository.getValorsGraficUnIndicadorAmbDescomposicio(
                            dadesComunsConsulta.getEntornAppId(),
                            dadesComunsConsulta.getPeriodeDates().getStart(),
                            dadesComunsConsulta.getPeriodeDates().getEnd(),
                            dimensionsFiltre,
                            indicadorAgregacio,
                            descomposicioDimensio.getCodi(),
                            seguretat);
                    }
                    // files: [{'agrupacio': '', 'indicadorAgregacio.getIndicadorCodi()': ''}]

                } else {
                    labels.add(Map.of("id", "agrupacio", "label", getLabelAgrupacioTemporal(tempsAgrupacio)));
                    labels.add(Map.of("id", "descomposicio", "label", StringUtils.defaultString(descomposicioDimensio.getNom())));
                    labels.add(Map.of("id", indicadorAgregacio.getIndicadorCodi(), "label", StringUtils.defaultString(indicadorInfo.getTitol())));
                    files = fetRepository.getValorsGraficUnIndicadorAmbDescomposicio(
                        dadesComunsConsulta.getEntornAppId(),
                        dadesComunsConsulta.getPeriodeDates().getStart(),
                        dadesComunsConsulta.getPeriodeDates().getEnd(),
                        dimensionsFiltre,
                        indicadorAgregacio,
                        descomposicioDimensio.getCodi(),
                        tempsAgrupacio,
                        seguretat);
                    // files: [{'agrupacio': '', 'descomposicio': '', 'indicadorAgregacio.getIndicadorCodi()': ''}]

                }

            } else if (DOS_INDICADORS.equals(widget.getTipusDades())) {
                IndicadorTaulaEntity indicadorMaxInfo = resolveIndicadorInfoPerRol(widget, IndicadorRolEnum.MAXIM);
                IndicadorAgregacio indicadorMaxAgregacio = (indicadorMaxInfo != null && indicadorMaxInfo.getIndicador() != null) ?
                    IndicadorAgregacio.builder()
                        .indicadorCodi(indicadorMaxInfo.getIndicador().getCodi())
                        .agregacio(indicadorMaxInfo.getAgregacio())
                        .unitatAgregacio(indicadorMaxInfo.getUnitatAgregacio())
                        .termesFormula(resoldreTermesFormula(indicadorMaxInfo.getIndicador().getCodi(), dadesComunsConsulta.getEntornAppId()))
                        .build()
                    : null;

                if (indicadorMaxAgregacio == null) {
                    throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetDosIndicadorsSenseMaxim"));
                }
                agregacionsConsulta.add(indicadorMaxInfo.getAgregacio());

                labels.add(Map.of("id", "agrupacio", "label", getLabelAgrupacioTemporal(tempsAgrupacio)));
                labels.add(Map.of("id", "col1", "label", StringUtils.defaultString(indicadorInfo.getTitol())));
                labels.add(Map.of("id", "col2", "label", indicadorMaxInfo != null ? StringUtils.defaultString(indicadorMaxInfo.getTitol()) : ""));

                if (TipusGraficEnum.GAUGE_CHART.equals(widget.getTipusGrafic())) {
                    // Per a GAUGE_CHART amb DOS_INDICADORS, el indicador mostra un únic parell valor/màxim
                    // agregat sobre tot el període: usar getValorSimpleAgregatNullable evita el calendari sintètic
                    // i la coacció de NULL a "0", retornant [] en un rang sense fets i preservant {0.0, 0.0} si hi ha fets reals a 0.
                    files = resolveGaugeChartDosIndicadors(
                        dadesComunsConsulta.getEntornAppId(),
                        dadesComunsConsulta.getPeriodeDates(),
                        dimensionsFiltre,
                        indicadorAgregacio,
                        indicadorMaxAgregacio,
                        seguretat);
                } else {
                    files = fetRepository.getValorsGraficVarisIndicadors(
                        dadesComunsConsulta.getEntornAppId(),
                        dadesComunsConsulta.getPeriodeDates().getStart(),
                        dadesComunsConsulta.getPeriodeDates().getEnd(),
                        dimensionsFiltre,
                        List.of(indicadorAgregacio, indicadorMaxAgregacio),
                        tempsAgrupacio,
                        seguretat);
                }
                // files: [{'agrupacio': '', 'col1': '<valor>', 'col2': '<màxim>'}]
            }
        } else if (VARIS_INDICADORS.equals(widget.getTipusDades())) {
            if (widget.getIndicadorsInfo() == null || widget.getIndicadorsInfo().isEmpty() || widget.getIndicadorsInfo().stream().anyMatch(c -> c == null || c.getIndicador() == null)) {
                throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetGraficSenseIndicador"));
            }
            List<IndicadorAgregacio> indicadorsAgregacio = widget.getIndicadorsInfo().stream()
                .map(columna -> IndicadorAgregacio.builder()
                    .indicadorCodi(columna.getIndicador().getCodi())
                    .agregacio(columna.getAgregacio())
                    .unitatAgregacio(columna.getUnitatAgregacio())
                    .termesFormula(resoldreTermesFormula(columna.getIndicador().getCodi(), dadesComunsConsulta.getEntornAppId()))
                    .build())
                .collect(Collectors.toList());
            widget.getIndicadorsInfo().forEach(c -> agregacionsConsulta.add(c.getAgregacio()));

            labels.add(Map.of("id", "agrupacio", "label", getLabelAgrupacioTemporal(tempsAgrupacio)));
            IntStream.range(0, widget.getIndicadorsInfo().size()).forEach(index -> {
                var indicador = widget.getIndicadorsInfo().get(index);
                labels.add(Map.of("id", "col" + (index + 1), "label", StringUtils.defaultString(indicador.getTitol())));
            });

            if (TipusGraficEnum.PIE_CHART.equals(widget.getTipusGrafic())) {
                // Per a PIE_CHART amb VARIS_INDICADORS, cada porció representa un indicador agregat sobre tot
                // el període: calcular-ho directament amb getValorSimpleAgregat evita sumar en Java agregacions
                // no additives (MAX, MIN, AVERAGE, INITIAL, FINAL, DIFFERENCE) i evita que PERCENTAGE retorni
                // 100.0 per a cada indicador.
                files = resolvePieChartVarisIndicadors(
                    dadesComunsConsulta.getEntornAppId(),
                    dadesComunsConsulta.getPeriodeDates(),
                    dimensionsFiltre,
                    indicadorsAgregacio,
                    seguretat);
            } else {
                files = fetRepository.getValorsGraficVarisIndicadors(
                    dadesComunsConsulta.getEntornAppId(),
                    dadesComunsConsulta.getPeriodeDates().getStart(),
                    dadesComunsConsulta.getPeriodeDates().getEnd(),
                    dimensionsFiltre,
                    indicadorsAgregacio,
                    tempsAgrupacio,
                    seguretat);
            }

            // files: [{'agrupacio': '', 'col1': '', .. , 'colN': ''}]

        } else {
            throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, "Tipus de dades incorrecte");
        }

        String columnaAgrupacio = "agrupacio";
        return InformeWidgetGraficItem.builder()
            .dashboardItemId(dashboardItem.getId())
            .widgetId(dashboardItem.getWidget().getId())
            .tipus(WidgetTipus.GRAFIC)
            .entornCodi(dadesComunsConsulta.getEntornCodi())
            .titol(widget.getTitol())
            .descripcio(widget.getDescripcio())
            .tipusGrafic(widget.getTipusGrafic())
            .tipusDades(widget.getTipusDades())
            .tipusValors(widget.getTipusValors())
            .labels(labels)
            .dades(filesToSeries(files, widget.getTipusGrafic(), widget.getTipusDades(), agregacionsConsulta))
            .columnaAgregacio(columnaAgrupacio)
            .llegendaX(widget.getLlegendaX())
//                .llegendaY(widget.getLlegendaY())

            .atributsVisuals((AtributsVisualsGrafic) dadesComunsConsulta.getAtributsVisuals())
            .posX(dashboardItem.getPosX())
            .posY(dashboardItem.getPosY())
            .width(dashboardItem.getWidth())
            .height(dashboardItem.getHeight())
            .destacat(Boolean.TRUE.equals(dashboardItem.getDestacat()))
            .build();
    }

    private List<Map<String, String>> resolveGaugeChartUnIndicador(Long entornAppId,
                                                                     PeriodeDates periodeDates,
                                                                     Map<String, List<String>> dimensionsFiltre,
                                                                     IndicadorAgregacio indicadorAgregacio,
                                                                     SeguretatFiltreSql seguretat) {
        if (periodeDates == null || periodeDates.start == null || periodeDates.end == null) {
            return new ArrayList<>();
        }
        String valor = fetRepository.getValorSimpleAgregatNullable(
            entornAppId,
            periodeDates.start,
            periodeDates.end,
            dimensionsFiltre,
            indicadorAgregacio,
            seguretat);
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put("agrupacio", "Total");
        fila.put(indicadorAgregacio.getIndicadorCodi(), valor);
        return Collections.singletonList(fila);
    }

    private List<Map<String, String>> resolveGaugeChartDosIndicadors(Long entornAppId,
                                                                     PeriodeDates periodeDates,
                                                                     Map<String, List<String>> dimensionsFiltre,
                                                                     IndicadorAgregacio indicadorValor,
                                                                     IndicadorAgregacio indicadorMaxim,
                                                                     SeguretatFiltreSql seguretat) {
        if (periodeDates == null || periodeDates.start == null || periodeDates.end == null) {
            return new ArrayList<>();
        }
        String valor = fetRepository.getValorSimpleAgregatNullable(
            entornAppId,
            periodeDates.start,
            periodeDates.end,
            dimensionsFiltre,
            indicadorValor,
            seguretat);
        String maxim = fetRepository.getValorSimpleAgregatNullable(
            entornAppId,
            periodeDates.start,
            periodeDates.end,
            dimensionsFiltre,
            indicadorMaxim,
            seguretat);
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put("agrupacio", "Total");
        fila.put("col1", valor);
        fila.put("col2", maxim);
        return Collections.singletonList(fila);
    }

    private List<Map<String, String>> resolvePieChartVarisIndicadors(Long entornAppId,
                                                                     PeriodeDates periodeDates,
                                                                     Map<String, List<String>> dimensionsFiltre,
                                                                     List<IndicadorAgregacio> indicadorsAgregacio,
                                                                     SeguretatFiltreSql seguretat) {
        if (periodeDates == null || periodeDates.start == null || periodeDates.end == null) {
            return new ArrayList<>();
        }
        Map<String, String> fila = new LinkedHashMap<>();
        fila.put("agrupacio", "Total");
        boolean totsPercentatge = indicadorsAgregacio.stream()
            .allMatch(ind -> TableColumnsEnum.PERCENTAGE.equals(ind.getAgregacio()));
        if (totsPercentatge) {
            List<BigDecimal> rawValues = new ArrayList<>(indicadorsAgregacio.size());
            for (IndicadorAgregacio ind : indicadorsAgregacio) {
                rawValues.add(fetRepository.getValorSimpleAgregatRaw(
                    entornAppId,
                    periodeDates.start,
                    periodeDates.end,
                    dimensionsFiltre,
                    ind,
                    seguretat));
            }
            // Excloem els valors negatius (p. ex. fórmules) abans de sumar el denominador perquè un gràfic
            // circular només mostra porcions >= 0 i les porcions visibles han de sumar exactament 100%.
            BigDecimal total = rawValues.stream()
                .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            boolean totalEsZero = total.compareTo(BigDecimal.ZERO) == 0;
            for (int i = 0; i < rawValues.size(); i++) {
                BigDecimal v = rawValues.get(i);
                if (v == null || v.compareTo(BigDecimal.ZERO) < 0) {
                    fila.put("col" + (i + 1), null);
                } else {
                    BigDecimal pct = totalEsZero
                        ? BigDecimal.ZERO
                        : v.multiply(HUNDRED).divide(total, MathContext.DECIMAL128);
                    fila.put("col" + (i + 1), pct.setScale(2, RoundingMode.HALF_UP).toPlainString());
                }
            }
        } else {
            for (int i = 0; i < indicadorsAgregacio.size(); i++) {
                String valor = fetRepository.getValorSimpleAgregatNullable(
                    entornAppId,
                    periodeDates.start,
                    periodeDates.end,
                    dimensionsFiltre,
                    indicadorsAgregacio.get(i),
                    seguretat);
                fila.put("col" + (i + 1), valor);
            }
        }
        return Collections.singletonList(fila);
    }

    /**
     * Normalitza els valors bruts ({@link BigDecimal}, sense arrodonir prèviament) d'un {@code PIE_CHART} amb
     * {@code PERCENTAGE} excloent grups de dimensió nuls i valors negatius (p. ex. fórmules) abans de calcular
     * el denominador, evitant porcions > 100%, signes invertits o col·lapse a 0 en valors fraccionaris petits.
     */
    private List<Map<String, String>> normalizePiePercentages(List<Map.Entry<String, BigDecimal>> rawFiles,
                                                              String agrupacioKey,
                                                              String valueKey) {
        if (rawFiles == null || rawFiles.isEmpty()) {
            return new ArrayList<>();
        }
        BigDecimal total = rawFiles.stream()
            .filter(entry -> entry != null && entry.getKey() != null)
            .map(Map.Entry::getValue)
            .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) > 0)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean totalEsZero = total.compareTo(BigDecimal.ZERO) == 0;
        List<Map<String, String>> normalized = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : rawFiles) {
            if (entry == null) {
                continue;
            }
            String agrupacio = entry.getKey();
            BigDecimal v = entry.getValue();
            if (agrupacio == null || v == null || v.compareTo(BigDecimal.ZERO) < 0) {
                continue;
            }
            Map<String, String> row = new LinkedHashMap<>();
            row.put(agrupacioKey, agrupacio);
            BigDecimal pct = totalEsZero
                ? BigDecimal.ZERO
                : v.multiply(HUNDRED).divide(total, MathContext.DECIMAL128);
            row.put(valueKey, pct.setScale(2, RoundingMode.HALF_UP).toPlainString());
            normalized.add(row);
        }
        return normalized;
    }

    private List<Map<String, Object>> filesToSeries(List<Map<String, String>> files,
                                                    TipusGraficEnum tipusGrafic,
                                                    TipusGraficDataEnum tipusDades) {
        return filesToSeries(files, tipusGrafic, tipusDades, null);
    }

    private List<Map<String, Object>> filesToSeries(List<Map<String, String>> files,
                                                    TipusGraficEnum tipusGrafic,
                                                    TipusGraficDataEnum tipusDades,
                                                    List<TableColumnsEnum> agregacions) {
        if (files == null || files.isEmpty()) {
            return new ArrayList<>();
        }

        String agrupacioKey = "agrupacio";
        switch (tipusGrafic) {
            case BAR_CHART:
            case LINE_CHART:
            case
                SPARK_LINE_CHART://Si se cambia la respuesta por el de una lista de valores en lugar de un mapa de {x: value, y: number} es necessario editar el front.
            case PIE_CHART:
            case GAUGE_CHART:
                if (TipusGraficDataEnum.DOS_INDICADORS.equals(tipusDades)) {
                    return convertToGaugeChartSeriesDosIndicadors(files);
                }

                List<String> keys = files.get(0).keySet().stream()
                    .filter(k -> !k.equals(agrupacioKey))
                    .collect(Collectors.toList());

                if (tipusGrafic == TipusGraficEnum.PIE_CHART && TipusGraficDataEnum.VARIS_INDICADORS.equals(tipusDades)) {
                    return convertFilesToSeriesWithKeys(files, keys, agrupacioKey, tipusGrafic, agregacions);
                }

                if (tipusGrafic == TipusGraficEnum.GAUGE_CHART && TipusGraficDataEnum.VARIS_INDICADORS.equals(tipusDades)) {
                    return convertToGaugeChartSeriesSimple(files, agrupacioKey, keys.isEmpty() ? null : keys.get(0));
                }

                boolean isSimpleMapping = files.get(0).size() == 2;

                if (isSimpleMapping) {
                    String key = extractKeyExcluding(files.get(0), agrupacioKey);
                    switch (tipusGrafic) {
                        case PIE_CHART:
                            return convertToPieChartSeriesSimple(files, agrupacioKey, key);
                        case GAUGE_CHART:
                            return convertToGaugeChartSeriesSimple(files, agrupacioKey, key);
                        default:
                            return convertToChartSeriesSimple(files, agrupacioKey, key);
                    }
                }

                if (keys.contains("descomposicio")) {
                    String valueKey = keys.stream()
                        .filter(k -> !"descomposicio".equals(k))
                        .findFirst()
                        .orElse(null);
                    TableColumnsEnum agregacio = agregacions != null && !agregacions.isEmpty() ? agregacions.get(0) : null;

                    return tipusGrafic == TipusGraficEnum.PIE_CHART
                        ? groupByAndAggregate(files, "descomposicio", valueKey, agregacio)
                        : groupByAndMapToSeries(files, agrupacioKey, "descomposicio", valueKey, agregacio);
                }

                return convertFilesToSeriesWithKeys(files, keys, agrupacioKey, tipusGrafic, agregacions);
            default:
                throw new NotImplementedException("Tipus de grafic no implementat");
        }
    }

    private String extractKeyExcluding(Map<String, String> map, String excludedKey) {
        return map.keySet().stream()
            .filter(k -> !k.equals(excludedKey))
            .findFirst()
            .orElse(null);
    }

    private List<Map<String, Object>> convertToPieChartSeriesSimple(List<Map<String, String>> files,
                                                                    String agrupacioKey,
                                                                    String valueKey) {
        // Els períodes sense dades (valor null) o amb valor negatiu no generen porció en un gràfic circular
        return files.stream()
            .filter(f -> {
                Double val = toDouble(f.get(valueKey));
                return val != null && val >= 0 && f.get(agrupacioKey) != null;
            })
            .map(f -> Map.of("label", f.get(agrupacioKey), "value", (Object) toDouble(f.get(valueKey))))
            .collect(Collectors.toList());
    }

    private List<Map<String, Object>> convertToGaugeChartSeriesSimple(List<Map<String, String>> files,
                                                                      String agrupacioKey,
                                                                      String valueKey) {
        // Els valors null (períodes sense dades) s'ignoren; una fila sense cap valor no genera dada
        return files.stream()
            .map(file -> file.entrySet().stream()
                .filter(entry -> !entry.getKey().equals(agrupacioKey))
                .map(entry -> toDouble(entry.getValue()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList()))
            .filter(valors -> !valors.isEmpty())
            .map(valors -> Map.of("value", (Object) valors.stream().mapToDouble(Double::doubleValue).sum()))
            .collect(Collectors.toList());
    }

    private List<Map<String, Object>> convertToGaugeChartSeriesDosIndicadors(List<Map<String, String>> files) {
        // Una fila sense valor (value == null) no genera dada (evita punts {value: null, max: 0.0} quan es
        // mesclen agregacions que ignoren dies sense dades amb SUM)
        return files.stream()
            .map(file -> {
                Double value = toDouble(file.get("col1"));
                Double max = toDouble(file.get("col2"));
                if (value == null) {
                    return null;
                }
                Map<String, Object> row = new HashMap<>();
                row.put("value", value);
                row.put("max", max);
                return row;
            })
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    private List<Map<String, Object>> convertToChartSeriesSimple(List<Map<String, String>> files,
                                                                 String agrupacioKey,
                                                                 String valueKey) {
        // Map.of no admet null: un període sense dades es manté amb valor null (el front el pinta com a buit).
        // Si agrupacio és null (p. ex. grup de dimensió nul·la en UN_INDICADOR_AMB_DESCOMPOSICIO agrupat per dimensió),
        // es descarta per no emetre punts {agrupacio: null, IND: null}.
        return files.stream()
            .filter(f -> f.get(agrupacioKey) != null)
            .map(f -> {
                Map<String, Object> mapped = new LinkedHashMap<>();
                mapped.put(agrupacioKey, f.get(agrupacioKey));
                mapped.put(valueKey, toDouble(f.get(valueKey)));
                return mapped;
            })
            .collect(Collectors.toList());
    }

    private List<Map<String, Object>> groupByAndAggregate(List<Map<String, String>> files,
                                                          String groupByKey,
                                                          String aggregateKey,
                                                          TableColumnsEnum agregacio) {
        // Els valors null o grups sense descomposició s'ignoren; un grup només amb nulls o valor negatiu no genera porció
        Map<String, List<Double>> valorsPerGrup = new LinkedHashMap<>();
        for (Map<String, String> f : files) {
            String grup = f.get(groupByKey);
            Double val = toDouble(f.get(aggregateKey));
            if (grup != null && val != null) {
                valorsPerGrup.computeIfAbsent(grup, k -> new ArrayList<>()).add(val);
            }
        }
        return valorsPerGrup.entrySet().stream()
            .map(entry -> {
                Double aggregated = aggregateValues(entry.getValue(), agregacio);
                if (aggregated == null || aggregated < 0) {
                    return null;
                }
                return Map.<String, Object>of("label", entry.getKey(), "value", aggregated);
            })
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    private static Double aggregateValues(List<Double> valors, TableColumnsEnum agregacio) {
        if (valors == null || valors.isEmpty()) {
            return null;
        }
        if (valors.size() == 1) {
            return valors.get(0);
        }
        if (agregacio == null) {
            return valors.stream().mapToDouble(Double::doubleValue).sum();
        }
        switch (agregacio) {
            case MAX:
                return valors.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
            case MIN:
                return valors.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
            case AVERAGE:
                return valors.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            case INITIAL:
                return valors.get(0);
            case FINAL:
                return valors.get(valors.size() - 1);
            case DIFFERENCE:
                return valors.stream().mapToDouble(Double::doubleValue).sum();
            default:
                return valors.stream().mapToDouble(Double::doubleValue).sum();
        }
    }

    private List<Map<String, Object>> groupByAndMapToSeries(List<Map<String, String>> files,
                                                            String agrupacioKey,
                                                            String descomposicioKey,
                                                            String valueKey,
                                                            TableColumnsEnum agregacio) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("d/M/yyyy");
        String agrupacioElement = files.stream()
            .map(f -> f.get(agrupacioKey))
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
        var isNumeric = isNumeric(agrupacioElement);
        var isDate = isDate(agrupacioElement);
        // Per a agregacions additives/zero-fill (SUM, PERCENTAGE), cada sèrie de descomposició present
        // al resultat s'inicialitza a 0.0 en tots els períodes per no trencar línies ni ometre zeros;
        // per a les que ignoren dies sense dades (AVERAGE, MAX, MIN, INITIAL, FINAL, DIFFERENCE) o quan
        // no s'especifica agregació es mantenen els buits (null al front) en els períodes sense fets.
        boolean zeroFillMissing = agregacio != null && !agregacio.isIgnoraDiesSenseDades();
        Set<String> allDescomposicions = zeroFillMissing
            ? files.stream()
                .filter(f -> f.get(agrupacioKey) != null)
                .map(f -> f.get(descomposicioKey))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new))
            : Collections.emptySet();

        return files.stream()
            .filter(f -> f.get(agrupacioKey) != null)
            .collect(Collectors.groupingBy(f -> f.get(agrupacioKey)))
//                        LinkedHashMap::new,
//                        Collectors.toList()))
            .entrySet().stream()
            .sorted((e1, e2) -> {
                if (isDate)
                    return LocalDate.parse(e1.getKey(), formatter).compareTo(LocalDate.parse(e2.getKey(), formatter));
                if (isNumeric)
                    return toDouble(e1.getKey()).compareTo(toDouble(e2.getKey()));
                return e1.getKey().compareTo(e2.getKey());
            })
            .map(entry -> {
                Map<String, Object> mapped = new LinkedHashMap<>();
                mapped.put(agrupacioKey, entry.getKey());
                for (String descomposicio : allDescomposicions) {
                    mapped.put(descomposicio, 0.0);
                }
                entry.getValue().forEach(f -> {
                    String descomposicio = f.get(descomposicioKey);
                    if (descomposicio != null) {
                        mapped.put(descomposicio, toDouble(f.get(valueKey)));
                    }
                });
                return mapped;
            })
            .collect(Collectors.toList());
    }

    private boolean isNumeric(String valor) {
        if (valor == null || valor.isEmpty()) return false;
        return valor.matches("-?\\d+(\\.\\d+)?");
    }

    private boolean isDate(String valor) {
        if (valor == null || valor.isEmpty()) return false;
        try {
            // Intenta analitzar la data; si fallés, llençarà una excepció
            LocalDate.parse(valor, DMYYYY_FORMATTER);
            return true; // És una data vàlida
        } catch (DateTimeParseException e) {
            return false; // No és una data vàlida
        }

    }

    private List<Map<String, Object>> convertFilesToSeriesWithKeys(List<Map<String, String>> files,
                                                                   List<String> keys,
                                                                   String agrupacioKey,
                                                                   TipusGraficEnum tipusGrafic,
                                                                   List<TableColumnsEnum> agregacions) {
        if (tipusGrafic == TipusGraficEnum.PIE_CHART) {
            // Els valors null (períodes sense dades) s'ignoren; un indicador només amb nulls o valor negatiu no genera porció
            List<Map<String, Object>> pieSeries = new ArrayList<>();
            for (int i = 0; i < keys.size(); i++) {
                String key = keys.get(i);
                TableColumnsEnum agregacio = agregacions != null && i < agregacions.size() ? agregacions.get(i) : null;
                List<Double> valors = files.stream()
                    .map(row -> toDouble(row.get(key)))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
                Double aggregated = aggregateValues(valors, agregacio);
                if (aggregated != null && aggregated >= 0) {
                    pieSeries.add(Map.of("label", key, "value", aggregated));
                }
            }
            return pieSeries;
        }

        return files.stream()
            .map(f -> {
                Map<String, Object> mapped = new LinkedHashMap<>();
                mapped.put(agrupacioKey, f.get(agrupacioKey));
                keys.forEach(k -> mapped.put(k, toDouble(f.get(k))));
                return mapped;
            })
            .collect(Collectors.toList());
    }


    private InformeWidgetItem getDadesWidgetTaula(DashboardItemEntity dashboardItem,
                                                  DadesComunsWidgetConsulta dadesComunsConsulta,
                                                  DashboardFiltreSeleccio filtreSeleccio,
                                                  SeguretatFiltreSql seguretat) throws ReportGenerationException {
        EstadisticaTaulaWidgetEntity widget = (EstadisticaTaulaWidgetEntity) dashboardItem.getWidget();
        if (widget.getDimensioAgrupacio() == null) {
            throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetTaulaSenseDimensio"));
        }
        if (widget.getColumnes() == null || widget.getColumnes().isEmpty() || widget.getColumnes().stream().anyMatch(c -> c == null || c.getIndicador() == null)) {
            throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, es.caib.comanda.ms.logic.intf.util.I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.widgetTaulaSenseColumnes"));
        }
        // Mapa de dimensions per filtrar la consulta (pròpies del widget + selecció de filtres del dashboard)
        Map<String, List<String>> dimensionsFiltre = resolveDimensionsFiltre(widget, dadesComunsConsulta.getEntornAppId(), filtreSeleccio);
        // Indicadors a calcular
        List<IndicadorAgregacio> indicadorsAgregacio = widget.getColumnes().stream()
            .map(columna -> IndicadorAgregacio.builder()
                .indicadorCodi(columna.getIndicador().getCodi())
                .agregacio(columna.getAgregacio())
                .unitatAgregacio(columna.getUnitatAgregacio())
                .termesFormula(resoldreTermesFormula(columna.getIndicador().getCodi(), dadesComunsConsulta.getEntornAppId()))
                .build())
            .collect(Collectors.toList());
        // Dimensió utilitzada per agrupar
        String dimensioAgrupacioCodi = widget.getDimensioAgrupacio().getCodi();
        // Títol efectiu de l'agrupament: sobreescriptura del widget si n'hi ha, si no el nom de la dimensió
        // (abans es retornava widget.getDimensioAgrupacio().getDescripcio(), que no coincidia amb l'etiqueta de columna real)
        String titolAgrupacioEfectiu = widget.getTitolAgrupament() != null && !widget.getTitolAgrupament().isBlank()
            ? widget.getTitolAgrupament()
            : widget.getDimensioAgrupacio().getNom();

        List<Map<String, String>> columnes = new ArrayList<>();
        columnes.add(Map.of("id", "agrupacio", "label", StringUtils.defaultString(titolAgrupacioEfectiu)));
        IntStream.range(0, widget.getColumnes().size()).forEach(index -> {
            var columna = widget.getColumnes().get(index);
            columnes.add(Map.of("id", "col" + (index + 1), "label", StringUtils.defaultString(columna.getTitol())));
        });

        List<Map<String, String>> files = fetRepository.getValorsTaulaAgregat(
            dadesComunsConsulta.getEntornAppId(),
            dadesComunsConsulta.getPeriodeDates().getStart(),
            dadesComunsConsulta.getPeriodeDates().getEnd(),
            dimensionsFiltre,
            indicadorsAgregacio,
            dimensioAgrupacioCodi,
            seguretat);

        DimensioEntity dimensioEntity = dimensioRepository.findByCodiAndEntornAppId(dimensioAgrupacioCodi, dadesComunsConsulta.getEntornAppId()).orElse(null);
        if (dimensioEntity != null && TipusDimensioEnum.TIPUS_AMB_UNITAT_ORG.contains(dimensioEntity.getTipus())) {
            Set<String> codisAgrupacio = files.stream()
                .map(c -> c.get("agrupacio"))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
            Map<String, String> codiNomPerCodi = findUnitatsOrganitzativesCodiNomByCodiInBatches(codisAgrupacio);
            files = files.stream().peek(c -> {
                String codi = c.get("agrupacio");
                if (codi != null && codiNomPerCodi.containsKey(codi)) {
                    c.put("agrupacio", codiNomPerCodi.get(codi));
                }
            }).collect(Collectors.toList());
        }

        files = applyFilesFilterSortLimit(files, widget);

        return InformeWidgetTaulaItem.builder()
            .dashboardItemId(dashboardItem.getId())
            .widgetId(dashboardItem.getWidget().getId())
            .tipus(WidgetTipus.TAULA)
            .entornCodi(dadesComunsConsulta.getEntornCodi())
            .titol(widget.getTitol())
            .descripcio(widget.getDescripcio())
            .titolAgrupament(titolAgrupacioEfectiu)
            .columnes(columnes)
            .files(files)
            .atributsVisuals((AtributsVisualsTaula) dadesComunsConsulta.getAtributsVisuals())
            .posX(dashboardItem.getPosX())
            .posY(dashboardItem.getPosY())
            .width(dashboardItem.getWidth())
            .height(dashboardItem.getHeight())
            .destacat(Boolean.TRUE.equals(dashboardItem.getDestacat()))
            .build();
    }

    private Map<String, String> findUnitatsOrganitzativesCodiNomByCodiInBatches(Set<String> codis) {
        if (codis == null || codis.isEmpty()) {
            return Map.of();
        }

        List<String> codiList = new ArrayList<>(codis);
        Map<String, String> result = new HashMap<>();

        for (int fromIndex = 0; fromIndex < codiList.size(); fromIndex += CODI_IN_QUERY_BATCH_SIZE) {
            int toIndex = Math.min(fromIndex + CODI_IN_QUERY_BATCH_SIZE, codiList.size());
            List<String> batch = codiList.subList(fromIndex, toIndex);

            unitatOrganitzativaRepository.findByCodiIn(batch).forEach(uo -> {
                if (uo.getCodi() != null) {
                    result.putIfAbsent(uo.getCodi(), uo.getCodiNom());
                }
            });
        }

        return result;
    }

    /**
     * Aplica les opcions de tractament de resultats configurades al widget de taula (vegeu
     * {@link es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaTaulaWidget}): amagar les files
     * amb totes les columnes d'indicador a zero, ordenar per una columna concreta i limitar el nombre de
     * files retornades. S'apliquen en aquest ordre — filtrar abans d'ordenar/limitar, perquè el límit s'ha
     * d'aplicar sobre les files rellevants, no sobre les que ja s'amagaran.
     */
    static List<Map<String, String>> applyFilesFilterSortLimit(List<Map<String, String>> files,
                                                               EstadisticaTaulaWidgetEntity widget) {
        List<Map<String, String>> result = files;
        if (Boolean.TRUE.equals(widget.getAmagarFilesZero())) {
            result = result.stream().filter(row -> !isTotAZero(row)).collect(Collectors.toList());
        }
        if (widget.getColumnaOrdenacio() != null
                && widget.getColumnaOrdenacio() >= 0
                && (widget.getColumnes() == null || widget.getColumnaOrdenacio() < widget.getColumnes().size())) {
            String columnName = "col" + (widget.getColumnaOrdenacio() + 1);
            boolean descendent = !OrdreDireccioEnum.ASC.equals(widget.getDireccioOrdenacio());
            boolean esColumnaData = isDateSortColumn(widget, result, columnName);
            Comparator<Map<String, String>> comparator;
            if (esColumnaData) {
                Comparator<LocalDate> dateOrder = descendent ? Comparator.reverseOrder() : Comparator.naturalOrder();
                comparator = Comparator.comparing(
                    row -> parseDateValue(row.get(columnName)),
                    Comparator.nullsLast(dateOrder)
                );
            } else {
                Comparator<Double> valueOrder = descendent ? Comparator.reverseOrder() : Comparator.naturalOrder();
                comparator = Comparator.comparing(
                    row -> parseNumericValue(row.get(columnName)),
                    Comparator.nullsLast(valueOrder)
                );
            }
            result = result.stream()
                .sorted(comparator)
                .collect(Collectors.toList());
            if (widget.getLimitResultats() != null && widget.getLimitResultats() > 0 && result.size() > widget.getLimitResultats()) {
                result = new ArrayList<>(result.subList(0, widget.getLimitResultats()));
            }
        }
        return result;
    }

    private static boolean isDateSortColumn(EstadisticaTaulaWidgetEntity widget,
                                            List<Map<String, String>> rows,
                                            String columnName) {
        if (widget.getColumnes() != null
                && widget.getColumnaOrdenacio() >= 0
                && widget.getColumnaOrdenacio() < widget.getColumnes().size()) {
            TableColumnsEnum agregacio = widget.getColumnes().get(widget.getColumnaOrdenacio()).getAgregacio();
            if (TableColumnsEnum.FIRST_SEEN.equals(agregacio) || TableColumnsEnum.LAST_SEEN.equals(agregacio)) {
                return true;
            }
        }
        boolean hasDate = false;
        for (Map<String, String> row : rows) {
            String val = row.get(columnName);
            if (val == null || val.isBlank()) {
                continue;
            }
            if (parseNumericValue(val) != null) {
                return false;
            }
            if (parseDateValue(val) != null) {
                hasDate = true;
            }
        }
        return hasDate;
    }

    private static boolean isTotAZero(Map<String, String> row) {
        return row.entrySet().stream()
            .filter(entry -> !"agrupacio".equals(entry.getKey()))
            .allMatch(entry -> {
                String value = entry.getValue();
                if (parseDateValue(value) != null) {
                    return false;
                }
                Double parsed = parseNumericValue(value);
                return parsed == null || parsed == 0.0;
            });
    }

    private static LocalDate parseDateValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDate.parse(trimmed, DMYYYY_FORMATTER);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(trimmed);
            } catch (DateTimeParseException e) {
                return null;
            }
        }
    }

    private static Double parseNumericValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String[] getColumnNames(List indicadorsList) {
        List<String> columnNames = new ArrayList<>();
        columnNames.add("agrupacio");

        for (int i = 1; i <= indicadorsList.size(); i++) {
            columnNames.add("col" + i);
        }
        return columnNames.toArray(new String[columnNames.size()]);
    }


    private String calculateValorSimple(EstadisticaSimpleWidgetEntity widget,
                                        PeriodeDates periodeConsulta,
                                        Long entornAppId,
                                        DashboardFiltreSeleccio filtreSeleccio,
                                        SeguretatFiltreSql seguretat) {
        if (periodeConsulta == null || periodeConsulta.start == null || periodeConsulta.end == null) {
            return null;
        }

        // Codi de l'indicator
        String indicadorCodi = widget.getIndicadorInfo().getIndicador().getCodi();

        // Tipus d'agregació a aplicacar a l'indicador
        TableColumnsEnum agregacio = widget.getIndicadorInfo().getAgregacio();
        PeriodeUnitat unitatAgregacio = widget.getIndicadorInfo().getUnitatAgregacio();

        IndicadorAgregacio indicadorAgregacio = IndicadorAgregacio.builder()
            .indicadorCodi(indicadorCodi)
            .agregacio(agregacio)
            .unitatAgregacio(unitatAgregacio)
            .termesFormula(resoldreTermesFormula(indicadorCodi, entornAppId))
            .build();

        // Mapa de dimensions per filtrar la consulta (pròpies del widget + selecció de filtres del dashboard)
        Map<String, List<String>> dimensionsFiltre = resolveDimensionsFiltre(widget, entornAppId, filtreSeleccio);

        // Get the aggregated value directly from the database
        return fetRepository.getValorSimpleAgregat(
            entornAppId,
            periodeConsulta.start,
            periodeConsulta.end,
            dimensionsFiltre,
            indicadorAgregacio,
            seguretat);
    }

    private String calculateCanviPercentual(EstadisticaSimpleWidgetEntity widget,
                                            String valorConsulta,
                                            PeriodeDates periodePrevi,
                                            Long entornAppId,
                                            DashboardFiltreSeleccio filtreSeleccio,
                                            SeguretatFiltreSql seguretat) {
        if (!widget.isCompararPeriodeAnterior()
            || periodePrevi == null || periodePrevi.start == null || periodePrevi.end == null) {
            return null;
        }
        Double resultatActual = toDouble(valorConsulta);
        if (resultatActual == null) {
            return null;
        }

        // Calcula el valor pel període previ
        String valorConsultaPrevia = calculateValorSimple(widget, periodePrevi, entornAppId, filtreSeleccio, seguretat);
        Double resultatPrevi = toDouble(valorConsultaPrevia);
        if (resultatPrevi == null) {
            return null;
        }

        // Calcula el percentage (sempre amb Locale.ENGLISH per consistència amb el punt decimal del repositori)
        return String.format(Locale.ENGLISH, "%.2f", getPercentatgeComparacio(resultatPrevi.doubleValue(), resultatActual.doubleValue()));
    }

    public WidgetTipus determineWidgetType(DashboardItemEntity dashboardItem) throws ReportGenerationException {
        EstadisticaWidgetEntity widget = dashboardItem.getWidget();
        if (widget instanceof EstadisticaSimpleWidgetEntity) {
            return WidgetTipus.SIMPLE;
        } else if (widget instanceof EstadisticaGraficWidgetEntity) {
            return WidgetTipus.GRAFIC;
        } else if (widget instanceof EstadisticaTaulaWidgetEntity) {
            return WidgetTipus.TAULA;
        }
        throw new ReportGenerationException(DashboardItem.class, dashboardItem.getId(), null, "Tipus de widget incorrecte");
    }

    private DadesComunsWidgetConsulta getDadesComunsConsulta(DashboardItemEntity dashboardItem,
                                                             boolean temaFosc,
                                                             DashboardFiltreSeleccio filtreSeleccio) {
        EstadisticaWidgetEntity widget = dashboardItem.getWidget();
        var entornApp = estadisticaClientHelper.entornAppFindByAppAndEntorn(widget.getAppId(), dashboardItem.getEntornId());
        if (entornApp == null || entornApp.getEntorn() == null) {
            throw new ReportGenerationException(
                DashboardItem.class,
                dashboardItem.getId(),
                null,
                I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.aplicacioDesvinculadaEntorn"));
        }
        var entorn = estadisticaClientHelper.entornById(entornApp.getEntorn().getId());
        if (entorn == null) {
            throw new ReportGenerationException(
                DashboardItem.class,
                dashboardItem.getId(),
                null,
                I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper.entornNoTrobat", entornApp.getEntorn().getId()));
        }
        // El període seleccionat pel filtre de capçalera del dashboard, si n'hi ha, no sobreescriu el període
        // propi del widget: en manté el tipus (p. ex. "darrer dia complet" o "darrers 30 dies"), però ancorat i
        // limitat al període configurat al filtre (vegeu PeriodeResolverHelper#resolvePeriod amb filterBounds).
        PeriodeDates filtreDates = filtreSeleccio != null && filtreSeleccio.hasPeriodeOverride()
            ? PeriodeResolverHelper.resolvePeriod(filtreSeleccio.getPeriode())
            : null;
        PeriodeDates periodeDates = PeriodeResolverHelper.resolvePeriod(widget.getPeriode(), filtreDates);
        AtributsVisuals atributsVisuals = resolveAtributsVisuals(dashboardItem, temaFosc);

        return DadesComunsWidgetConsulta.builder()
            .entornAppId(entornApp.getId())
            .entornCodi(entorn.getCodi())
            .periodeDates(periodeDates)
            .atributsVisuals(atributsVisuals)
            .build();
    }

    /**
     * Combina el filtre de dimensions propi del widget amb la selecció de filtres de capçalera del dashboard.
     * Un filtre de dashboard només s'aplica si el widget pertany a un entorn d'aplicació que realment té una
     * dimensió amb aquest codi - si no, el widget pertany a una altra app i el filtre se n'ignora (no es buida
     * el widget mostrant zero resultats per un filtre que no li és aplicable).
     * <p>
     * Quan la dimensió seleccionada és d'unitat organitzativa (ORGAN_GESTOR o CONSELLERIA), la selecció no es
     * filtra pel codi exacte: s'estén a tots els òrgans descendents (mateixa semàntica que el filtre de
     * seguretat per permisos d'òrgan, vegeu {@link DashboardSeguretatHelper}), perquè seleccionar una conselleria
     * ha de mostrar els fets de la pròpia conselleria i de tots els òrgans que en depenen.
     */
    private Map<String, List<String>> resolveDimensionsFiltre(EstadisticaWidgetEntity widget,
                                                              Long entornAppId,
                                                              DashboardFiltreSeleccio filtreSeleccio) {
        Map<String, List<String>> result = widget.getDimensionsValor() != null && !widget.getDimensionsValor().isEmpty()
            ? createDimensionsFiltre(widget.getDimensionsValor())
            : new LinkedHashMap<>();
        if (filtreSeleccio == null || filtreSeleccio.getDimensions() == null) {
            return result;
        }
        filtreSeleccio.getDimensions().forEach((codi, valors) -> {
            if (codi == null || valors == null || valors.isEmpty()) {
                return;
            }
            DimensioEntity dimensio = dimensioRepository.findByCodiAndEntornAppId(codi, entornAppId).orElse(null);
            if (dimensio == null) {
                return;
            }
            if (TipusDimensioEnum.TIPUS_AMB_UNITAT_ORG.contains(dimensio.getTipus())) {
                aplicarFiltreOrganAmbDescendents(result, entornAppId, valors);
            } else {
                result.put(codi, valors);
            }
        });
        return result;
    }

    /**
     * Aplica un filtre d'unitat organitzativa (seleccionat des d'una dimensió ORGAN_GESTOR o CONSELLERIA del
     * filtre de capçalera del dashboard) contra la dimensió ORGAN_GESTOR real de l'entorn d'aplicació - on els
     * fets guarden efectivament el seu òrgan gestor -, ampliant els codis seleccionats amb tots els seus
     * descendents perquè, en seleccionar una conselleria, es mostrin també els fets dels òrgans que en depenen.
     * Si l'app no té cap dimensió ORGAN_GESTOR configurada, el filtre no li és aplicable i s'ignora.
     */
    private void aplicarFiltreOrganAmbDescendents(Map<String, List<String>> result,
                                                  Long entornAppId,
                                                  List<String> valorsSeleccionats) {
        Optional<DimensioEntity> dimensioOrgan = dimensioRepository.findByEntornAppIdAndTipus(entornAppId, TipusDimensioEnum.ORGAN_GESTOR);
        if (dimensioOrgan.isEmpty()) {
            return;
        }
        List<UnitatOrganitzativaEntity> unitats = unitatOrganitzativaRepository.findByCodiIn(valorsSeleccionats);
        List<String> codisAmbDescendents = new ArrayList<>(organitzativaTreeHelper.getDescendentsIElMateix(unitats));
        if (!codisAmbDescendents.isEmpty()) {
            result.put(dimensioOrgan.get().getCodi(), codisAmbDescendents);
        }
    }

    public AtributsVisuals resolveAtributsVisuals(DashboardItemEntity dashboardItem, boolean temaFosc) {
        AtributsVisuals resolved = ensureAtributsVisualsType(dashboardItem, null);
        // Els camps propis del widget/dashboardItem sempre es fusionen primer; merge() només
        // sobreescriu els camps encara buits (veure AtributsVisuals.mergeField), i
        // applyTemplateDefaults() més avall també només emplena els que quedin a null, així que
        // el valor propi sempre guanya sobre la plantilla si està present. No es filtra per
        // "personalitzat": aquest camp és purament informatiu (indica si l'usuari ha tocat algun
        // valor) i es calcula en punts diversos (creació/edició del dashboardItem, importació,
        // clonació) que no sempre estan sincronitzats amb l'últim estat real dels atributs visuals
        // del widget (p. ex. si el widget s'edita des de la pantalla de gestió de widgets, fora del
        // dashboard) — fer-lo servir com a filtre feia que els canvis quedessin sense efecte al
        // dashboard fins que es tornés a desar el dashboardItem en si.
        AtributsVisuals atributsVisualsDash = atributsVisualsHelper.getAtributsVisuals(dashboardItem);
        if (atributsVisualsDash != null) {
            resolved = resolved.merge(atributsVisualsDash);
        }
        AtributsVisuals atributsVisualsWidget = atributsVisualsHelper.getAtributsVisuals(dashboardItem.getWidget());
        if (atributsVisualsWidget != null) {
            resolved = resolved.merge(atributsVisualsWidget);
        }
        PlantillaEntity plantilla = dashboardItem.getPlantilla() != null
            ? dashboardItem.getPlantilla()
            : dashboardItem.getDashboard() != null ? dashboardItem.getDashboard().getPlantilla() : null;
        log.debug(
            "resolveAtributsVisuals dashboardItem={} personalitzat={} destacat={} plantillaId={} plantillaNom={}",
            dashboardItem.getId(), dashboardItem.getPersonalitzat(), dashboardItem.getDestacat(),
            plantilla != null ? plantilla.getId() : null, plantilla != null ? plantilla.getNom() : null);
        if (plantilla != null) {
            boolean destacat = Boolean.TRUE.equals(dashboardItem.getDestacat());
            PaletteGroupType groupType = temaFosc
                ? (destacat ? PaletteGroupType.DARK_HIGHLIGHTED : PaletteGroupType.DARK)
                : (destacat ? PaletteGroupType.LIGHT_HIGHLIGHTED : PaletteGroupType.LIGHT);
            log.debug(
                "resolveAtributsVisuals dashboardItem={} groupType={} paletteGroups={} styleProperties={}",
                dashboardItem.getId(), groupType,
                plantilla.getPaletteGroups() != null
                    ? plantilla.getPaletteGroups().stream().map(PlantillaGrupPaletesEntity::getGroupType).collect(Collectors.toList())
                    : null,
                plantilla.getStyleProperties() != null
                    ? plantilla.getStyleProperties().stream().map(p -> p.getScope() + ":" + p.getPropertyName()).collect(Collectors.toList())
                    : null);
            dashboardStyleResolverHelper.applyTemplateDefaults(resolved, plantilla, groupType, widgetStyleScope(dashboardItem));
            log.debug("resolveAtributsVisuals dashboardItem={} resolved={}", dashboardItem.getId(), resolved);
        }
        return ensureAtributsVisualsType(dashboardItem, resolved);
    }

    private AtributsVisuals ensureAtributsVisualsType(DashboardItemEntity dashboardItem, AtributsVisuals current) {
        if (current != null) {
            return current;
        }
        if (dashboardItem.getWidget() instanceof EstadisticaSimpleWidgetEntity) {
            return new AtributsVisualsSimple();
        }
        if (dashboardItem.getWidget() instanceof EstadisticaGraficWidgetEntity) {
            return new AtributsVisualsGrafic();
        }
        if (dashboardItem.getWidget() instanceof EstadisticaTaulaWidgetEntity) {
            return new AtributsVisualsTaula();
        }
        return null;
    }

    private WidgetStyleScope widgetStyleScope(DashboardItemEntity dashboardItem) {
        if (dashboardItem.getWidget() instanceof EstadisticaSimpleWidgetEntity) {
            return WidgetStyleScope.SIMPLE;
        }
        if (dashboardItem.getWidget() instanceof EstadisticaGraficWidgetEntity) {
            return WidgetStyleScope.GRAFIC;
        }
        if (dashboardItem.getWidget() instanceof EstadisticaTaulaWidgetEntity) {
            return WidgetStyleScope.TAULA;
        }
        return WidgetStyleScope.COMMON;
    }

    private Map<String, List<String>> createDimensionsFiltre(List<DimensioValorEntity> dimensioValors) {
        Map<String, List<String>> dimensionFilters = new LinkedHashMap<>();
        for (DimensioValorEntity dimensioValor : dimensioValors) {
            String dimensionCode = dimensioValor.getDimensio().getCodi();
            String value = dimensioValor.getValor();
            dimensionFilters.computeIfAbsent(dimensionCode, k -> new ArrayList<>()).add(value);
        }
        return dimensionFilters;
    }

    private Double toDouble(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            double parsed = Double.parseDouble(value.trim());
            return Double.isFinite(parsed) ? parsed : null;
        } catch (NumberFormatException e) {
            log.warn("Error converting string to double: {}", value);
            return null;
        }
    }

    private double getPercentatgeComparacio(double valor1, double valor2) {
        if (isZero(valor1)) { // Comprova si valorPrevi és pràcticament 0
            return isZero(valor2) ? 0 : Math.signum(valor2) * 100;
        } else {
            return ((valor2 - valor1) / Math.abs(valor1)) * 100;
        }
    }

    private String getLabelAgrupacioTemporal(PeriodeUnitat tempsAgrupacio) {
        if (tempsAgrupacio == null) {
            return "";
        }
        switch (tempsAgrupacio) {
            case DIA:
                return "Dia";
            case SETMANA:
                return "Setmana";
            case MES:
                return "Mes";
            case TRIMESTRE:
                return "Trimestre";
            case ANY:
                return "Any";
            default:
                return tempsAgrupacio.name();
        }
    }

    private static boolean isZero(double valor1) {
        final double EPSILON = 1e-9; // Llindar per comparacions
        return Math.abs(valor1) < EPSILON;
    }

    private Fet toFet(FetEntity fetEntity) {
        return Fet.builder()
            .entornAppId(fetEntity.getEntornAppId())
            .temps(Temps.builder().data(fetEntity.getTemps().getData()).build())
            .dimensionsJson(fetEntity.getDimensionsJson())
            .indicadorsJson(fetEntity.getIndicadorsJson())
            .build();
    }

    private List<Fet> toFets(List<FetEntity> fetEntities) {
        return fetEntities.stream().
            map(this::toFet).
            collect(Collectors.toList());
    }

}
