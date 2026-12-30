package es.caib.comanda.estadistica.logic.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.caib.comanda.client.model.acl.PermissionEnum;
import es.caib.comanda.client.model.acl.ResourceType;
import es.caib.comanda.estadistica.logic.helper.*;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsTitol;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetParams;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetTitolItem;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.Dashboard;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardPreferit;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardTitolTipus;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OverwriteEnum;
import es.caib.comanda.estadistica.logic.intf.model.export.DashboardExport;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteGroupType;
import es.caib.comanda.estadistica.logic.intf.model.paleta.WidgetStyleScope;
import es.caib.comanda.estadistica.logic.intf.model.widget.EntornResource;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.logic.intf.service.DashboardService;
import es.caib.comanda.estadistica.logic.intf.validation.ValidConflict;
import es.caib.comanda.estadistica.logic.mapper.DashboardClonerMapper;
import es.caib.comanda.estadistica.logic.mapper.DashboardExportMapper;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardPreferitEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardTitolEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaEntity;
import es.caib.comanda.estadistica.persist.repository.*;
import es.caib.comanda.ms.logic.helper.AuthenticationHelper;
import es.caib.comanda.ms.logic.intf.annotation.ResourceField;
import es.caib.comanda.ms.logic.intf.exception.*;
import es.caib.comanda.ms.logic.intf.model.DownloadableFile;
import es.caib.comanda.ms.logic.intf.model.FileReference;
import es.caib.comanda.ms.logic.intf.model.ReportFileType;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import es.caib.comanda.ms.logic.service.BaseMutableResourceService;
import org.springframework.security.access.AccessDeniedException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldNameConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementació del servei per gestionar la lògica de negoci relacionada amb els dashboards.
 * Aquesta classe extend BaseReadonlyResourceService i implementa la interfície DashboardService.
 *
 * Proporciona funcionalitats específiques per treballar amb el model de dades Dashboard,
 * interactuant amb l'entitat persistent DashboardEntity.
 *
 * Aquesta classe utilitza anotacions de Spring per ser detectada com a servei,
 * i registra logs mitjançant Lombok.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class DashboardServiceImpl extends BaseMutableResourceService<Dashboard, Long, DashboardEntity> implements DashboardService {

    private final ConsultaEstadisticaHelper consultaEstadisticaHelper;
    private final EstadisticaClientHelper estadisticaClientHelper;
    private final AtributsVisualsHelper atributsVisualsHelper;
    private final DashboardExportMapper dashboardExportMapper;
    private final DashboardClonerMapper dashboardClonerMapper;
    private final ObjectMapper objectMapper;
    private final DashboardHelper dashboardHelper;
    private final IndicadorExportHelper indicadorExportHelper;
    private final DashboardRepository dashboardRepository;
    private final DashboardTitolRepository dashboardTitolRepository;
    private final DashboardItemRepository dashboardItemRepository;
    private final DashboardFiltreRepository dashboardFiltreRepository;
    private final PlantillaRepository plantillaRepository;
    private final EstadisticaWidgetRepository estadisticaWidgetRepository;
    private final DashboardPreferitRepository dashboardPreferitRepository;
    private final DashboardStyleResolverHelper dashboardStyleResolverHelper;
    private final DashboardImportHelper dashboardImportHelper;
    private final AuthenticationHelper authenticationHelper;
    private final DashboardPermisosHelper dashboardPermisosHelper;
    private final DashboardItemTitolHelper dashboardItemTitolHelper;
    private final EstadisticaWidgetHelper estadisticaWidgetHelper;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldNameConstants
    public static class CloneAndAddWidgetParams implements Serializable {
        @NotNull private Long widgetId;
        @NotNull private Long entornId;
        private Integer posX;
        private Integer posY;
        private Integer width;
        private Integer height;
    }

    @PostConstruct
    public void init() {
        register(Dashboard.PERSP_PERMIS_NUM, new PermisPerspective());
        register(Dashboard.PERSP_PREFERIT_USUARI_ACTUAL, new PreferitUsuariActualPerspective());
        register(Dashboard.WIDGETS_REPORT, new InformeWidgets());
        register(Dashboard.DASHBOARD_EXPORT, new DashboardExportReportGenerator());
        register(Dashboard.DASHBOARD_IMPORT, new DashboardImportActionExecutor());
        register(Dashboard.CLONE_ACTION, (ActionExecutor<DashboardEntity, ?, ?>) new DashboardHelper.CloneDashboardAction(estadisticaClientHelper, dashboardRepository, dashboardTitolRepository, dashboardItemRepository, dashboardFiltreRepository, plantillaRepository, estadisticaWidgetRepository, dashboardClonerMapper, atributsVisualsHelper, dashboardPermisosHelper));
        register(Dashboard.CLONE_AND_ADD_WIDGET_ACTION, new DashboardHelper.CloneAndAddWidgetAction(estadisticaClientHelper, dashboardItemRepository, estadisticaWidgetRepository, dashboardClonerMapper, dashboardItemTitolHelper, atributsVisualsHelper, dashboardPermisosHelper));
        register(Dashboard.MARCAR_PREFERIT_ACTION, new MarcarPreferitActionExecutor());
    }

    @Override
    protected String additionalSpringFilter(
        String currentSpringFilter,
        String[] namedQueries, boolean isSingleResult) {
        boolean isWrite = namedQueries != null && Arrays.asList(namedQueries).contains("WRITE");
        return dashboardPermisosHelper.buildDashboardFilter(currentSpringFilter, isWrite);
    }

    @Override
    protected void completeResource(Dashboard resource) {
        dashboardHelper.completeResourceLogic(resource);
    }

    @Override
    protected void beforeCreateEntity(DashboardEntity entity, Dashboard resource, Map<String, AnswerRequiredException.AnswerValue> answers) {
        Long appId = resource.getAplicacio() != null ? resource.getAplicacio().getId() : resource.getAppId();
        Long entornId = resource.getEntorn() != null ? resource.getEntorn().getId() : resource.getEntornId();
        dashboardPermisosHelper.checkCanCreate(appId, entornId, I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.crear"));
    }

    @Override
    protected void beforeUpdateEntity(DashboardEntity entity, Dashboard resource, Map<String, AnswerRequiredException.AnswerValue> answers) throws ResourceNotUpdatedException {
        dashboardPermisosHelper.checkCanDesign(entity.getId(), entity.getAppId(), entity.getEntornId(), I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.modificar"));
        Long newAppId = resource.getAplicacio() != null ? resource.getAplicacio().getId() : (resource.getAppId() != null ? resource.getAppId() : entity.getAppId());
        Long newEntornId = resource.getEntorn() != null ? resource.getEntorn().getId() : (resource.getEntornId() != null ? resource.getEntornId() : entity.getEntornId());
        if (!Objects.equals(newAppId, entity.getAppId()) || !Objects.equals(newEntornId, entity.getEntornId())) {
            dashboardPermisosHelper.checkCanCreate(newAppId, newEntornId, I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.moure"));
        }
        dashboardHelper.beforeUpdateEntityLogic(entity, resource, answers);
    }

    @Override
    protected void beforeDelete(DashboardEntity entity, Map<String, AnswerRequiredException.AnswerValue> answers) {
        dashboardPermisosHelper.checkCanDeleteDashboard(entity.getAppId(), entity.getEntornId(), I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.eliminar"));
        // Força la càrrega (lazy loading) de la col·lecció d'items i dels proxies dels seus widgets
        // associats mentre l'entitat està activa a la sessió de persistència i abans que s'apliqui l'esborrat en
        // cascada (CascadeType.REMOVE). D'aquesta manera, a l'afterDelete es podrà accedir amb seguretat a
        // item.getWidget().getId() per determinar quins widgets queden orfes i han de ser eliminats.
        if (entity.getItems() != null) {
            entity.getItems().forEach(item -> {
                if (item.getWidget() != null) {
                    item.getWidget().getId();
                }
            });
        }
    }

    @Override
    protected void afterDelete(DashboardEntity entity, Map<String, AnswerRequiredException.AnswerValue> answers) {
        super.afterDelete(entity, answers);
        if (entity.getItems() != null && !entity.getItems().isEmpty()) {
            Set<Long> deletedItemIds = new HashSet<>();
            Set<Long> widgetIds = new LinkedHashSet<>();

            for (DashboardItemEntity item : entity.getItems()) {
                if (item.getId() != null) {
                    deletedItemIds.add(item.getId());
                    estadisticaWidgetHelper.clearDashboardWidgetCache(item.getId());
                }
                if (item.getWidget() != null && item.getWidget().getId() != null) {
                    widgetIds.add(item.getWidget().getId());
                }
            }

            for (Long widgetId : widgetIds) {
                List<DashboardItemEntity> remainingItems = dashboardItemRepository.findByWidgetId(widgetId);
                boolean usedElsewhere = remainingItems != null && remainingItems.stream()
                        .anyMatch(item -> (item.getDashboard() == null || !Objects.equals(item.getDashboard().getId(), entity.getId()))
                                && !deletedItemIds.contains(item.getId()));
                if (!usedElsewhere) {
                    log.debug("El widget {} només s'utilitzava al dashboard {}. Eliminant el widget definitivament.", widgetId, entity.getId());
                    estadisticaWidgetHelper.clearDashboardWidgetCacheByWidget(widgetId);
                    estadisticaWidgetRepository.findById(widgetId).ifPresent(widget -> {
                        estadisticaWidgetRepository.delete(widget);
                        estadisticaWidgetRepository.flush();
                    });
                } else {
                    log.debug("El widget {} encara s'utilitza a altres elements de dashboard. No s'elimina.", widgetId);
                }
            }
        }
    }

    @Override
    protected void afterConversion(DashboardEntity entity, Dashboard resource) {
        dashboardHelper.afterConversionLogic(entity, resource);
    }

    @Override
    protected String namedQueryToSpringFilter(String name) {
        if (Dashboard.NAMED_FILTER_PREFERIT_USUARI_ACTUAL.equals(name)) {
            return "exists(" + DashboardEntity.Fields.preferits + "." + DashboardPreferit.Fields.usuariCodi + ":'" + authenticationHelper.getCurrentUserName() + "')";
        }
        return null;
    }

    private DashboardEntity getDashboard(String code, DashboardEntity entity) {
        DashboardEntity dashboard = entityRepository.findById(entity.getId())
                .orElseThrow(() -> new ReportGenerationException(Dashboard.class, entity.getId(), code, "No existeix"));
        return dashboard;
    }

    // REPORT PER OBTENIR EMPLENAR I WIDGETS
    // ///////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////////
    public class InformeWidgets implements ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> {

        @Override
        public List<InformeWidgetItem> generateData(
                String code,
                DashboardEntity entity,
                InformeWidgetParams params) throws ReportGenerationException {

            DashboardEntity dashboard = getDashboard(code, entity);
            List<InformeWidgetItem> dashboardItems = new ArrayList<>();
            List<InformeWidgetItem> dashboartTitols = new ArrayList<>();
            if (dashboard.getItems() != null) {
                dashboardItems = dashboard.getItems().stream()
                        .map(item -> {
                            InformeWidgetItem informeItem = InformeWidgetItem.builder()
                                    .dashboardItemId(item.getId())
                                    .widgetId(item.getWidget().getId())
                                    .titol(item.getWidget() != null ? item.getWidget().getTitol() : null)
                                    .tipus(consultaEstadisticaHelper.determineWidgetType(item))
                                    .posX(item.getPosX())
                                    .posY(item.getPosY())
                                    .width(item.getWidth())
                                    .height(item.getHeight())
                                    .destacat(Boolean.TRUE.equals(item.getDestacat()))
                                    .loading(true)
                                    .build();
                            return informeItem;
                        })
                        .collect(Collectors.toList());
                log.debug("Dashboard {}: {} items", entity.getId(), dashboardItems.size());
            }
            if (dashboard.getTitols() != null) {
                boolean temaFosc = params != null && Boolean.TRUE.equals(params.getTemaFosc());
                dashboartTitols = dashboard.getTitols().stream()
                        .map(titol -> {
                            AtributsVisualsTitol atributsVisuals = resolveAtributsVisualsTitol(titol, dashboard, temaFosc);
                            InformeWidgetTitolItem informeTitol = InformeWidgetTitolItem.builder()
                                    .dashboardTitolId(titol.getId())
                                    .tipus(WidgetTipus.TITOL)
                                    .titol(titol.getTitol())
                                    .subtitol(titol.getSubtitol())
                                    .posX(titol.getPosX())
                                    .posY(titol.getPosY())
                                    .width(titol.getWidth())
                                    .height(titol.getHeight())
                                    .destacat(Boolean.TRUE.equals(titol.getDestacat()))
                                    .atributsVisuals(atributsVisuals)
                                    .build();
                            return informeTitol;
                        })
                        .collect(Collectors.toList());
                log.debug("Dashboard {}: {} titols", entity.getId(), dashboartTitols.size());
            }
            dashboardItems.addAll(dashboartTitols);
            return dashboardItems;
        }

        /** Resol els atributs visuals d'un títol aplicant primer els valors propis i després la plantilla. **/
        private AtributsVisualsTitol resolveAtributsVisualsTitol(
                DashboardTitolEntity titol,
                DashboardEntity dashboard,
                boolean temaFosc) {
            // Els camps propis del títol només sobreescriuen la plantilla si l'usuari ha activat
            // "personalitzat" explícitament; en cas contrari (encara que hi hagi valors residuals
            // guardats) s'ha d'aplicar sempre la plantilla amb prioritat (i el seu tema destacat).
            AtributsVisualsTitol atributsVisuals = Boolean.TRUE.equals(titol.getPersonalitzat())
                    ? AtributsVisualsTitol.builder()
                            .colorTitol(titol.getColorTitol())
                            .midaFontTitol(titol.getMidaFontTitol())
                            .colorSubtitol(titol.getColorSubtitol())
                            .midaFontSubtitol(titol.getMidaFontSubtitol())
                            .colorFons(titol.getColorFons())
                            .posicioSubtitol(titol.getPosicioSubtitol())
                            .separacioSubtitol(titol.getSeparacioSubtitol())
                            .mostrarVoraTop(titol.getMostrarVoraTop())
                            .colorVoraTop(titol.getColorVoraTop())
                            .ampleVoraTop(titol.getAmpleVoraTop())
                            .mostrarVoraRight(titol.getMostrarVoraRight())
                            .colorVoraRight(titol.getColorVoraRight())
                            .ampleVoraRight(titol.getAmpleVoraRight())
                            .mostrarVoraBottom(titol.getMostrarVoraBottom())
                            .colorVoraBottom(titol.getColorVoraBottom())
                            .ampleVoraBottom(titol.getAmpleVoraBottom())
                            .mostrarVoraLeft(titol.getMostrarVoraLeft())
                            .colorVoraLeft(titol.getColorVoraLeft())
                            .ampleVoraLeft(titol.getAmpleVoraLeft())
                            .build()
                    : AtributsVisualsTitol.builder().build();
            PlantillaEntity plantilla = titol.getPlantilla() != null
                    ? titol.getPlantilla()
                    : (dashboard != null ? dashboard.getPlantilla() : null);
            if (plantilla != null) {
                boolean destacat = Boolean.TRUE.equals(titol.getDestacat());
                PaletteGroupType groupType = temaFosc
                        ? (destacat ? PaletteGroupType.DARK_HIGHLIGHTED : PaletteGroupType.DARK)
                        : (destacat ? PaletteGroupType.LIGHT_HIGHLIGHTED : PaletteGroupType.LIGHT);
                dashboardStyleResolverHelper.applyTemplateDefaults(atributsVisuals, plantilla, groupType, titleStyleScope(titol.getTipusTitol()));
            }
            return atributsVisuals;
        }

        private WidgetStyleScope titleStyleScope(DashboardTitolTipus tipusTitol) {
            if (DashboardTitolTipus.TIPUS_2.equals(tipusTitol)) {
                return WidgetStyleScope.TITOL_2;
            }
            if (DashboardTitolTipus.TIPUS_3.equals(tipusTitol)) {
                return WidgetStyleScope.TITOL_3;
            }
            return WidgetStyleScope.TITOL_1;
        }

        @Override
        public void onChange(Serializable id, InformeWidgetParams previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, InformeWidgetParams target) {
        }
    }

    public class PermisPerspective implements PerspectiveApplicator<DashboardEntity, Dashboard> {
        @Override
        public void applySingle(String code, DashboardEntity entity, Dashboard resource) throws PerspectiveApplicationException {
            resource.setNumPermisos(dashboardPermisosHelper.countSidsWithPermission(ResourceType.DASHBOARD, entity.getId()));
        }
    }

    /** Perspectiva per indicar si el dashboard actual és preferit per l'usuari en sessió. */
    public class PreferitUsuariActualPerspective implements PerspectiveApplicator<DashboardEntity, Dashboard> {
        @Override
        public void applySingle(String code, DashboardEntity entity, Dashboard resource) throws PerspectiveApplicationException {
            logicaEsPreferit(entity, resource, authenticationHelper.getCurrentUserName());
        }

        @Override
        public boolean applyMultiple(String code, List<DashboardEntity> entities, List<Dashboard> resources) throws PerspectiveApplicationException {
            String usuariCodi = authenticationHelper.getCurrentUserName();
            for (int i= 0; i < entities.size(); i++) {
                logicaEsPreferit(entities.get(i), resources.get(i), usuariCodi);
            }
            return true;
        }

        private void logicaEsPreferit(DashboardEntity entity, Dashboard resource, String usuariCodi) {
            resource.setEsPreferit(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId(usuariCodi, entity.getId()));
        }
    }

    /**
     * Generador d'informes per exportar dashboards en format JSON.
     */
    public class DashboardExportReportGenerator implements ReportGenerator<DashboardEntity, Serializable, DashboardExport> {
        @Override
        public List<DashboardExport> generateData(String code, DashboardEntity entity, Serializable params) throws ReportGenerationException {
            List<DashboardExport> result = new ArrayList<>();

            // Si s'ha especificat una entitat, només exportem aquesta
            if (entity != null) {
                DashboardExport dashboard = dashboardExportMapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);
                dashboard.setIndicadors(indicadorExportHelper.collectIndicadorExports(entity));
                result.add(dashboard);
            } else {
                // Si no s'ha especificat una entitat, exportem tots els dashboards accessibles segons permisos
                List<DashboardEntity> entities = entityRepository.findAll(toFindProcessedSpecification(null, null, null));
                List<DashboardExport> dashboards = dashboardExportMapper.toDashboardExport(entities, estadisticaClientHelper, atributsVisualsHelper);
                if (dashboards != null) {
                    for (int i = 0; i < entities.size(); i++) {
                        dashboards.get(i).setIndicadors(indicadorExportHelper.collectIndicadorExports(entities.get(i)));
                    }
                    result.addAll(dashboards);
                }
            }

            return result;
        }

        @Override
        public DownloadableFile generateFile(String code, List<?> data, ReportFileType fileType, OutputStream out) {
            try {
                // Utilitzem un ByteArrayOutputStream per capturar el contingut
                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                objectMapper.writerWithDefaultPrettyPrinter().writeValue(baos, data);

                // Escrivim el contingut a l'OutputStream original
                byte[] content = baos.toByteArray();
                out.write(content);

                // Genera nom del fitxer
                String exportFileName = "dashboards.json";
                try {
                    if (data != null && data.size() == 1 && data.get(0) instanceof DashboardExport) {
                        String titol = ((DashboardExport) data.get(0)).getTitol();
                        if (titol != null && !titol.trim().isEmpty()) {
                            exportFileName = sanitizeFilename(titol.trim()) + ".json";
                        }
                    }
                } catch (Exception ex) {
                    log.error("Error generant el nom del fitxer d'exportació de Dashboards", ex);
                }

                return new DownloadableFile(exportFileName, "application/json", content);
            } catch (IOException e) {
                log.error("Error generating JSON file", e);
                return null;
            }
        }

        private String sanitizeFilename(String filename) {
            if (filename == null) {
                return "dashboard";
            }
            // 1. Normalitzem caràcters amb accents / diacrítics (ex: 'é' -> 'e', 'ç' -> 'c')
            String normalized = java.text.Normalizer.normalize(filename, java.text.Normalizer.Form.NFD);
            String withoutDiacritics = normalized.replaceAll("\\p{M}", "");

            // 2. Reemplacem caràcters especials / no permesos en noms de fitxers o capçaleres HTTP per '_'
            //    Permetem lletres, dígits, espais, guions, subratllats, punts i parèntesis
            String sanitized = withoutDiacritics.replaceAll("[^a-zA-Z0-9 _().-]", "_");

            // 3. Col·lapsem múltiples subratllats i espais consecutius
            sanitized = sanitized.replaceAll("_{2,}", "_").replaceAll(" {2,}", " ");

            // 4. Eliminem espais o caràcters especials dels extrems
            sanitized = sanitized.replaceAll("^[._\\-\\s]+|[._\\-\\s]+$", "").trim();

            return sanitized.isEmpty() ? "dashboard" : sanitized;
        }

        @Override
        public void onChange(Serializable id, Serializable previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, Serializable target) {
            // No es necessari implementar aquest mètode
        }
    }

    /**
     * Paràmetres per a la importació de dashboards.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldNameConstants
    public static class DashboardImportParams implements Serializable {
        @NotNull @ResourceField(onChangeActive = true)
        private FileReference file;
        @ResourceField(onChangeActive = true)
        private ResourceReference<EntornResource, Long> entornDesti;
        @Valid
        private List<Conflict> conflicts;

        private String nouNom;
        private OverwriteEnum overwrite;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldNameConstants
    @ValidConflict
    public static class Conflict implements Serializable {
        @NotNull private String titol;
        @NotNull private OverwriteEnum overwrite = OverwriteEnum.EMPRAR_EXISTENT;
        private String nouNom;
        private String suggerenciaNouNom;
        @NotNull private String tipo;

        private Long appId;
        private Long entornAppId;
        private String codi;

        private boolean bloquejant = false;
        private String missatgeError;

        public Conflict(String titol, String tipo) {
            this.titol = titol;
            this.tipo = tipo;
        }

        public Conflict(String titol, Long appId, String tipo) {
            this.titol = titol;
            this.appId = appId;
            this.tipo = tipo;
        }
    }

    /**
     * Classe que encapsula una llista de dashboards per a la importació/exportació.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardImportResult implements Serializable {
        private List<Dashboard> dashboards;
    }

    /**
     * ActionExecutor per a la importació de dashboards des d'un fitxer JSON.
     * Aquesta classe permet importar dashboards i els seus elements relacionats.
     */
    public class DashboardImportActionExecutor implements ActionExecutor<DashboardEntity, DashboardImportParams, DashboardImportResult> {

        private List<DashboardExport> parseDashboardsJson(String jsonString) throws IOException {
            if (jsonString == null || jsonString.trim().isEmpty()) {
                return Collections.emptyList();
            }
            String trimmed = jsonString.trim();
            if (trimmed.startsWith("[")) {
                return objectMapper.readValue(trimmed,
                        objectMapper.getTypeFactory().constructCollectionType(List.class, DashboardExport.class));
            } else if (trimmed.startsWith("{")) {
                DashboardExport single = objectMapper.readValue(trimmed, DashboardExport.class);
                return single != null ? Collections.singletonList(single) : Collections.emptyList();
            }
            throw new IllegalArgumentException("Format JSON no reconegut");
        }

        private String resolveTargetEntornCodi(ResourceReference<EntornResource, Long> entornDesti) {
            if (entornDesti == null || entornDesti.getId() == null) {
                return null;
            }
            var entorn = estadisticaClientHelper.entornById(entornDesti.getId());
            if (entorn == null || entorn.getCodi() == null || entorn.getCodi().isBlank()) {
                throw new IllegalArgumentException(
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.error.entornDestiNoTrobat"));
            }
            return entorn.getCodi();
        }

        @Override
        public DashboardImportResult exec(String code, DashboardEntity entity, DashboardImportParams params) {
            try {
                dashboardPermisosHelper.checkHasCreationPermission(
                        I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.importarSenseCreacio"));

                String jsonString = new String(params.getFile().getContent(), StandardCharsets.UTF_8);
                List<DashboardExport> dashboards = parseDashboardsJson(jsonString);

                String targetEntornCodi = resolveTargetEntornCodi(params.getEntornDesti());
                if (targetEntornCodi != null) {
                    dashboardImportHelper.applyEntornOverride(dashboards, targetEntornCodi);
                }

                dashboardImportHelper.validateDashboardExport(dashboards);

                for (DashboardExport exp : dashboards) {
                    Long appId = null;
                    if (exp.getAppCodi() != null) {
                        var app = estadisticaClientHelper.appFindByCodi(exp.getAppCodi());
                        if (app != null) {
                            appId = app.getId();
                        }
                    }
                    Long entornId = null;
                    if (exp.getEntornCodi() != null) {
                        var entorn = estadisticaClientHelper.entornByCodi(exp.getEntornCodi());
                        if (entorn != null) {
                            entornId = entorn.getId();
                        }
                    }
                    dashboardPermisosHelper.checkCanCreate(appId, entornId,
                            I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.importar"));
                }

                List<Conflict> conflicts = params.getConflicts() != null ? params.getConflicts() : Collections.emptyList();
                if (conflicts.stream().anyMatch(Conflict::isBloquejant)) {
                    throw new ActionExecutionException(
                            Dashboard.class,
                            null,
                            code,
                            I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.error.conflictesBloquejants"));
                }
                List<DashboardEntity> importedEntities = dashboardImportHelper.importDashboardFromExport(dashboards, conflicts);
                List<Dashboard> importedDashboards = (importedEntities != null && resourceEntityMappingHelper != null)
                        ? importedEntities.stream().filter(Objects::nonNull).map(DashboardServiceImpl.this::entityToResource).collect(Collectors.toList())
                        : Collections.emptyList();
                return new DashboardImportResult(importedDashboards);
            } catch (AccessDeniedException | ActionExecutionException e) {
                throw e;
            } catch (IllegalArgumentException e) {
                log.warn("Validation error importing dashboards from JSON: {}", e.getMessage());
                throw new ActionExecutionException(
                        Dashboard.class,
                        null,
                        code,
                        e.getMessage());
            } catch (Exception e) {
                log.error("Error importing dashboards from JSON", e);
                throw new ActionExecutionException(
                        Dashboard.class,
                        null,
                        code,
                        e.getMessage());
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public void onChange(Serializable id, DashboardImportParams previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, DashboardImportParams target) {
            boolean isFileChange = DashboardImportParams.Fields.file.equals(fieldName);
            boolean isEntornDestiChange = DashboardImportParams.Fields.entornDesti.equals(fieldName);
            if (isFileChange || isEntornDestiChange) {
                dashboardPermisosHelper.checkHasCreationPermission(
                        I18nUtil.getInstance().getI18nMessage("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.permisos.importarSenseCreacio"));

                FileReference file = isFileChange
                        ? (FileReference) fieldValue
                        : (previous != null ? previous.getFile() : null);
                ResourceReference<EntornResource, Long> entornDesti = isEntornDestiChange
                        ? (ResourceReference<EntornResource, Long>) fieldValue
                        : (previous != null ? previous.getEntornDesti() : null);

                if (file == null || file.getContent() == null) {
                    if (isFileChange) {
                        target.setConflicts(new ArrayList<>());
                    }
                    return;
                }
                try {
                    String jsonString = new String(file.getContent(), StandardCharsets.UTF_8);
                    List<DashboardExport> dashboards = parseDashboardsJson(jsonString);

                    List<Conflict> dashboardConflicts = new ArrayList<>();
                    if (dashboards != null && !dashboards.isEmpty()) {
                        if (entornDesti != null && entornDesti.getId() != null) {
                            var entorn = estadisticaClientHelper.entornById(entornDesti.getId());
                            if (entorn == null || entorn.getCodi() == null || entorn.getCodi().isBlank()) {
                                Conflict blocking = new Conflict(String.valueOf(entornDesti.getId()), "EntornExport");
                                blocking.setCodi(String.valueOf(entornDesti.getId()));
                                blocking.setBloquejant(true);
                                blocking.setMissatgeError(I18nUtil.getInstance().getI18nMessage(
                                        "es.caib.comanda.estadistica.logic.service.DashboardServiceImpl.error.entornDestiNoTrobat"));
                                dashboardConflicts.add(blocking);
                                target.setConflicts(dashboardConflicts);
                                return;
                            }
                            dashboardImportHelper.applyEntornOverride(dashboards, entorn.getCodi());
                        }
                        dashboardImportHelper.checkDashboardConflicts(dashboards, dashboardConflicts);
                    }

                    // Preservar les eleccions prèvies de l'usuari (overwrite, nouNom) si n'hi havia
                    if (previous != null && previous.getConflicts() != null && !previous.getConflicts().isEmpty()) {
                        for (Conflict newC : dashboardConflicts) {
                            if (!newC.isBloquejant()) {
                                previous.getConflicts().stream()
                                        .filter(prevC -> !prevC.isBloquejant()
                                                && Objects.equals(newC.getTipo(), prevC.getTipo())
                                                && (newC.getCodi() != null && prevC.getCodi() != null
                                                        ? Objects.equals(newC.getCodi(), prevC.getCodi())
                                                        : Objects.equals(newC.getTitol(), prevC.getTitol()))
                                                && Objects.equals(newC.getEntornAppId(), prevC.getEntornAppId())
                                                && Objects.equals(newC.getAppId(), prevC.getAppId()))
                                        .findFirst()
                                        .ifPresent(prevC -> {
                                            if (prevC.getOverwrite() != null) {
                                                newC.setOverwrite(prevC.getOverwrite());
                                            }
                                            if (prevC.getNouNom() != null) {
                                                newC.setNouNom(prevC.getNouNom());
                                            }
                                        });
                            }
                        }
                    }

                    target.setConflicts(dashboardConflicts);
                } catch (Exception e) {
                    log.warn("Error parsing JSON content in onChange", e);
                    target.setConflicts(new ArrayList<>());
                }
            }
        }
    }

    public class MarcarPreferitActionExecutor implements ActionExecutor<DashboardEntity, MarcarPreferitParams, Boolean> {
        @Override
        public Boolean exec(String code, DashboardEntity entity, MarcarPreferitParams params) throws ActionExecutionException {
            String usuariCodi = authenticationHelper.getCurrentUserName();
            Long dashboardId = entity.getId();
            boolean actualmentEsPreferit = dashboardPreferitRepository.existsByUsuariCodiAndDashboardId(usuariCodi, dashboardId);
            if (params.isMarcar() && !actualmentEsPreferit) {
                DashboardPreferitEntity nouPreferit = new DashboardPreferitEntity();
                nouPreferit.setUsuariCodi(usuariCodi);
                nouPreferit.setDashboard(entity);
                dashboardPreferitRepository.save(nouPreferit);
                return true;
            } else if (!params.isMarcar() && actualmentEsPreferit) {
                dashboardPreferitRepository.deleteByUsuariCodiAndDashboardId(usuariCodi, dashboardId);
                return false;
            }
            return params.isMarcar();
        }

        @Override
        public void onChange(Serializable id, MarcarPreferitParams previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, MarcarPreferitParams target) {
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @FieldNameConstants
    public static class MarcarPreferitParams implements Serializable {
        private boolean marcar = true;
    }
}
