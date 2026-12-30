package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.client.model.App;
import es.caib.comanda.client.model.Entorn;
import es.caib.comanda.client.model.EntornApp;
import es.caib.comanda.estadistica.back.validation.ValidGraficWidgetValidator;
import es.caib.comanda.estadistica.back.validation.ValidWidgetValidator;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OverwriteEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus;
import es.caib.comanda.estadistica.logic.intf.model.export.*;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.logic.mapper.DashboardExportMapper;
import es.caib.comanda.estadistica.logic.service.DashboardServiceImpl;
import es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.Conflict;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardTitolEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioValorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.*;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaTaulaWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.*;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteGroupType;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.ReflectionUtils;

import javax.validation.ConstraintViolation;
import javax.validation.Validator;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class DashboardImportHelper {

    private final EstadisticaClientHelper estadisticaClientHelper;
    private final AtributsVisualsHelper atributsVisualsHelper;
    private final DashboardExportMapper dashboardExportMapper;
    private final DashboardRepository dashboardRepository;
    private final DashboardTitolRepository dashboardTitolRepository;
    private final DashboardItemRepository dashboardItemRepository;
    private final PlantillaRepository plantillaRepository;
    private final IndicadorRepository indicadorRepository;
    private final EstadisticaWidgetRepository estadisticaWidgetRepository;
    private final DimensioRepository dimensioRepository;
    private final DimensioValorRepository dimensioValorRepository;
    private final PaletaRepository paletaRepository;
    private final IndicadorExportHelper indicadorExportHelper;
    private final DashboardFiltreRepository dashboardFiltreRepository;
    private final Validator validator;
    private final PaletaColorRepository paletaColorRepository;
    private final DashboardTemplatePaletteGroupRepository dashboardTemplatePaletteGroupRepository;
    private final WidgetStylePropertyRepository widgetStylePropertyRepository;
    private final EstadisticaWidgetHelper estadisticaWidgetHelper;
    private final ObjectMapper objectMapper;

    public void validateDashboardExport(List<DashboardExport> dashboards) {
        if (dashboards == null || dashboards.isEmpty()) {
            throw new IllegalArgumentException(
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.buit"));
        }
        for (int i = 0; i < dashboards.size(); i++) {
            DashboardExport dashboard = dashboards.get(i);
            List<String> errors = new ArrayList<>();
            if (validator != null) {
                Set<ConstraintViolation<DashboardExport>> violations = validator.validate(dashboard);
                violations.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .sorted()
                        .forEach(errors::add);
            }
            validateDashboardWidgetAgregacions(dashboard, errors);
            if (!errors.isEmpty()) {
                String errorDetails = String.join(", ", errors);
                String prefix = dashboards.size() > 1
                        ? I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.prefix",
                                (i + 1),
                                dashboard.getTitol() != null ? " (" + dashboard.getTitol() + ")" : "") + ": "
                        : "";
                throw new IllegalArgumentException(prefix + I18nUtil.getInstance().getI18nMessage(
                        "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.dadesInvalides",
                        errorDetails));
            }
        }
    }

    private void validateDashboardWidgetAgregacions(DashboardExport dashboard, List<String> errors) {
        if (dashboard == null || dashboard.getItems() == null) {
            return;
        }
        for (int idx = 0; idx < dashboard.getItems().size(); idx++) {
            DashboardItemExport item = dashboard.getItems().get(idx);
            if (item == null || item.getWidget() == null) continue;
            String basePath = "items[" + idx + "].widget";
            EstadisticaWidgetExport w = item.getWidget();
            validateWidgetExportPeriode(w, basePath, errors);
            if (w instanceof EstadisticaSimpleWidgetExport) {
                IndicadorTaulaExport info = ((EstadisticaSimpleWidgetExport) w).getIndicadorInfo();
                if (info == null) {
                    errors.add(basePath + ".indicadorInfo: obligatori");
                } else {
                    if (TableColumnsEnum.PERCENTAGE.equals(info.getAgregacio())) {
                        errors.add(basePath + ".indicadorInfo.agregacio: PERCENTAGE no permès en widgets simples");
                    }
                    if (TableColumnsEnum.AVERAGE.equals(info.getAgregacio()) && info.getUnitatAgregacio() == null) {
                        errors.add(basePath + ".indicadorInfo.unitatAgregacio: obligatori per a AVERAGE");
                    }
                }
            } else if (w instanceof EstadisticaGraficWidgetExport) {
                EstadisticaGraficWidgetExport gw = (EstadisticaGraficWidgetExport) w;
                if (gw.getTipusGrafic() == null) {
                    errors.add(basePath + ".tipusGrafic: obligatori");
                } else if (ValidGraficWidgetValidator.isTipusGraficNoSuportat(gw.getTipusGrafic())) {
                    errors.add(basePath + ".tipusGrafic: tipus de gràfic no suportat (" + gw.getTipusGrafic() + ")");
                }
                if (gw.getTipusDades() == null) {
                    errors.add(basePath + ".tipusDades: obligatori");
                } else if (gw.getTipusGrafic() != null
                        && !ValidGraficWidgetValidator.isTipusGraficNoSuportat(gw.getTipusGrafic())
                        && !ValidGraficWidgetValidator.isTipusDadesCompatible(gw.getTipusGrafic(), gw.getTipusDades())) {
                    errors.add(basePath + ".tipusDades: " + gw.getTipusDades() + " no permès per a " + gw.getTipusGrafic());
                }
                boolean aplicaTemps = ValidGraficWidgetValidator.aplicaTempsAgrupacio(
                        gw.getTipusGrafic(), gw.getTipusDades(), gw.getAgruparPerDimensioDescomposicio());
                if (aplicaTemps && gw.getTempsAgrupacio() == null) {
                    errors.add(basePath + ".tempsAgrupacio: obligatori");
                }
                if (TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(gw.getTipusDades())
                        && (gw.getDescomposicioDimensioCodi() == null || gw.getDescomposicioDimensioCodi().isBlank())) {
                    errors.add(basePath + ".descomposicioDimensioCodi: obligatori");
                }
                List<IndicadorTaulaExport> infos = new ArrayList<>();
                if (gw.getIndicadorInfo() != null) infos.add(gw.getIndicadorInfo());
                if (gw.getIndicadorsInfo() != null) {
                    for (int j = 0; j < gw.getIndicadorsInfo().size(); j++) {
                        IndicadorTaulaExport rawInfo = gw.getIndicadorsInfo().get(j);
                        if (rawInfo == null) {
                            errors.add(basePath + ".indicadorsInfo[" + j + "]: element nul no permès");
                        } else {
                            infos.add(rawInfo);
                        }
                    }
                }
                if (infos.isEmpty()) {
                    errors.add(basePath + ".indicadorsInfo: obligatori");
                }
                if (TipusGraficDataEnum.DOS_INDICADORS.equals(gw.getTipusDades())) {
                    if (gw.getTipusValors() == null) {
                        errors.add(basePath + ".tipusValors: obligatori per a DOS_INDICADORS");
                    }
                    boolean teMaxim = infos.stream().anyMatch(i -> IndicadorRolEnum.MAXIM.equals(i.getRol()));
                    boolean teValor = infos.stream().anyMatch(i -> !IndicadorRolEnum.MAXIM.equals(i.getRol()));
                    if (!teMaxim || !teValor) {
                        errors.add(basePath + ".indicadorsInfo: DOS_INDICADORS requereix un indicador de valor i un indicador MAXIM");
                    }
                }
                for (int j = 0; j < infos.size(); j++) {
                    IndicadorTaulaExport info = infos.get(j);
                    String indPath = basePath + ".indicadorsInfo[" + j + "]";
                    TableColumnsEnum agr = info.getAgregacio();
                    if (TableColumnsEnum.FIRST_SEEN.equals(agr) || TableColumnsEnum.LAST_SEEN.equals(agr)) {
                        errors.add(indPath + ".agregacio: " + agr + " no permès en gràfics");
                    }
                    if (TableColumnsEnum.DIFFERENCE.equals(agr)
                            && (TipusGraficEnum.PIE_CHART.equals(gw.getTipusGrafic())
                                || TipusGraficEnum.GAUGE_CHART.equals(gw.getTipusGrafic())
                                || (aplicaTemps && PeriodeUnitat.DIA.equals(gw.getTempsAgrupacio())))) {
                        errors.add(indPath + ".agregacio: DIFFERENCE no permès en "
                                + (aplicaTemps && PeriodeUnitat.DIA.equals(gw.getTempsAgrupacio())
                                    ? "tempsAgrupacio DIA" : gw.getTipusGrafic()));
                    }
                    if (TableColumnsEnum.PERCENTAGE.equals(agr)
                            && (TipusGraficEnum.GAUGE_CHART.equals(gw.getTipusGrafic()) || TipusGraficDataEnum.DOS_INDICADORS.equals(gw.getTipusDades()))) {
                        errors.add(indPath + ".agregacio: PERCENTAGE no permès en "
                                + (TipusGraficEnum.GAUGE_CHART.equals(gw.getTipusGrafic()) ? "GAUGE_CHART" : "DOS_INDICADORS"));
                    }
                    if (TableColumnsEnum.AVERAGE.equals(agr) && info.getUnitatAgregacio() == null) {
                        errors.add(indPath + ".unitatAgregacio: obligatori per a AVERAGE");
                    }
                    if (aplicaTemps && agr != null && agr.isUnitatAgregacioPermesa()
                            && info.getUnitatAgregacio() != null && gw.getTempsAgrupacio() != null
                            && getPeriodLevel(info.getUnitatAgregacio()) > getPeriodLevel(gw.getTempsAgrupacio())) {
                        errors.add(indPath + ".unitatAgregacio: no pot ser superior a tempsAgrupacio");
                    }
                }
                if (TipusGraficDataEnum.VARIS_INDICADORS.equals(gw.getTipusDades()) && !infos.isEmpty()) {
                    boolean hasPercentage = infos.stream()
                            .anyMatch(i -> TableColumnsEnum.PERCENTAGE.equals(i.getAgregacio()));
                    boolean hasNonPercentage = infos.stream()
                            .anyMatch(i -> i.getAgregacio() != null && !TableColumnsEnum.PERCENTAGE.equals(i.getAgregacio()));
                    if (hasPercentage && hasNonPercentage) {
                        errors.add(basePath + ".indicadorsInfo: no es poden combinar columnes PERCENTAGE amb altres agregacions");
                    }
                }
            } else if (w instanceof EstadisticaTaulaWidgetExport) {
                EstadisticaTaulaWidgetExport tw = (EstadisticaTaulaWidgetExport) w;
                if (tw.getDimensioAgrupacioCodi() == null || tw.getDimensioAgrupacioCodi().isBlank()) {
                    errors.add(basePath + ".dimensioAgrupacioCodi: obligatori");
                }
                if (tw.getColumnes() == null || tw.getColumnes().isEmpty()) {
                    errors.add(basePath + ".columnes: obligatori");
                } else {
                    for (int j = 0; j < tw.getColumnes().size(); j++) {
                        IndicadorTaulaExport col = tw.getColumnes().get(j);
                        if (col == null) {
                            errors.add(basePath + ".columnes[" + j + "]: element nul no permès");
                        } else if (TableColumnsEnum.AVERAGE.equals(col.getAgregacio()) && col.getUnitatAgregacio() == null) {
                            errors.add(basePath + ".columnes[" + j + "].unitatAgregacio: obligatori per a AVERAGE");
                        }
                    }
                }
                if (tw.getColumnaOrdenacio() != null) {
                    int maxIndex = tw.getColumnes() != null ? tw.getColumnes().size() - 1 : -1;
                    if (tw.getColumnaOrdenacio() < 0 || tw.getColumnaOrdenacio() > maxIndex) {
                        errors.add(basePath + ".columnaOrdenacio: fora de rang");
                    }
                }
                if (tw.getLimitResultats() != null && tw.getLimitResultats() <= 0) {
                    errors.add(basePath + ".limitResultats: ha de ser major que zero");
                }
            }
        }
    }

    private static void validateWidgetExportPeriode(EstadisticaWidgetExport w, String basePath, List<String> errors) {
        if (w == null || w.getPeriodeMode() == null) {
            return;
        }
        if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.PRESET.equals(w.getPeriodeMode())) {
            if (w.getPresetPeriode() == null) {
                errors.add(basePath + ".presetPeriode: obligatori per a PRESET");
            } else if (ValidWidgetValidator.requiresPresetCount(w.getPresetPeriode())) {
                if (w.getPresetCount() == null || w.getPresetCount() <= 0) {
                    errors.add(basePath + ".presetCount: obligatori i major que zero per a " + w.getPresetPeriode());
                }
            }
        } else if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.RELATIU.equals(w.getPeriodeMode())) {
            if (w.getRelatiuPuntReferencia() == null) {
                errors.add(basePath + ".relatiuPuntReferencia: obligatori per a RELATIU");
            }
            if (w.getRelatiuCount() == null || w.getRelatiuCount() <= 0) {
                errors.add(basePath + ".relatiuCount: obligatori i major que zero");
            }
            if (w.getRelatiueUnitat() == null) {
                errors.add(basePath + ".relatiueUnitat: obligatori per a RELATIU");
            }
            if (w.getRelatiuAlineacio() == null) {
                errors.add(basePath + ".relatiuAlineacio: obligatori per a RELATIU");
            }
        } else if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode.ABSOLUT.equals(w.getPeriodeMode())) {
            if (w.getAbsolutTipus() == null) {
                errors.add(basePath + ".absolutTipus: obligatori per a ABSOLUT");
            } else if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus.DATE_RANGE.equals(w.getAbsolutTipus())) {
                if (w.getAbsolutDataInici() == null) {
                    errors.add(basePath + ".absolutDataInici: obligatori per a DATE_RANGE");
                } else if (w.getAbsolutDataFi() != null && w.getAbsolutDataFi().isBefore(w.getAbsolutDataInici())) {
                    errors.add(basePath + ".absolutDataFi: no pot ser anterior a absolutDataInici");
                }
            } else if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus.SPECIFIC_PERIOD_OF_YEAR.equals(w.getAbsolutTipus())) {
                if (w.getAbsolutAnyReferencia() == null) {
                    errors.add(basePath + ".absolutAnyReferencia: obligatori per a SPECIFIC_PERIOD_OF_YEAR");
                } else if (es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeEspecificAny.SPECIFIC_YEAR.equals(w.getAbsolutAnyReferencia())
                        && w.getAbsolutAnyValor() == null) {
                    errors.add(basePath + ".absolutAnyValor: obligatori per a SPECIFIC_YEAR");
                }
                if (w.getAbsolutPeriodeUnitat() == null) {
                    errors.add(basePath + ".absolutPeriodeUnitat: obligatori per a SPECIFIC_PERIOD_OF_YEAR");
                }
                if (w.getAbsolutPeriodeInici() == null) {
                    errors.add(basePath + ".absolutPeriodeInici: obligatori per a SPECIFIC_PERIOD_OF_YEAR");
                }
                if (w.getAbsolutPeriodeFi() == null) {
                    errors.add(basePath + ".absolutPeriodeFi: obligatori per a SPECIFIC_PERIOD_OF_YEAR");
                }
                if (w.getAbsolutPeriodeUnitat() != null) {
                    int maxPeriod = ValidWidgetValidator.getMaxSpecificPeriodForUnit(
                            w.getAbsolutPeriodeUnitat(),
                            w.getAbsolutAnyReferencia(),
                            w.getAbsolutAnyValor());
                    if (maxPeriod == 0) {
                        errors.add(basePath + ".absolutPeriodeUnitat: unitat no suportada (" + w.getAbsolutPeriodeUnitat() + ")");
                    } else {
                        Integer inici = w.getAbsolutPeriodeInici();
                        Integer fi = w.getAbsolutPeriodeFi();
                        if (inici != null && (inici < 1 || inici > maxPeriod)) {
                            errors.add(basePath + ".absolutPeriodeInici: fora de rang (1.." + maxPeriod + ")");
                        }
                        if (fi != null && (fi < 1 || fi > maxPeriod || (inici != null && fi < inici))) {
                            errors.add(basePath + ".absolutPeriodeFi: fora de rang");
                        }
                    }
                }
            }
        }
    }

    private static int getPeriodLevel(PeriodeUnitat unitat) {
        switch (unitat) {
            case DIA: return 1;
            case SETMANA: return 2;
            case MES: return 3;
            case TRIMESTRE: return 4;
            case ANY: return 5;
            default: return 0;
        }
    }

    private static void sanitizeUnitatAgregacio(IndicadorTaulaEntity info) {
        if (info == null) return;
        if (info.getAgregacio() == null || !info.getAgregacio().isUnitatAgregacioPermesa()) {
            info.setUnitatAgregacio(null);
        }
    }

    public void applyEntornOverride(List<DashboardExport> dashboards, String entornCodi) {
        if (dashboards == null || dashboards.isEmpty() || entornCodi == null || entornCodi.isBlank()) {
            return;
        }
        for (DashboardExport dashboard : dashboards) {
            if (dashboard == null) {
                continue;
            }
            dashboard.setEntornCodi(entornCodi);
            if (dashboard.getItems() != null) {
                for (DashboardItemExport item : dashboard.getItems()) {
                    if (item != null) {
                        item.setEntornCodi(entornCodi);
                    }
                }
            }
            if (dashboard.getIndicadors() != null) {
                for (IndicadorExport indicador : dashboard.getIndicadors()) {
                    if (indicador != null) {
                        indicador.setEntornCodi(entornCodi);
                    }
                }
            }
        }
    }

    public List<PlantillaExport> parsePlantillesJson(String jsonString) throws IOException {
        if (jsonString == null || jsonString.trim().isEmpty()) {
            return Collections.emptyList();
        }
        JsonNode root = objectMapper.readTree(jsonString);
        if (root == null || root.isMissingNode() || root.isNull()) {
            return Collections.emptyList();
        }
        List<JsonNode> nodes = new ArrayList<>();
        if (root.isArray()) {
            for (JsonNode elem : root) {
                if (elem != null && !elem.isNull()) {
                    nodes.add(elem);
                }
            }
        } else if (root.isObject()) {
            nodes.add(root);
        } else {
            throw new IllegalArgumentException(I18nUtil.getInstance().getI18nMessage(
                    "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.formatInvalid"));
        }

        Map<String, PlantillaExport> plantillesMap = new LinkedHashMap<>();
        List<PlantillaExport> anonymousPlantilles = new ArrayList<>();

        for (JsonNode node : nodes) {
            if (isDashboardNode(node)) {
                DashboardExport dashboard = objectMapper.treeToValue(node, DashboardExport.class);
                if (dashboard != null) {
                    addPlantillaIfPresent(plantillesMap, anonymousPlantilles, dashboard.getPlantilla());
                    if (dashboard.getTitols() != null) {
                        for (DashboardTitolExport titol : dashboard.getTitols()) {
                            if (titol != null) {
                                addPlantillaIfPresent(plantillesMap, anonymousPlantilles, titol.getPlantilla());
                            }
                        }
                    }
                    if (dashboard.getItems() != null) {
                        for (DashboardItemExport item : dashboard.getItems()) {
                            if (item != null) {
                                addPlantillaIfPresent(plantillesMap, anonymousPlantilles, item.getPlantilla());
                            }
                        }
                    }
                }
            } else if (node.has("nom")) {
                PlantillaExport plantilla = objectMapper.treeToValue(node, PlantillaExport.class);
                addPlantillaIfPresent(plantillesMap, anonymousPlantilles, plantilla);
            } else {
                throw new IllegalArgumentException(I18nUtil.getInstance().getI18nMessage(
                        "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.formatInvalid"));
            }
        }

        List<PlantillaExport> result = new ArrayList<>(plantillesMap.values());
        result.addAll(anonymousPlantilles);
        return result;
    }

    private boolean isDashboardNode(JsonNode node) {
        return node.has("titol") || node.has("items") || node.has("titols") || node.has("filtres");
    }

    private void addPlantillaIfPresent(Map<String, PlantillaExport> map, List<PlantillaExport> anonymous, PlantillaExport plantilla) {
        if (plantilla == null) return;
        if (plantilla.getNom() != null && !plantilla.getNom().trim().isEmpty()) {
            plantilla.setNom(plantilla.getNom().trim());
            map.putIfAbsent(plantilla.getNom(), plantilla);
        } else {
            anonymous.add(plantilla);
        }
    }

    public void validatePlantillaExport(List<PlantillaExport> plantilles) {
        if (plantilles == null || plantilles.isEmpty()) {
            throw new IllegalArgumentException(
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.plantilla.buit"));
        }
        for (int i = 0; i < plantilles.size(); i++) {
            PlantillaExport plantilla = plantilles.get(i);
            if (validator != null) {
                Set<ConstraintViolation<PlantillaExport>> violations = validator.validate(plantilla);
                if (!violations.isEmpty()) {
                    String errorDetails = violations.stream()
                            .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                            .sorted()
                            .collect(Collectors.joining(", "));
                    String prefix = plantilles.size() > 1
                            ? I18nUtil.getInstance().getI18nMessage(
                                    "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.plantilla.prefix",
                                    (i + 1),
                                    plantilla.getNom() != null ? " (" + plantilla.getNom() + ")" : "") + ": "
                            : "";
                    throw new IllegalArgumentException(prefix + I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.plantilla.dadesInvalides",
                            errorDetails));
                }
            }
        }
    }

    public void checkPlantillaConflicts(List<PlantillaExport> plantilles, List<Conflict> conflicts) {
        if (plantilles == null || plantilles.isEmpty()) return;
        for (PlantillaExport plantilla : plantilles) {
            this.checkPlantillaConflicts(plantilla, conflicts);
        }
    }

    public List<PlantillaEntity> importPlantillesFromExport(List<PlantillaExport> plantilles, List<Conflict> conflicts) {
        if (plantilles == null || plantilles.isEmpty()) return Collections.emptyList();
        List<PlantillaEntity> result = new ArrayList<>();
        for (PlantillaExport plantillaExport : plantilles) {
            PlantillaEntity entity = dashboardExportMapper.toPlantillaEntity(plantillaExport);
            PlantillaEntity imported = this.importPlantilla(entity, conflicts);
            if (imported != null) {
                result.add(imported);
            }
        }
        return result;
    }

    public List<DashboardEntity> toDashboardEntity(List<DashboardExport> dashboardExportList) {
        return dashboardExportMapper.toDashboardEntity(
                dashboardExportList,
                estadisticaClientHelper,
                atributsVisualsHelper,
                indicadorRepository,
                dimensioRepository,
                dimensioValorRepository);
    }

    public List<DashboardEntity> importDashboardFromExport(List<DashboardExport> dashboardExportList, @NotNull List<Conflict> conflicts) {
        // Cal crear els indicadors de tipus FORMULA inclosos a l'exportació abans de convertir els dashboards a
        // entity, ja que aquesta conversió resol les referències dels widgets als indicadors pel seu codi
        // (vegeu DashboardExportMapper#toIndicadorEntity), que ha de trobar-los ja creats a l'entornApp destí.
        Map<String, String> remappedCodis = new HashMap<>();
        dashboardExportList.forEach(dashboard -> indicadorExportHelper.importIndicadorsFormula(dashboard, conflicts, remappedCodis));
        List<DashboardEntity> dashboardsToImport = this.toDashboardEntity(dashboardExportList);
        return this.importDashboardFromEntity(dashboardsToImport, conflicts);
    }
    public List<DashboardEntity> importDashboardFromEntity(List<DashboardEntity> dashboardEntityList, @NotNull List<Conflict> conflicts) {
        return dashboardEntityList.stream()
                .map(d -> this.importDashboardFromEntity(d, conflicts))
                .collect(Collectors.toList());
    }

    public DashboardEntity importDashboardFromEntity(DashboardEntity dashboardEntity, @NotNull List<Conflict> conflicts) {
        Conflict conflicte = this.findConflictByNom(
                dashboardEntity.getTitol(),
                null,
                DashboardExport.class.getSimpleName(),
                conflicts
        );

        if (conflicte != null) {
            switch (conflicte.getOverwrite()) {
                case EMPRAR_EXISTENT:
                    return dashboardRepository.findByTitol(dashboardEntity.getTitol());
                case CREAR_AMB_ALTRE_NOM:
                    String nom;
                    if (conflicte.getNouNom() != null && !conflicte.getNouNom().isBlank()) {
                        nom = conflicte.getNouNom();
                    } else {
                        nom = this.getElementNewNom(
                                dashboardEntity.getTitol(),
                                null,
                                DashboardExport.class.getSimpleName()
                        );
                    }
                    dashboardEntity.setTitol(nom);
                    break;
            }
        }

        if (dashboardEntity.getPlantilla() != null)
            dashboardEntity.setPlantilla(this.importPlantilla(dashboardEntity.getPlantilla(), conflicts));
        dashboardRepository.save(dashboardEntity);

        if (dashboardEntity.getTitols() != null) {
            this.importDashboardTitol(dashboardEntity.getTitols(), dashboardEntity, conflicts);
        }
        if (dashboardEntity.getItems() != null) {
            this.importDashboardItem(dashboardEntity.getItems(), dashboardEntity, conflicts);
        }
        if (dashboardEntity.getFiltres() != null) {
            this.importDashboardFiltre(dashboardEntity.getFiltres(), dashboardEntity);
        }
        return dashboardEntity;
    }

    private List<DashboardTitolEntity> importDashboardTitol(List<DashboardTitolEntity> dashboardItemEntityList, DashboardEntity dashboardEntity, List<Conflict> conflicts) {
        if (dashboardItemEntityList == null) return Collections.emptyList();
        return dashboardItemEntityList.stream()
                .map(d -> this.importDashboardTitol(d, dashboardEntity, conflicts))
                .collect(Collectors.toList());
    }

    private DashboardTitolEntity importDashboardTitol(DashboardTitolEntity dashboardTitolEntity, DashboardEntity dashboardEntity, List<Conflict> conflicts) {
        if (dashboardTitolEntity == null) return null;
        dashboardTitolEntity.setDashboard(dashboardEntity);
        if (dashboardTitolEntity.getPlantilla() != null)
            dashboardTitolEntity.setPlantilla(this.importPlantilla(dashboardTitolEntity.getPlantilla(), conflicts));
        dashboardTitolRepository.save(dashboardTitolEntity);
        return dashboardTitolEntity;
    }

    private List<DashboardItemEntity> importDashboardItem(List<DashboardItemEntity> dashboardItemEntityList, DashboardEntity dashboardEntity, List<Conflict> conflicts) {
        if (dashboardItemEntityList == null) return Collections.emptyList();
        return dashboardItemEntityList.stream()
                .map(d -> this.importDashboardItem(d, dashboardEntity, conflicts))
                .collect(Collectors.toList());
    }

    private DashboardItemEntity importDashboardItem(DashboardItemEntity dashboardItemEntity, DashboardEntity dashboardEntity, List<Conflict> conflicts) {
        if (dashboardItemEntity == null) return null;
        dashboardItemEntity.setDashboard(dashboardEntity);
        if (dashboardItemEntity.getWidget() != null) {
            dashboardItemEntity.setWidget(this.importWidget(dashboardItemEntity.getWidget(), conflicts));
        }
        if (dashboardItemEntity.getPlantilla() != null)
            dashboardItemEntity.setPlantilla(this.importPlantilla(dashboardItemEntity.getPlantilla(), conflicts));
        dashboardItemRepository.save(dashboardItemEntity);
        return dashboardItemEntity;
    }

    private List<DashboardFiltreEntity> importDashboardFiltre(List<DashboardFiltreEntity> filtreEntityList, DashboardEntity dashboardEntity) {
        if (filtreEntityList == null) return Collections.emptyList();
        return filtreEntityList.stream()
                .filter(Objects::nonNull)
                .peek(filtre -> {
                    filtre.setDashboard(dashboardEntity);
                    dashboardFiltreRepository.save(filtre);
                })
                .collect(Collectors.toList());
    }

    private EstadisticaWidgetEntity importWidget(EstadisticaWidgetEntity widgetEntity, List<Conflict> conflicts) {
        if (widgetEntity == null) return null;
        Conflict conflicte = this.findConflictByNom(
                widgetEntity.getTitol(),
                widgetEntity.getAppId(),
                EstadisticaWidgetExport.class.getSimpleName(),
                conflicts
        );

        if (conflicte != null) {
            switch (conflicte.getOverwrite()) {
                case EMPRAR_EXISTENT:
                    return estadisticaWidgetRepository.findByAppIdAndTitol(widgetEntity.getAppId(), widgetEntity.getTitol());
                case CREAR_AMB_ALTRE_NOM:
                    String nom;
                    if (conflicte.getNouNom() != null && !conflicte.getNouNom().isBlank()) {
                        nom = conflicte.getNouNom();

                        EstadisticaWidgetEntity widget = estadisticaWidgetRepository.findByAppIdAndTitol(widgetEntity.getAppId(), nom);
                        if (widget != null) return widget;
                    } else {
                        nom = this.getElementNewNom(
                                widgetEntity.getTitol(),
                                widgetEntity.getAppId(),
                                EstadisticaWidgetExport.class.getSimpleName()
                        );
                    }
                    conflicte.setNouNom(nom);
                    widgetEntity.setTitol(nom);
                    break;
            }
        } else {
            EstadisticaWidgetEntity existent = estadisticaWidgetRepository.findByAppIdAndTitol(widgetEntity.getAppId(), widgetEntity.getTitol());
            if (existent != null) return existent;
        }

        if (widgetEntity instanceof EstadisticaSimpleWidgetEntity) {
            IndicadorTaulaEntity info = ((EstadisticaSimpleWidgetEntity) widgetEntity).getIndicadorInfo();
            if (info != null) {
                info.setWidget(widgetEntity);
                sanitizeUnitatAgregacio(info);
            }
        }
        if (widgetEntity instanceof EstadisticaGraficWidgetEntity) {
            EstadisticaGraficWidgetEntity graficWidget = (EstadisticaGraficWidgetEntity) widgetEntity;
            if (graficWidget.getTipusDades() != null) {
                if (!TipusGraficDataEnum.DOS_INDICADORS.equals(graficWidget.getTipusDades())) {
                    graficWidget.setTipusValors(null);
                }
                if (!TipusGraficDataEnum.UN_INDICADOR_AMB_DESCOMPOSICIO.equals(graficWidget.getTipusDades())) {
                    graficWidget.setDescomposicioDimensio(null);
                    graficWidget.setAgruparPerDimensioDescomposicio(null);
                }
                if (graficWidget.getTipusGrafic() != null
                        && !ValidGraficWidgetValidator.aplicaTempsAgrupacio(
                                graficWidget.getTipusGrafic(), graficWidget.getTipusDades(), graficWidget.getAgruparPerDimensioDescomposicio())) {
                    graficWidget.setTempsAgrupacio(null);
                }
            }
            if (graficWidget.getIndicadorsInfo() != null) {
                if (graficWidget.getIndicadorsInfo().stream().anyMatch(Objects::isNull)) {
                    graficWidget.setIndicadorsInfo(graficWidget.getIndicadorsInfo().stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toCollection(ArrayList::new)));
                }
                boolean isDosIndicadors = TipusGraficDataEnum.DOS_INDICADORS.equals(graficWidget.getTipusDades());
                graficWidget.getIndicadorsInfo().forEach(c -> {
                    c.setWidget(widgetEntity);
                    sanitizeUnitatAgregacio(c);
                    if (isDosIndicadors) {
                        if (!IndicadorRolEnum.MAXIM.equals(c.getRol())) {
                            c.setRol(IndicadorRolEnum.VALOR);
                        }
                    } else {
                        c.setRol(null);
                    }
                });
            }
        }
        if (widgetEntity instanceof EstadisticaTaulaWidgetEntity) {
            EstadisticaTaulaWidgetEntity taulaWidget = (EstadisticaTaulaWidgetEntity) widgetEntity;
            if (taulaWidget.getColumnes() != null) {
                if (taulaWidget.getColumnes().stream().anyMatch(Objects::isNull)) {
                    taulaWidget.setColumnes(taulaWidget.getColumnes().stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toCollection(ArrayList::new)));
                }
                taulaWidget.getColumnes().forEach(c -> {
                    c.setWidget(widgetEntity);
                    sanitizeUnitatAgregacio(c);
                });
            }
        }

        estadisticaWidgetRepository.save(widgetEntity);
        return widgetEntity;
    }

    private PlantillaEntity importPlantilla(PlantillaEntity plantillaEntity, List<Conflict> conflicts) {
        if (plantillaEntity == null) return null;
        Conflict conflicte = this.findConflictByNom(
                plantillaEntity.getNom(),
                null,
                PlantillaExport.class.getSimpleName(),
                conflicts
        );

        if (conflicte != null && conflicte.getOverwrite() != null) {
            switch (conflicte.getOverwrite()) {
                case EMPRAR_EXISTENT:
                    return plantillaRepository.findByNom(plantillaEntity.getNom()).get();
                case SOBRESCRIURE:
                    PlantillaEntity existent = plantillaRepository.findByNom(plantillaEntity.getNom()).orElse(null);
                    if (existent != null) {
                        dashboardExportMapper.updatePlantillaEntityFromEntity(existent, plantillaEntity);
                        this.syncPlantillaPaletteGroups(existent, plantillaEntity.getPaletteGroups(), conflicts);
                        this.syncPlantillaStyleProperties(existent, plantillaEntity.getStyleProperties());
                        PlantillaEntity saved = plantillaRepository.save(existent);
                        if (saved.getId() != null) {
                            estadisticaWidgetHelper.clearDashboardWidgetCacheByPlantilla(saved.getId());
                        }
                        return saved;
                    }
                    break;
                case CREAR_AMB_ALTRE_NOM:
                    String nom;
                    if (conflicte.getNouNom() != null && !conflicte.getNouNom().isBlank()) {
                        nom = conflicte.getNouNom();

                        PlantillaEntity plantilla = plantillaRepository.findByNom(nom).orElse(null);
                        if (plantilla != null) return plantilla;
                    } else {
                        nom = this.getElementNewNom(
                                plantillaEntity.getNom(),
                                null,
                                PlantillaExport.class.getSimpleName()
                        );
                    }
                    conflicte.setNouNom(nom);
                    plantillaEntity.setNom(nom);
                    break;
            }
        } else {
            PlantillaEntity existent = plantillaRepository.findByNom(plantillaEntity.getNom()).orElse(null);
            if (existent != null) return existent;
        }

        this.importPlantillaGrupPaletes(plantillaEntity.getPaletteGroups(), plantillaEntity, conflicts);
        this.importWidgetStyleProperty(plantillaEntity.getStyleProperties(), plantillaEntity, conflicts);

        plantillaRepository.save(plantillaEntity);

        return plantillaEntity;
    }

    private void syncPlantillaPaletteGroups(
            PlantillaEntity entity,
            List<PlantillaGrupPaletesEntity> groups,
            List<Conflict> conflicts) {
        if (groups == null) {
            groups = Collections.emptyList();
        }
        List<PlantillaGrupPaletesEntity> existingGroups = entity.getId() != null
                ? dashboardTemplatePaletteGroupRepository.findByPlantillaId(entity.getId())
                : Collections.emptyList();
        Map<PaletteGroupType, PlantillaGrupPaletesEntity> existingByType = existingGroups != null
                ? existingGroups.stream()
                        .filter(g -> g.getGroupType() != null)
                        .collect(Collectors.toMap(PlantillaGrupPaletesEntity::getGroupType, g -> g, (a, b) -> a))
                : new HashMap<>();

        List<PlantillaGrupPaletesEntity> toKeep = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            PlantillaGrupPaletesEntity group = groups.get(i);
            if (group == null || group.getGroupType() == null) {
                continue;
            }
            PaletteGroupType groupType = group.getGroupType();
            PlantillaGrupPaletesEntity groupEntity;
            if (existingByType.containsKey(groupType)) {
                groupEntity = existingByType.get(groupType);
                existingByType.remove(groupType);
            } else {
                groupEntity = new PlantillaGrupPaletesEntity();
                groupEntity.setPlantilla(entity);
                groupEntity.setGroupType(groupType);
            }
            groupEntity.setWidgetPalette(this.importPaleta(group.getWidgetPalette(), conflicts));
            groupEntity.setChartPalette(this.importPaleta(group.getChartPalette(), conflicts));
            groupEntity.setOrdre(group.getOrdre() != null ? group.getOrdre() : i);
            toKeep.add(groupEntity);
        }

        List<PlantillaGrupPaletesEntity> toDelete = new ArrayList<>(existingByType.values());
        if (!toDelete.isEmpty()) {
            dashboardTemplatePaletteGroupRepository.deleteAll(toDelete);
        }
        if (!toKeep.isEmpty()) {
            dashboardTemplatePaletteGroupRepository.saveAll(toKeep);
        }
        entity.setPaletteGroups(toKeep);
    }

    private void syncPlantillaStyleProperties(
            PlantillaEntity entity,
            List<WidgetStylePropertyEntity> properties) {
        if (properties == null) {
            properties = Collections.emptyList();
        }
        List<WidgetStylePropertyEntity> existingProperties = entity.getId() != null
                ? widgetStylePropertyRepository.findByPlantillaId(entity.getId())
                : Collections.emptyList();
        Map<String, WidgetStylePropertyEntity> existingByKey = existingProperties != null
                ? existingProperties.stream()
                        .filter(p -> p.getScope() != null && p.getPropertyName() != null)
                        .collect(Collectors.toMap(p -> p.getScope() + ":" + p.getPropertyName(), p -> p, (a, b) -> a))
                : new HashMap<>();

        List<WidgetStylePropertyEntity> toKeep = new ArrayList<>();
        for (int i = 0; i < properties.size(); i++) {
            WidgetStylePropertyEntity property = properties.get(i);
            if (property == null || property.getScope() == null || property.getPropertyName() == null) {
                continue;
            }
            String key = property.getScope() + ":" + property.getPropertyName();
            WidgetStylePropertyEntity propertyEntity;
            if (existingByKey.containsKey(key)) {
                propertyEntity = existingByKey.get(key);
                existingByKey.remove(key);
            } else {
                propertyEntity = new WidgetStylePropertyEntity();
                propertyEntity.setPlantilla(entity);
                propertyEntity.setScope(property.getScope());
                propertyEntity.setPropertyName(property.getPropertyName());
            }
            dashboardExportMapper.updateWidgetStylePropertyEntityFromEntity(propertyEntity, property);
            if (property.getDefaultProperty() != null) {
                propertyEntity.setDefaultProperty(property.getDefaultProperty());
            } else if (propertyEntity.getDefaultProperty() == null) {
                propertyEntity.setDefaultProperty(false);
            }
            if (propertyEntity.getOrdre() == null) {
                propertyEntity.setOrdre(property.getOrdre() != null ? property.getOrdre() : i);
            }
            toKeep.add(propertyEntity);
        }

        List<WidgetStylePropertyEntity> toDelete = new ArrayList<>(existingByKey.values());
        if (!toDelete.isEmpty()) {
            widgetStylePropertyRepository.deleteAll(toDelete);
        }
        if (!toKeep.isEmpty()) {
            widgetStylePropertyRepository.saveAll(toKeep);
        }
        entity.setStyleProperties(toKeep);
    }

    private List<WidgetStylePropertyEntity> importWidgetStyleProperty(List<WidgetStylePropertyEntity> widgetStylePropertyEntityList, PlantillaEntity plantillaEntity, List<Conflict> conflicts) {
        if (widgetStylePropertyEntityList == null) return Collections.emptyList();
        return widgetStylePropertyEntityList.stream()
                .map(d -> this.importWidgetStyleProperty(d, plantillaEntity, conflicts))
                .collect(Collectors.toList());
    }

    private WidgetStylePropertyEntity importWidgetStyleProperty(WidgetStylePropertyEntity widgetStylePropertyEntity, PlantillaEntity plantillaEntity, List<Conflict> conflicts) {
        if (widgetStylePropertyEntity == null) return null;
        widgetStylePropertyEntity.setPlantilla(plantillaEntity);
//        widgetStylePropertyRepository.save(widgetStylePropertyEntity);
        return widgetStylePropertyEntity;
    }

    private List<PlantillaGrupPaletesEntity> importPlantillaGrupPaletes(List<PlantillaGrupPaletesEntity> plantillaGrupPaletesEntityList, PlantillaEntity plantillaEntity, List<Conflict> conflicts) {
        if (plantillaGrupPaletesEntityList == null) return Collections.emptyList();
        return plantillaGrupPaletesEntityList.stream()
                .map(d -> this.importPlantillaGrupPaletes(d, plantillaEntity, conflicts))
                .collect(Collectors.toList());
    }

    private PlantillaGrupPaletesEntity importPlantillaGrupPaletes(PlantillaGrupPaletesEntity plantillaGrupPaletesEntity, PlantillaEntity plantillaEntity, List<Conflict> conflicts) {
        if (plantillaGrupPaletesEntity == null) return null;
        plantillaGrupPaletesEntity.setPlantilla(plantillaEntity);
        plantillaGrupPaletesEntity.setWidgetPalette(this.importPaleta(plantillaGrupPaletesEntity.getWidgetPalette(), conflicts));
        plantillaGrupPaletesEntity.setChartPalette(this.importPaleta(plantillaGrupPaletesEntity.getChartPalette(), conflicts));
//        dashboardTemplatePaletteGroupRepository.save(plantillaGrupPaletesEntity);
        return plantillaGrupPaletesEntity;
    }

    private PaletaEntity importPaleta(PaletaEntity paletaEntity, List<Conflict> conflicts) {
        if (paletaEntity == null) return null;
        Conflict conflicte = this.findConflictByNom(
                paletaEntity.getNom(),
                null,
                PaletaExport.class.getSimpleName(),
                conflicts
        );

        if (conflicte != null && conflicte.getOverwrite() != null) {
            switch (conflicte.getOverwrite()) {
                case EMPRAR_EXISTENT:
                    return paletaRepository.findByNom(paletaEntity.getNom()).get();
                case SOBRESCRIURE:
                    PaletaEntity existent = paletaRepository.findByNom(paletaEntity.getNom()).orElse(null);
                    if (existent != null) {
                        dashboardExportMapper.updatePaletaEntityFromEntity(existent, paletaEntity);
                        this.syncPaletaColors(existent, paletaEntity.getColors());
                        PaletaEntity saved = paletaRepository.save(existent);
                        if (saved.getId() != null) {
                            dashboardTemplatePaletteGroupRepository.findByWidgetPaletteIdOrChartPaletteId(saved.getId(), saved.getId()).stream()
                                    .map(PlantillaGrupPaletesEntity::getPlantilla)
                                    .filter(Objects::nonNull)
                                    .map(PlantillaEntity::getId)
                                    .filter(Objects::nonNull)
                                    .distinct()
                                    .forEach(estadisticaWidgetHelper::clearDashboardWidgetCacheByPlantilla);
                        }
                        return saved;
                    }
                    break;
                case CREAR_AMB_ALTRE_NOM:
                    String nom;
                    if (conflicte.getNouNom() != null && !conflicte.getNouNom().isBlank()) {
                        nom = conflicte.getNouNom();

                        PaletaEntity paleta = paletaRepository.findByNom(nom).orElse(null);
                        if (paleta != null) return paleta;
                    } else {
                        nom = this.getElementNewNom(
                                paletaEntity.getNom(),
                                null,
                                PaletaExport.class.getSimpleName()
                        );
                    }
                    conflicte.setNouNom(nom);
                    paletaEntity.setNom(nom);
                    break;
            }
        } else {
            PaletaEntity existent = paletaRepository.findByNom(paletaEntity.getNom()).orElse(null);
            if (existent != null) return existent;
        }

        this.importPaletaColor(paletaEntity.getColors(), paletaEntity);

        paletaRepository.save(paletaEntity);

        return paletaEntity;
    }

    private void syncPaletaColors(PaletaEntity entity, List<PaletaColorEntity> colors) {
        if (colors == null) {
            colors = Collections.emptyList();
        }
        List<PaletaColorEntity> normalizedColors = colors.stream()
                .filter(c -> c != null && c.getValor() != null)
                .sorted(Comparator.comparing(c -> c.getPosicio() == null ? Integer.MAX_VALUE : c.getPosicio()))
                .collect(Collectors.toList());
        for (int i = 0; i < normalizedColors.size(); i++) {
            normalizedColors.get(i).setPosicio(i);
        }

        List<PaletaColorEntity> existingColors = entity.getId() != null
                ? paletaColorRepository.findByPaletaId(entity.getId())
                : Collections.emptyList();
        Map<Integer, PaletaColorEntity> existingByPosicio = existingColors != null
                ? existingColors.stream()
                        .filter(c -> c.getPosicio() != null)
                        .collect(Collectors.toMap(PaletaColorEntity::getPosicio, c -> c))
                : new HashMap<>();

        List<PaletaColorEntity> toKeep = new ArrayList<>();
        for (int pos = 0; pos < normalizedColors.size(); pos++) {
            PaletaColorEntity colorResource = normalizedColors.get(pos);
            PaletaColorEntity colorEntity;
            if (existingByPosicio.containsKey(pos)) {
                colorEntity = existingByPosicio.get(pos);
                existingByPosicio.remove(pos);
            } else {
                colorEntity = new PaletaColorEntity();
                colorEntity.setPaleta(entity);
                colorEntity.setPosicio(pos);
            }
            colorEntity.setValor(colorResource.getValor());
            toKeep.add(colorEntity);
        }

        List<PaletaColorEntity> toDelete = new ArrayList<>(existingByPosicio.values());
        if (!toDelete.isEmpty()) {
            paletaColorRepository.deleteAll(toDelete);
        }
        if (!toKeep.isEmpty()) {
            paletaColorRepository.saveAll(toKeep);
        }
        entity.setColors(toKeep);
    }

    private List<PaletaColorEntity> importPaletaColor(List<PaletaColorEntity> paletaColorEntityList, PaletaEntity paletaEntity) {
        if (paletaColorEntityList == null) return Collections.emptyList();
        return paletaColorEntityList.stream()
                .map(d -> this.importPaletaColor(d, paletaEntity))
                .collect(Collectors.toList());
    }

    private PaletaColorEntity importPaletaColor(PaletaColorEntity paletaColorEntity, PaletaEntity paletaEntity) {
        if (paletaColorEntity == null) return null;
        paletaColorEntity.setPaleta(paletaEntity);
//        paletaColorRepository.save(paletaColorEntity);
        return paletaColorEntity;
    }

    private Conflict findConflictByNom(String nom, Long appId, String tipus, List<Conflict> conflicts) {
        if (conflicts == null) return null;
        return conflicts.stream()
                .filter(c -> !c.isBloquejant() && Objects.equals(nom, c.getTitol()) && Objects.equals(appId, c.getAppId()) && Objects.equals(tipus, c.getTipo()))
                .findFirst()
                .orElse(null);
    }

    /*///////////////////////////////////////////////////////////////////////*/

    public void checkDashboardConflicts(List<DashboardExport> dashboards,
                                        @NotNull List<Conflict> conflicts) {
        dashboards.forEach(d -> this.checkDashboardConflicts(d, conflicts));
    }

    public void checkDashboardConflicts(DashboardExport dashboard,
                                        @NotNull List<Conflict> conflicts) {
        if (dashboard == null) return;
        this.addConflict(dashboard.getTitol(), null, DashboardExport.class.getSimpleName(), conflicts);

        if (dashboard.getEntornCodi() != null) {
            this.checkEntorn(dashboard.getEntornCodi(), conflicts);
        }
        if (dashboard.getAppCodi() != null) {
            this.checkApp(dashboard.getAppCodi(), conflicts);
        }

        if (dashboard.getItems() != null) {
            for (DashboardItemExport item : dashboard.getItems()) {
                this.checkDashboardItemConflicts(item, dashboard, conflicts);
            }
        }

        if (dashboard.getTitols() != null) {
            for (DashboardTitolExport titolExport : dashboard.getTitols()) {
                if (titolExport != null) {
                    this.checkPlantillaConflicts(titolExport.getPlantilla(), conflicts);
                }
            }
        }
        this.checkPlantillaConflicts(dashboard.getPlantilla(), conflicts);

        if (dashboard.getFiltres() != null) {
            for (DashboardFiltreExport filtre : dashboard.getFiltres()) {
                if (filtre != null
                        && DashboardFiltreTipus.DIMENSIO.equals(filtre.getTipus())
                        && filtre.getDimensioCodi() != null) {
                    this.checkDimensio(
                            filtre.getDimensioCodi(),
                            dashboard.getEntornCodi(),
                            dashboard.getAppCodi(),
                            conflicts);
                }
            }
        }

        // Els indicadors de tipus FORMULA inclosos a l'exportació es crearan automàticament (vegeu
        // importDashboardFromExport), però els seus components (sempre SIMPLE) han d'existir ja a l'entornApp
        // destí: es gestionen només per sincronització automàtica des de les apps, mai es creen des d'aquí.
        if (dashboard.getIndicadors() != null) {
            for (IndicadorExport indicadorExport : dashboard.getIndicadors()) {
                if (IndicadorTipus.FORMULA.equals(indicadorExport.getTipus())) {
                    if (indicadorExport.getFormula() != null) {
                        for (IndicadorFormulaTermeExport terme : indicadorExport.getFormula()) {
                            this.checkIndicador(terme.getIndicadorComponentCodi(), indicadorExport.getEntornCodi(), indicadorExport.getAppCodi(), dashboard, conflicts);
                        }
                    }
                    this.checkIndicadorConflicts(indicadorExport, conflicts);
                }
            }
        }
    }

    private void checkIndicadorConflicts(IndicadorExport indicadorExport,
                                         List<Conflict> conflicts) {
        if (indicadorExport == null) return;
        EntornApp entornApp = this.checkEntornApp(indicadorExport.getEntornCodi(), indicadorExport.getAppCodi(), conflicts);
        if (entornApp == null) return;
        Long entornAppId = entornApp.getId();
        Long appId = entornApp.getApp() != null ? entornApp.getApp().getId() : null;

        boolean existsByCodi = indicadorRepository.findByCodiAndEntornAppId(indicadorExport.getCodi(), entornAppId).isPresent();
        Optional<IndicadorEntity> existentPerNom = indicadorRepository.findByNomAndEntornAppId(indicadorExport.getNom(), entornAppId);

        if (existsByCodi) {
            String nom = indicadorExport.getNom();
            if (conflicts.stream().noneMatch(c -> Objects.equals(indicadorExport.getCodi(), c.getCodi())
                    && Objects.equals(entornAppId, c.getEntornAppId())
                    && Objects.equals(IndicadorExport.class.getSimpleName(), c.getTipo())
                    && !c.isBloquejant())) {
                Conflict conflict = new Conflict(nom, appId, IndicadorExport.class.getSimpleName());
                conflict.setEntornAppId(entornAppId);
                conflict.setCodi(indicadorExport.getCodi());
                conflicts.add(conflict);
            }
        } else if (existentPerNom.isPresent()) {
            Entorn entorn = estadisticaClientHelper.entornByCodi(indicadorExport.getEntornCodi());
            App app = estadisticaClientHelper.appFindByCodi(indicadorExport.getAppCodi());
            String appNom = (app != null && app.getNom() != null) ? app.getNom() : indicadorExport.getAppCodi();
            String entornNom = (entorn != null && entorn.getNom() != null) ? entorn.getNom() : indicadorExport.getEntornCodi();
            this.addBlockingConflict(
                    indicadorExport.getNom(),
                    indicadorExport.getCodi(),
                    appId,
                    entornAppId,
                    IndicadorExport.class.getSimpleName(),
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.indicadorNomExistent",
                            indicadorExport.getNom(),
                            existentPerNom.get().getCodi(),
                            appNom,
                            entornNom),
                    conflicts);
        }
    }

    private void checkDashboardItemConflicts(DashboardItemExport item,
                                             List<Conflict> conflicts) {
        this.checkDashboardItemConflicts(item, null, conflicts);
    }

    private void checkDashboardItemConflicts(DashboardItemExport item,
                                             DashboardExport dashboard,
                                             List<Conflict> conflicts) {
        if (item == null) return;
        App app = item.getAppCodi() != null ? this.checkApp(item.getAppCodi(), conflicts) : null;
        Long appId = app != null ? app.getId() : null;
        if (item.getWidget() != null) {
            this.addConflict(item.getWidget().getTitol(), appId, EstadisticaWidgetExport.class.getSimpleName(), conflicts);
        }
        this.checkPlantillaConflicts(item.getPlantilla(), conflicts);

        EstadisticaWidgetExport widget = item.getWidget();
        if (widget != null && widget.getDimensionsValor() != null) {
            for (DimensioValorExport dmv : widget.getDimensionsValor()) {
                if (dmv != null && dmv.getDimensioCodi() != null) {
                    if (dmv.getValor() != null && !dmv.getValor().isBlank()) {
                        this.checkDimensioValor(dmv.getDimensioCodi(), dmv.getValor(), item.getEntornCodi(), item.getAppCodi(), conflicts);
                    } else {
                        this.checkDimensio(dmv.getDimensioCodi(), item.getEntornCodi(), item.getAppCodi(), conflicts);
                    }
                }
            }
        }

        if (widget instanceof EstadisticaSimpleWidgetExport) {
            EstadisticaSimpleWidgetExport w = (EstadisticaSimpleWidgetExport) widget;
            if (w.getIndicadorInfo() != null)
                this.checkIndicador(w.getIndicadorInfo().getIndicadorCodi(), item.getEntornCodi(), item.getAppCodi(), dashboard, conflicts);
        } else if (widget instanceof EstadisticaGraficWidgetExport) {
            EstadisticaGraficWidgetExport w = (EstadisticaGraficWidgetExport) widget;
            if (w.getIndicadorInfo() != null)
                this.checkIndicador(w.getIndicadorInfo().getIndicadorCodi(), item.getEntornCodi(), item.getAppCodi(), dashboard, conflicts);
            if (w.getIndicadorsInfo() != null) {
                for (IndicadorTaulaExport info : w.getIndicadorsInfo()) {
                    if (info != null && info.getIndicadorCodi() != null)
                        this.checkIndicador(info.getIndicadorCodi(), item.getEntornCodi(), item.getAppCodi(), dashboard, conflicts);
                }
            }
            if (w.getDescomposicioDimensioCodi() != null)
                this.checkDimensio(w.getDescomposicioDimensioCodi(), item.getEntornCodi(), item.getAppCodi(), conflicts);
        } else if (widget instanceof EstadisticaTaulaWidgetExport) {
            EstadisticaTaulaWidgetExport w = (EstadisticaTaulaWidgetExport) widget;
            if (w.getColumnes() != null) {
                for (IndicadorTaulaExport columna : w.getColumnes()) {
                    if (columna != null && columna.getIndicadorCodi() != null)
                        this.checkIndicador(columna.getIndicadorCodi(), item.getEntornCodi(), item.getAppCodi(), dashboard, conflicts);
                }
            }
            if (w.getDimensioAgrupacioCodi() != null)
                this.checkDimensio(w.getDimensioAgrupacioCodi(), item.getEntornCodi(), item.getAppCodi(), conflicts);
        }
    }

    private void checkPlantillaConflicts(PlantillaExport plantillaExport,
                                        List<Conflict> conflicts) {
        if (plantillaExport == null || plantillaExport.getNom() == null) return;

        PlantillaEntity existentPlantilla = plantillaRepository.findByNom(plantillaExport.getNom()).orElse(null);
        if (existentPlantilla != null && this.hasPlantillaDifferences(plantillaExport, existentPlantilla)) {
            this.addConflict(plantillaExport.getNom(), null, PlantillaExport.class.getSimpleName(), conflicts);
        }

        if (plantillaExport.getPaletteGroups() != null) {
            for (PlantillaGrupPaletesExport group : plantillaExport.getPaletteGroups()) {
                if (group != null) {
                    this.checkPaletaConflicts(group.getWidgetPalette(), conflicts);
                    this.checkPaletaConflicts(group.getChartPalette(), conflicts);
                }
            }
        }
    }

    private void checkPaletaConflicts(PaletaExport paletaExport,
                                        List<Conflict> conflicts) {
        if (paletaExport == null || paletaExport.getNom() == null) return;
        PaletaEntity existentPaleta = paletaRepository.findByNom(paletaExport.getNom()).orElse(null);
        if (existentPaleta != null && this.hasPaletaDifferences(paletaExport, existentPaleta)) {
            this.addConflict(paletaExport.getNom(), null, PaletaExport.class.getSimpleName(), conflicts);
        }
    }

    public boolean hasPaletaDifferences(PaletaExport export, PaletaEntity existent) {
        if (export == null || existent == null) {
            return false;
        }

        PaletaExport existentDto = dashboardExportMapper.toPaletaExport(existent);
        if (existentDto == null) {
            return true;
        }

        for (Field exportField : PaletaExport.class.getDeclaredFields()) {
            if (Modifier.isStatic(exportField.getModifiers()) || exportField.isSynthetic()) {
                continue;
            }
            // Els colors es comproven més abaix. El nom no es té en compte en comparar el contingut.
            if ("colors".equals(exportField.getName()) || "nom".equals(exportField.getName())) {
                continue;
            }

            ReflectionUtils.makeAccessible(exportField);
            Object exportVal = ReflectionUtils.getField(exportField, export);
            Object existentVal = ReflectionUtils.getField(exportField, existentDto);

            if (exportVal instanceof String || existentVal instanceof String) {
                String s1 = exportVal != null ? ((String) exportVal).trim() : null;
                String s2 = existentVal != null ? ((String) existentVal).trim() : null;
                if ((s1 == null || s1.isEmpty()) && (s2 == null || s2.isEmpty())) {
                    continue;
                }
                if (!Objects.equals(s1, s2)) {
                    return true;
                }
            } else if (!Objects.equals(exportVal, existentVal)) {
                return true;
            }
        }

        List<String> exportColors = this.normalizeColors(export.getColors());
        List<String> dbColors = this.normalizeColors(existentDto.getColors());

        return !exportColors.equals(dbColors);
    }

    private List<String> normalizeColors(String colors) {
        if (colors == null || colors.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(colors.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT))
                .collect(Collectors.toList());
    }

    public boolean hasPlantillaDifferences(PlantillaExport export, PlantillaEntity existent) {
        if (export == null || existent == null) {
            return false;
        }

        PlantillaExport existentDto = dashboardExportMapper.toPlantillaExport(existent);
        if (existentDto == null) {
            return true;
        }

        for (Field exportField : PlantillaExport.class.getDeclaredFields()) {
            if (Modifier.isStatic(exportField.getModifiers()) || exportField.isSynthetic()) {
                continue;
            }
            // Nom no es té en compte. paletteGroups i styleProperties es comproven més abaix.
            if ("paletteGroups".equals(exportField.getName()) || "styleProperties".equals(exportField.getName()) || "nom".equals(exportField.getName())) {
                continue;
            }

            ReflectionUtils.makeAccessible(exportField);
            Object exportVal = ReflectionUtils.getField(exportField, export);
            Object existentVal = ReflectionUtils.getField(exportField, existentDto);

            if (exportVal instanceof String || existentVal instanceof String) {
                String s1 = exportVal != null ? ((String) exportVal).trim() : null;
                String s2 = existentVal != null ? ((String) existentVal).trim() : null;
                if ((s1 == null || s1.isEmpty()) && (s2 == null || s2.isEmpty())) {
                    continue;
                }
                if (!Objects.equals(s1, s2)) {
                    return true;
                }
            } else if (!Objects.equals(exportVal, existentVal)) {
                return true;
            }
        }

        if (export.getPaletteGroups() != null) {
            for (PlantillaGrupPaletesExport group : export.getPaletteGroups()) {
                if (group != null) {
                    if (group.getWidgetPalette() != null && group.getWidgetPalette().getNom() != null) {
                        PaletaEntity existentPaleta = paletaRepository.findByNom(group.getWidgetPalette().getNom()).orElse(null);
                        if (existentPaleta != null && this.hasPaletaDifferences(group.getWidgetPalette(), existentPaleta)) {
                            return true;
                        }
                    }
                    if (group.getChartPalette() != null && group.getChartPalette().getNom() != null) {
                        PaletaEntity existentPaleta = paletaRepository.findByNom(group.getChartPalette().getNom()).orElse(null);
                        if (existentPaleta != null && this.hasPaletaDifferences(group.getChartPalette(), existentPaleta)) {
                            return true;
                        }
                    }
                }
            }
        }

        List<PlantillaGrupPaletesExport> exportGroups = export.getPaletteGroups();
        List<PlantillaGrupPaletesExport> dbGroups = existentDto.getPaletteGroups();
        boolean exportGroupsEmpty = exportGroups == null || exportGroups.isEmpty();
        boolean dbGroupsEmpty = dbGroups == null || dbGroups.isEmpty();
        if (exportGroupsEmpty != dbGroupsEmpty) {
            return true;
        }
        if (!exportGroupsEmpty) {
            Map<PaletteGroupType, PlantillaGrupPaletesExport> exportGroupsByType = exportGroups.stream()
                    .filter(g -> g.getGroupType() != null)
                    .collect(Collectors.toMap(PlantillaGrupPaletesExport::getGroupType, g -> g, (a, b) -> a));

            Map<PaletteGroupType, PlantillaGrupPaletesExport> dbGroupsByType = dbGroups.stream()
                    .filter(g -> g.getGroupType() != null)
                    .collect(Collectors.toMap(PlantillaGrupPaletesExport::getGroupType, g -> g, (a, b) -> a));

            if (!exportGroupsByType.keySet().equals(dbGroupsByType.keySet())) {
                return true;
            }

            for (PaletteGroupType type : exportGroupsByType.keySet()) {
                PlantillaGrupPaletesExport eg = exportGroupsByType.get(type);
                PlantillaGrupPaletesExport dg = dbGroupsByType.get(type);
                String egWidgetNom = eg.getWidgetPalette() != null ? eg.getWidgetPalette().getNom() : null;
                String dgWidgetNom = dg.getWidgetPalette() != null ? dg.getWidgetPalette().getNom() : null;
                if (!Objects.equals(egWidgetNom, dgWidgetNom)) {
                    return true;
                }
                String egChartNom = eg.getChartPalette() != null ? eg.getChartPalette().getNom() : null;
                String dgChartNom = dg.getChartPalette() != null ? dg.getChartPalette().getNom() : null;
                if (!Objects.equals(egChartNom, dgChartNom)) {
                    return true;
                }
            }
        }

        List<WidgetStylePropertyExport> exportProps = export.getStyleProperties();
        List<WidgetStylePropertyExport> dbProps = existentDto.getStyleProperties();
        boolean exportPropsEmpty = exportProps == null || exportProps.isEmpty();
        boolean dbPropsEmpty = dbProps == null || dbProps.isEmpty();
        if (exportPropsEmpty != dbPropsEmpty) {
            return true;
        }
        if (!exportPropsEmpty) {
            Map<String, WidgetStylePropertyExport> exportPropsByKey = exportProps.stream()
                    .filter(p -> p.getScope() != null && p.getPropertyName() != null)
                    .collect(Collectors.toMap(p -> p.getScope() + ":" + p.getPropertyName(), p -> p, (a, b) -> a));

            Map<String, WidgetStylePropertyExport> dbPropsByKey = dbProps.stream()
                    .filter(p -> p.getScope() != null && p.getPropertyName() != null)
                    .collect(Collectors.toMap(p -> p.getScope() + ":" + p.getPropertyName(), p -> p, (a, b) -> a));

            if (!exportPropsByKey.keySet().equals(dbPropsByKey.keySet())) {
                return true;
            }

            for (String key : exportPropsByKey.keySet()) {
                WidgetStylePropertyExport ep = exportPropsByKey.get(key);
                WidgetStylePropertyExport dp = dbPropsByKey.get(key);
                if (this.hasStylePropertyDifferences(ep, dp)) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean hasStylePropertyDifferences(WidgetStylePropertyExport exportProp, WidgetStylePropertyExport dbProp) {
        if (exportProp == null || dbProp == null) {
            return (exportProp != null) || (dbProp != null);
        }

        for (Field exportField : WidgetStylePropertyExport.class.getDeclaredFields()) {
            if (Modifier.isStatic(exportField.getModifiers()) || exportField.isSynthetic()) {
                continue;
            }
            if ("ordre".equals(exportField.getName())) {
                continue;
            }

            ReflectionUtils.makeAccessible(exportField);
            Object exportVal = ReflectionUtils.getField(exportField, exportProp);
            Object dbVal = ReflectionUtils.getField(exportField, dbProp);

            if ("defaultProperty".equals(exportField.getName())) {
                if (Boolean.TRUE.equals(exportVal) != Boolean.TRUE.equals(dbVal)) {
                    return true;
                }
            } else if (exportVal instanceof String || dbVal instanceof String) {
                String s1 = exportVal != null ? ((String) exportVal).trim() : null;
                String s2 = dbVal != null ? ((String) dbVal).trim() : null;
                if ((s1 == null || s1.isEmpty()) && (s2 == null || s2.isEmpty())) {
                    continue;
                }
                if (!Objects.equals(s1, s2)) {
                    return true;
                }
            } else if (!Objects.equals(exportVal, dbVal)) {
                return true;
            }
        }
        return false;
    }

    private void addConflict(String nom, Long appId, String tipus, List<Conflict> conflicts) {
        if (this.existsElementByNom(nom, appId, tipus)) {
            if (conflicts.stream()
                    .noneMatch(c -> Objects.equals(nom, c.getTitol()) && Objects.equals(appId, c.getAppId()) && Objects.equals(tipus, c.getTipo()))) {
                String suggerenciaNouNom = this.getElementNewNom(nom, appId, tipus);
                Conflict conflict = new Conflict(nom, appId, tipus);
                conflict.setSuggerenciaNouNom(suggerenciaNouNom);
                if (DashboardExport.class.getSimpleName().equals(tipus)) {
                    conflict.setOverwrite(OverwriteEnum.CREAR_AMB_ALTRE_NOM);
                }
                conflicts.add(conflict);
            }
        }
    }
    private Object getElementByNom(String nom, Long appId, String tipus) {
        if (DashboardExport.class.getSimpleName().equals(tipus)) {
            return dashboardRepository.findByTitol(nom);
        } else if (EstadisticaWidgetExport.class.getSimpleName().equals(tipus)) {
            return estadisticaWidgetRepository.findByAppIdAndTitol(appId, nom);
        } else if (PlantillaExport.class.getSimpleName().equals(tipus)) {
            return plantillaRepository.findByNom(nom).orElse(null);
        } else if (PaletaExport.class.getSimpleName().equals(tipus)) {
            return paletaRepository.findByNom(nom).orElse(null);
        }
        return null;
    }
    public boolean existsElementByNom(String nom, Long appId, String tipus) {
        return this.getElementByNom(nom, appId, tipus) != null;
    }

    private static final int MAX_TRIES_NOU_NOM = 100;

    private int getElementMaxNomLength(String tipus) {
        if (DashboardExport.class.getSimpleName().equals(tipus)) {
            return DashboardEntity.TITOL_MAX_LENGTH;
        } else if (EstadisticaWidgetExport.class.getSimpleName().equals(tipus)) {
            return EstadisticaWidgetEntity.TITOL_MAX_LENGTH;
        } else if (PlantillaExport.class.getSimpleName().equals(tipus)) {
            return PlantillaEntity.NOM_MAX_LENGTH;
        } else if (PaletaExport.class.getSimpleName().equals(tipus)) {
            return PaletaEntity.NOM_MAX_LENGTH;
        }
        return 64;
    }

    private String getElementNewNom(String nomEntrada, Long appId, String tipus) {
        int contador = 0;
        String temp = nomEntrada;
        while (this.existsElementByNom(temp, appId, tipus)) {
            contador++;
            if (contador > MAX_TRIES_NOU_NOM) {
                return nomEntrada;
            }
            String suffix = " (" + contador + ")";
            int maxLen = getElementMaxNomLength(tipus);
            int maxBaseLen = maxLen - suffix.length();
            String base = nomEntrada.length() > maxBaseLen ? nomEntrada.substring(0, maxBaseLen) : nomEntrada;
            temp = base + suffix;
        }
        return temp;
    }

    /*///////////////////////////////////////////////////////////////////////*/

    private void addBlockingConflict(String codi, Long appId, String tipus, String missatgeError, List<Conflict> conflicts) {
        this.addBlockingConflict(codi, codi, appId, null, tipus, missatgeError, conflicts);
    }

    private void addBlockingConflict(String titol, String codi, Long appId, Long entornAppId, String tipus, String missatgeError, List<Conflict> conflicts) {
        if (conflicts != null && conflicts.stream().noneMatch(c -> Objects.equals(codi, c.getCodi())
                && Objects.equals(appId, c.getAppId())
                && Objects.equals(entornAppId, c.getEntornAppId())
                && Objects.equals(tipus, c.getTipo())
                && c.isBloquejant())) {
            Conflict conflict = new Conflict(titol, appId, tipus);
            conflict.setCodi(codi);
            conflict.setEntornAppId(entornAppId);
            conflict.setBloquejant(true);
            conflict.setMissatgeError(missatgeError);
            conflicts.add(conflict);
        }
    }

    private Entorn checkEntorn(String entornCodi, List<Conflict> conflicts) {
        Entorn entorn = estadisticaClientHelper.entornByCodi(entornCodi);
        if (entorn == null) {
            this.addBlockingConflict(entornCodi, null, "EntornExport",
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.entorn",
                            entornCodi),
                    conflicts);
            return null;
        }
        return entorn;
    }

    private App checkApp(String appCodi, List<Conflict> conflicts) {
        App app = estadisticaClientHelper.appFindByCodi(appCodi);
        if (app == null) {
            this.addBlockingConflict(appCodi, null, "AppExport",
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.app",
                            appCodi),
                    conflicts);
            return null;
        }
        return app;
    }

    private EntornApp checkEntornApp(String entornCodi, String appCodi, List<Conflict> conflicts) {
        Entorn entorn = this.checkEntorn(entornCodi, conflicts);
        App app = this.checkApp(appCodi, conflicts);
        if (entorn == null || app == null) {
            return null;
        }
        EntornApp entornApp = null;
        try {
            entornApp = estadisticaClientHelper.entornAppFindByAppAndEntorn(app.getId(), entorn.getId());
        } catch (Exception ignore) {}
        if (entornApp == null) {
            this.addBlockingConflict(appCodi + " (" + entornCodi + ")", app.getId(), "EntornAppExport",
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.entornApp",
                            entornCodi,
                            appCodi),
                    conflicts);
            return null;
        }
        return entornApp;
    }

    private EntornApp checkEntornApp(String entornCodi, String appCodi) {
        return this.checkEntornApp(entornCodi, appCodi, null);
    }

    private IndicadorEntity checkIndicador(String indicadorCodi, String entornCodi, String appCodi, List<Conflict> conflicts) {
        return this.checkIndicador(indicadorCodi, entornCodi, appCodi, null, conflicts);
    }

    /**
     * Igual que {@link #checkIndicador(String, String, String, List)}, però si l'indicador no existeix encara a
     * l'entornApp destí, no es considera un conflicte quan es tracta d'un indicador de tipus FORMULA inclòs a
     * {@code dashboard.getIndicadors()}: es crearà automàticament en importar (vegeu importDashboardFromExport
     * i IndicadorExportHelper#importIndicadorsFormula), per això aquí no cal bloquejar la importació.
     */
    private IndicadorEntity checkIndicador(String indicadorCodi, String entornCodi, String appCodi, DashboardExport dashboard, List<Conflict> conflicts) {
        EntornApp entornApp = this.checkEntornApp(entornCodi, appCodi, conflicts);
        if (entornApp == null) {
            return null;
        }
        IndicadorEntity indicador = indicadorRepository.findByCodiAndEntornAppId(indicadorCodi, entornApp.getId()).orElse(null);
        if (indicador == null) {
            boolean pendentImportacio = dashboard != null && dashboard.getIndicadors() != null
                    && dashboard.getIndicadors().stream().anyMatch(indicadorExport ->
                            IndicadorTipus.FORMULA.equals(indicadorExport.getTipus())
                                    && Objects.equals(indicadorCodi, indicadorExport.getCodi())
                                    && Objects.equals(entornCodi, indicadorExport.getEntornCodi())
                                    && Objects.equals(appCodi, indicadorExport.getAppCodi()));
            if (pendentImportacio) return null;
            Entorn entorn = estadisticaClientHelper.entornByCodi(entornCodi);
            App app = estadisticaClientHelper.appFindByCodi(appCodi);
            String appNom = (app != null && app.getNom() != null) ? app.getNom() : appCodi;
            String entornNom = (entorn != null && entorn.getNom() != null) ? entorn.getNom() : entornCodi;
            this.addBlockingConflict(indicadorCodi, indicadorCodi, app != null ? app.getId() : null, entornApp.getId(), IndicadorExport.class.getSimpleName(),
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.indicador",
                            indicadorCodi,
                            appNom,
                            entornNom),
                    conflicts);
            return null;
        }
        return indicador;
    }

    private DimensioEntity checkDimensio(String dimensioCodi, String entornCodi, String appCodi, List<Conflict> conflicts) {
        EntornApp entornApp = this.checkEntornApp(entornCodi, appCodi, conflicts);
        if (entornApp == null) {
            return null;
        }
        DimensioEntity dimensio = dimensioRepository.findByCodiAndEntornAppId(dimensioCodi, entornApp.getId()).orElse(null);
        if (dimensio == null) {
            Entorn entorn = estadisticaClientHelper.entornByCodi(entornCodi);
            App app = estadisticaClientHelper.appFindByCodi(appCodi);
            String appNom = (app != null && app.getNom() != null) ? app.getNom() : appCodi;
            String entornNom = (entorn != null && entorn.getNom() != null) ? entorn.getNom() : entornCodi;
            this.addBlockingConflict(dimensioCodi, dimensioCodi, app != null ? app.getId() : null, entornApp.getId(), "DimensioExport",
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.dimensio",
                            dimensioCodi,
                            appNom,
                            entornNom),
                    conflicts);
            return null;
        }
        return dimensio;
    }

    private DimensioValorEntity checkDimensioValor(String dimensioCodi, String valor, String entornCodi, String appCodi, List<Conflict> conflicts) {
        DimensioEntity dimensio = this.checkDimensio(dimensioCodi, entornCodi, appCodi, conflicts);
        if (dimensio == null) {
            return null;
        }
        if (valor == null) {
            return null;
        }
        DimensioValorEntity dimensioValor = dimensioValorRepository.findByDimensioAndValor(dimensio, valor).orElse(null);
        if (dimensioValor == null) {
            Entorn entorn = estadisticaClientHelper.entornByCodi(entornCodi);
            App app = estadisticaClientHelper.appFindByCodi(appCodi);
            String appNom = (app != null && app.getNom() != null) ? app.getNom() : appCodi;
            String entornNom = (entorn != null && entorn.getNom() != null) ? entorn.getNom() : entornCodi;
            this.addBlockingConflict(
                    dimensioCodi + " (" + valor + ")",
                    dimensioCodi + " (" + valor + ")",
                    app != null ? app.getId() : null,
                    dimensio.getEntornAppId(),
                    "DimensioValorExport",
                    I18nUtil.getInstance().getI18nMessage(
                            "es.caib.comanda.estadistica.logic.helper.DashboardImportHelper.error.dimensioValor",
                            valor,
                            dimensioCodi,
                            appNom,
                            entornNom),
                    conflicts);
            return null;
        }
        return dimensioValor;
    }
}
