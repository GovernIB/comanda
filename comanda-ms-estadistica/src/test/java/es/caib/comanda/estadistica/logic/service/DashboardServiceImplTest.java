package es.caib.comanda.estadistica.logic.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import es.caib.comanda.base.config.BaseConfig;
import es.caib.comanda.client.AclServiceClient;
import es.caib.comanda.client.model.App;
import es.caib.comanda.client.model.Entorn;
import es.caib.comanda.client.model.acl.ResourceType;
import es.caib.comanda.estadistica.logic.helper.AtributsVisualsHelper;
import es.caib.comanda.estadistica.logic.helper.ConsultaEstadisticaHelper;
import es.caib.comanda.estadistica.logic.helper.DashboardHelper;
import es.caib.comanda.estadistica.logic.helper.DashboardImportHelper;
import es.caib.comanda.estadistica.logic.helper.DashboardStyleResolverHelper;
import es.caib.comanda.estadistica.logic.helper.EstadisticaClientHelper;
import es.caib.comanda.estadistica.logic.helper.IndicadorExportHelper;
import es.caib.comanda.estadistica.logic.helper.SpringFilterHelper;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsTitol;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetParams;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetTitolItem;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OverwriteEnum;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.Dashboard;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardTitolTipus;
import es.caib.comanda.estadistica.logic.intf.model.dashboard.PosicioSubtitol;
import es.caib.comanda.estadistica.logic.intf.model.export.DashboardExport;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteGroupType;
import es.caib.comanda.estadistica.logic.intf.model.paleta.WidgetStyleScope;
import es.caib.comanda.estadistica.logic.intf.model.widget.EntornResource;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.logic.mapper.DashboardClonerMapper;
import es.caib.comanda.estadistica.logic.mapper.DashboardExportMapper;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardPreferitEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardTitolEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaEntity;
import es.caib.comanda.estadistica.logic.helper.EstadisticaWidgetHelper;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.DashboardItemRepository;
import es.caib.comanda.estadistica.persist.repository.DashboardPreferitRepository;
import es.caib.comanda.estadistica.persist.repository.DashboardRepository;
import es.caib.comanda.estadistica.persist.repository.DashboardTitolRepository;
import es.caib.comanda.estadistica.persist.repository.EstadisticaWidgetRepository;
import es.caib.comanda.ms.logic.helper.AuthenticationHelper;
import es.caib.comanda.ms.logic.helper.HttpAuthorizationHeaderHelper;
import es.caib.comanda.ms.logic.intf.exception.ActionExecutionException;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.intf.exception.ReportGenerationException;
import es.caib.comanda.ms.logic.intf.model.DownloadableFile;
import es.caib.comanda.ms.logic.intf.model.FileReference;
import es.caib.comanda.ms.logic.intf.model.ReportFileType;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import es.caib.comanda.ms.logic.service.BaseReadonlyResourceService.ReportGenerator;
import org.springframework.context.ApplicationContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import es.caib.comanda.client.model.App;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests per a DashboardServiceImpl")
class DashboardServiceImplTest {

    @Mock private DashboardRepository dashboardRepository;
    @Mock private DashboardItemRepository dashboardItemRepository;
    @Mock private DashboardTitolRepository dashboardTitolRepository;
    @Mock private DashboardPreferitRepository dashboardPreferitRepository;
    @Mock private EstadisticaClientHelper estadisticaClientHelper;
    @Mock private AtributsVisualsHelper atributsVisualsHelper;
    @Mock private DashboardExportMapper dashboardExportMapper;
    @Mock private DashboardClonerMapper dashboardClonerMapper;
    @Mock private ConsultaEstadisticaHelper consultaEstadisticaHelper;
    @Mock private DashboardHelper dashboardHelper;
    @Mock private ObjectMapper objectMapper;
    @Mock private DashboardStyleResolverHelper dashboardStyleResolverHelper;
    @Mock private DashboardImportHelper dashboardImportHelper;
    @Mock private IndicadorExportHelper indicadorExportHelper;
    @Mock private AuthenticationHelper authenticationHelper;
    @Mock private HttpAuthorizationHeaderHelper httpAuthorizationHeaderHelper;
    @Mock private AclServiceClient aclServiceClient;
    @Mock private es.caib.comanda.estadistica.logic.helper.DashboardPermisosHelper dashboardPermisosHelper;
    @Mock private ApplicationContext applicationContext;
    @Mock private I18nUtil i18nUtil;
    @Mock private es.caib.comanda.ms.logic.helper.ResourceEntityMappingHelper resourceEntityMappingHelper;
    @Mock private EstadisticaWidgetRepository estadisticaWidgetRepository;
    @Mock private EstadisticaWidgetHelper estadisticaWidgetHelper;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(I18nUtil.class, "applicationContext", applicationContext);
        lenient().when(applicationContext.getBean(I18nUtil.class)).thenReturn(i18nUtil);
        lenient().when(i18nUtil.getI18nMessage(anyString())).thenAnswer(i -> i.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(anyString(), any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(anyString(), any(Object[].class))).thenAnswer(i -> i.getArgument(0));

        dashboardPermisosHelper = org.mockito.Mockito.spy(new es.caib.comanda.estadistica.logic.helper.DashboardPermisosHelper(
            authenticationHelper,
            httpAuthorizationHeaderHelper,
            aclServiceClient,
            dashboardRepository,
            estadisticaClientHelper,
            null,
            null
        ));
        ReflectionTestUtils.setField(dashboardService, "dashboardPermisosHelper", dashboardPermisosHelper);
        ReflectionTestUtils.setField(dashboardService, "entityRepository", dashboardRepository);
        ReflectionTestUtils.setField(dashboardService, "resourceEntityMappingHelper", resourceEntityMappingHelper);
        dashboardService.init();
        lenient().when(httpAuthorizationHeaderHelper.getAuthorizationHeader()).thenReturn("Bearer token");
        lenient().when(authenticationHelper.getCurrentUserName()).thenReturn("testUser");
        lenient().when(authenticationHelper.getCurrentUserRealmRoles()).thenReturn(new String[]{"ROLE_USER"});
        lenient().when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
    }

    /**
     * Mockeja la càrrega del dashboard des del repository.
     * IMPORTANT: getDashboard() carrega l'entitat del repository, no la que passem.
     */
    private void mockDashboardEntity(DashboardEntity entity) {
        when(dashboardRepository.findById(entity.getId())).thenReturn(Optional.of(entity));
    }

    @SuppressWarnings("unchecked")
    private ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> createInformeWidgets() throws Exception {
        Class<?> reportClass = Class.forName("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl$InformeWidgets");
        java.lang.reflect.Constructor<?> constructor = reportClass.getDeclaredConstructor(DashboardServiceImpl.class);
        constructor.setAccessible(true);
        return (ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem>) constructor.newInstance(dashboardService);
    }

    @SuppressWarnings("unchecked")
    private ReportGenerator<DashboardEntity, Serializable, DashboardExport> createDashboardExportReportGenerator() throws Exception {
        Class<?> reportClass = Class.forName("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl$DashboardExportReportGenerator");
        java.lang.reflect.Constructor<?> constructor = reportClass.getDeclaredConstructor(DashboardServiceImpl.class);
        constructor.setAccessible(true);
        return (ReportGenerator<DashboardEntity, Serializable, DashboardExport>) constructor.newInstance(dashboardService);
    }

    private DashboardServiceImpl.DashboardImportActionExecutor createDashboardImportActionExecutor() throws Exception {
        Class<?> executorClass = Class.forName("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl$DashboardImportActionExecutor");
        java.lang.reflect.Constructor<?> constructor = executorClass.getDeclaredConstructor(DashboardServiceImpl.class);
        constructor.setAccessible(true);
        return (DashboardServiceImpl.DashboardImportActionExecutor) constructor.newInstance(dashboardService);
    }

    @SuppressWarnings("unchecked")
    private DashboardServiceImpl.PreferitUsuariActualPerspective createPreferitUsuariActualPerspective() throws Exception {
        Class<?> perspectiveClass = Class.forName("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl$PreferitUsuariActualPerspective");
        java.lang.reflect.Constructor<?> constructor = perspectiveClass.getDeclaredConstructor(DashboardServiceImpl.class);
        constructor.setAccessible(true);
        return (DashboardServiceImpl.PreferitUsuariActualPerspective) constructor.newInstance(dashboardService);
    }

    @SuppressWarnings("unchecked")
    private DashboardServiceImpl.MarcarPreferitActionExecutor createMarcarPreferitActionExecutor() throws Exception {
        Class<?> executorClass = Class.forName("es.caib.comanda.estadistica.logic.service.DashboardServiceImpl$MarcarPreferitActionExecutor");
        java.lang.reflect.Constructor<?> constructor = executorClass.getDeclaredConstructor(DashboardServiceImpl.class);
        constructor.setAccessible(true);
        return (DashboardServiceImpl.MarcarPreferitActionExecutor) constructor.newInstance(dashboardService);
    }

    // ==========================================
    // Tests existents
    // ==========================================

    @Test
    @DisplayName("completeResource delega a dashboardHelper")
    void completeResource_delegaAHelper() {
        Dashboard dashboard = new Dashboard();
        ReflectionTestUtils.invokeMethod(dashboardService, "completeResource", dashboard);
        verify(dashboardHelper).completeResourceLogic(dashboard);
    }

    @Test
    @DisplayName("afterConversion delega a dashboardHelper")
    void afterConversion_delegaAHelper() {
        DashboardEntity entity = new DashboardEntity();
        Dashboard resource = new Dashboard();
        ReflectionTestUtils.invokeMethod(dashboardService, "afterConversion", entity, resource);
        verify(dashboardHelper).afterConversionLogic(entity, resource);
    }

    @Test
    @DisplayName("InformeWidgets: retorna llista buida quan dashboard no té items ni títols")
    void informeWidgets_quanDashboardBuit_retornaLlistaBuida() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("InformeWidgets: llança excepció quan dashboard no existeix")
    void informeWidgets_quanDashboardNoExisteix_llancaExcepcio() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(999L);
        when(dashboardRepository.findById(999L)).thenReturn(Optional.empty());

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();

        assertThatThrownBy(() -> reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null))
                .isInstanceOf(ReportGenerationException.class);
    }

    @Test
    @DisplayName("InformeWidgets: retorna items amb loading=true i determina el tipus de widget")
    void informeWidgets_ambItems_retornaItemsAmbLoadingTrue() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        EstadisticaWidgetEntity widget = Mockito.mock(EstadisticaWidgetEntity.class, CALLS_REAL_METHODS);
        widget.setId(100L);
        widget.setTitol("Widget Test");

        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(10L);
        item.setPosX(0);
        item.setPosY(0);
        item.setWidth(6);
        item.setHeight(4);
        item.setWidget(widget);
        entity.setItems(List.of(item));

        mockDashboardEntity(entity);
        when(consultaEstadisticaHelper.determineWidgetType(item)).thenReturn(WidgetTipus.SIMPLE);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        assertThat(result).hasSize(1);
        InformeWidgetItem informeItem = result.get(0);
        assertThat(informeItem.getDashboardItemId()).isEqualTo(10L);
        assertThat(informeItem.getWidgetId()).isEqualTo(100L);
        assertThat(informeItem.getTitol()).isEqualTo("Widget Test");
        assertThat(informeItem.getTipus()).isEqualTo(WidgetTipus.SIMPLE);
        assertThat(informeItem.isLoading()).isTrue();
        verify(consultaEstadisticaHelper).determineWidgetType(item);
    }

    @Test
    @DisplayName("InformeWidgets: títol sense plantilla no crida applyTemplateDefaults")
    void informeWidgets_titolSensePlantilla_noAplicaPlantilla() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol sense plantilla");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isInstanceOf(InformeWidgetTitolItem.class);
        verify(dashboardStyleResolverHelper, never()).applyTemplateDefaults(any(), any(), any(), any());
    }

    @Test
    @DisplayName("InformeWidgets: sense personalitzat, s'ignoren els camps propis del títol (encara que hi hagi valors residuals)")
    void informeWidgets_titolSensePersonalitzat_ignoraElsCampsPropis() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol amb residus");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setColorTitol("#AAAAAA");
        titol.setColorFons("#BBBBBB");
        titol.setPersonalitzat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        InformeWidgetTitolItem item = (InformeWidgetTitolItem) result.get(0);
        assertThat(item.getAtributsVisuals().getColorTitol()).isNull();
        assertThat(item.getAtributsVisuals().getColorFons()).isNull();
    }

    @Test
    @DisplayName("InformeWidgets: amb personalitzat, s'apliquen els camps propis del títol")
    void informeWidgets_titolAmbPersonalitzat_aplicaElsCampsPropis() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol personalitzat");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setColorTitol("#AAAAAA");
        titol.setPersonalitzat(true);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        InformeWidgetTitolItem item = (InformeWidgetTitolItem) result.get(0);
        assertThat(item.getAtributsVisuals().getColorTitol()).isEqualTo("#AAAAAA");
    }

    @Test
    @DisplayName("InformeWidgets: amb personalitzat, s'apliquen la posició/separació del subtítol i les 4 vores independents")
    void informeWidgets_titolAmbPersonalitzat_aplicaPosicioSubtitolISeparacioIVoresPerCostat() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol personalitzat");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setPersonalitzat(true);
        titol.setPosicioSubtitol(PosicioSubtitol.COSTAT);
        titol.setSeparacioSubtitol(12);
        titol.setMostrarVoraTop(true);
        titol.setColorVoraTop("#111111");
        titol.setAmpleVoraTop(2);
        titol.setMostrarVoraRight(true);
        titol.setColorVoraRight("#222222");
        titol.setAmpleVoraRight(3);
        titol.setMostrarVoraBottom(false);
        titol.setColorVoraBottom("#333333");
        titol.setAmpleVoraBottom(4);
        titol.setMostrarVoraLeft(true);
        titol.setColorVoraLeft("#444444");
        titol.setAmpleVoraLeft(5);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        InformeWidgetTitolItem item = (InformeWidgetTitolItem) result.get(0);
        AtributsVisualsTitol atributsVisuals = item.getAtributsVisuals();
        assertThat(atributsVisuals.getPosicioSubtitol()).isEqualTo(PosicioSubtitol.COSTAT);
        assertThat(atributsVisuals.getSeparacioSubtitol()).isEqualTo(12);
        assertThat(atributsVisuals.getMostrarVoraTop()).isTrue();
        assertThat(atributsVisuals.getColorVoraTop()).isEqualTo("#111111");
        assertThat(atributsVisuals.getAmpleVoraTop()).isEqualTo(2);
        assertThat(atributsVisuals.getMostrarVoraRight()).isTrue();
        assertThat(atributsVisuals.getColorVoraRight()).isEqualTo("#222222");
        assertThat(atributsVisuals.getAmpleVoraRight()).isEqualTo(3);
        assertThat(atributsVisuals.getMostrarVoraBottom()).isFalse();
        assertThat(atributsVisuals.getColorVoraBottom()).isEqualTo("#333333");
        assertThat(atributsVisuals.getAmpleVoraBottom()).isEqualTo(4);
        assertThat(atributsVisuals.getMostrarVoraLeft()).isTrue();
        assertThat(atributsVisuals.getColorVoraLeft()).isEqualTo("#444444");
        assertThat(atributsVisuals.getAmpleVoraLeft()).isEqualTo(5);
    }

    @Test
    @DisplayName("InformeWidgets: títol amb tema clar aplica PaletteGroupType.LIGHT")
    void informeWidgets_titolAmbTemaClar_aplicaLightPalette() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol clar");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setDestacat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(false);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                groupTypeCaptor.capture(),
                eq(WidgetStyleScope.TITOL_1)
        );
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.LIGHT);
    }

    @Test
    @DisplayName("InformeWidgets: títol amb tema fosc aplica PaletteGroupType.DARK")
    void informeWidgets_titolAmbTemaFosc_aplicaDarkPalette() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol fosc");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setDestacat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(true);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                groupTypeCaptor.capture(),
                eq(WidgetStyleScope.TITOL_1)
        );
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.DARK);
    }

    @Test
    @DisplayName("InformeWidgets: títol destacat amb tema fosc aplica DARK_HIGHLIGHTED")
    void informeWidgets_titolDestacatFosc_aplicaDarkHighlighted() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol destacat fosc");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setDestacat(true);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(true);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                groupTypeCaptor.capture(),
                eq(WidgetStyleScope.TITOL_1)
        );
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.DARK_HIGHLIGHTED);
    }

    @Test
    @DisplayName("InformeWidgets: títol destacat amb tema clar aplica LIGHT_HIGHLIGHTED")
    void informeWidgets_titolDestacatClar_aplicaLightHighlighted() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol destacat clar");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setDestacat(true);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(false);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                groupTypeCaptor.capture(),
                eq(WidgetStyleScope.TITOL_1)
        );
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.LIGHT_HIGHLIGHTED);
    }

    @Test
    @DisplayName("InformeWidgets: títol TIPUS_2 aplica WidgetStyleScope.TITOL_2")
    void informeWidgets_titolTipus2_aplicaScopeCorrecte() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol Tipus 2");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_2);
        titol.setDestacat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(false);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                any(PaletteGroupType.class),
                eq(WidgetStyleScope.TITOL_2)
        );
    }

    @Test
    @DisplayName("InformeWidgets: títol TIPUS_3 aplica WidgetStyleScope.TITOL_3")
    void informeWidgets_titolTipus3_aplicaScopeCorrecte() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol Tipus 3");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_3);
        titol.setDestacat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(false);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                any(PaletteGroupType.class),
                eq(WidgetStyleScope.TITOL_3)
        );
    }

    @Test
    @DisplayName("InformeWidgets: plantilla del títol prioritza sobre la del dashboard")
    void informeWidgets_plantillaTitolPrioritzaSobreDashboard() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantillaDashboard = new PlantillaEntity();
        plantillaDashboard.setId(1L);
        entity.setPlantilla(plantillaDashboard);

        PlantillaEntity plantillaTitol = new PlantillaEntity();
        plantillaTitol.setId(2L);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol amb plantilla pròpia");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setPlantilla(plantillaTitol);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        InformeWidgetParams params = new InformeWidgetParams();
        params.setTemaFosc(false);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, params);

        ArgumentCaptor<PlantillaEntity> plantillaCaptor = ArgumentCaptor.forClass(PlantillaEntity.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                plantillaCaptor.capture(),
                any(PaletteGroupType.class),
                any(WidgetStyleScope.class)
        );
        assertThat(plantillaCaptor.getValue()).isSameAs(plantillaTitol);
    }

    @Test
    @DisplayName("InformeWidgets: params null es tracta com tema clar")
    void informeWidgets_paramsNull_esTemaClar() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        PlantillaEntity plantilla = new PlantillaEntity();
        entity.setPlantilla(plantilla);

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol");
        titol.setPosX(0);
        titol.setPosY(0);
        titol.setWidth(12);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        titol.setDestacat(false);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        ArgumentCaptor<PaletteGroupType> groupTypeCaptor = ArgumentCaptor.forClass(PaletteGroupType.class);
        verify(dashboardStyleResolverHelper).applyTemplateDefaults(
                any(AtributsVisualsTitol.class),
                eq(plantilla),
                groupTypeCaptor.capture(),
                any(WidgetStyleScope.class)
        );
        assertThat(groupTypeCaptor.getValue()).isEqualTo(PaletteGroupType.LIGHT);
    }

    @Test
    @DisplayName("InformeWidgets: retorna items i títols combinats")
    void informeWidgets_ambItemsITitols_retornaCombinats() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);

        EstadisticaWidgetEntity widget = Mockito.mock(EstadisticaWidgetEntity.class, CALLS_REAL_METHODS);
        widget.setId(100L);
        widget.setTitol("Widget");

        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(10L);
        item.setPosX(0);
        item.setPosY(0);
        item.setWidth(6);
        item.setHeight(4);
        item.setWidget(widget);
        entity.setItems(List.of(item));

        DashboardTitolEntity titol = new DashboardTitolEntity();
        titol.setId(20L);
        titol.setTitol("Títol");
        titol.setPosX(6);
        titol.setPosY(0);
        titol.setWidth(6);
        titol.setHeight(1);
        titol.setTipusTitol(DashboardTitolTipus.TIPUS_1);
        entity.setTitols(List.of(titol));

        mockDashboardEntity(entity);
        when(consultaEstadisticaHelper.determineWidgetType(item)).thenReturn(WidgetTipus.SIMPLE);

        ReportGenerator<DashboardEntity, InformeWidgetParams, InformeWidgetItem> reportGenerator = createInformeWidgets();
        List<InformeWidgetItem> result = reportGenerator.generateData(Dashboard.WIDGETS_REPORT, entity, null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getTipus()).isEqualTo(WidgetTipus.SIMPLE);
        assertThat(result.get(1).getTipus()).isEqualTo(WidgetTipus.TITOL);
    }

    @Test
    @DisplayName("DashboardExport: exporta un dashboard específic")
    void dashboardExport_quanEntitat_exportaUn() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        DashboardExport export = new DashboardExport();

        when(dashboardExportMapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper))
                .thenReturn(export);

        ReportGenerator<DashboardEntity, Serializable, DashboardExport> reportGenerator = createDashboardExportReportGenerator();
        List<DashboardExport> result = reportGenerator.generateData(Dashboard.DASHBOARD_EXPORT, entity, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(export);
        verify(dashboardExportMapper).toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);
    }

    @Test
    @DisplayName("DashboardExport: exporta tots els dashboards quan no s'especifica entitat")
    void dashboardExport_quanSenseEntitat_exportaTots() throws Exception {
        DashboardEntity entity1 = new DashboardEntity();
        entity1.setId(1L);
        DashboardEntity entity2 = new DashboardEntity();
        entity2.setId(2L);
        List<DashboardEntity> entities = Arrays.asList(entity1, entity2);

        List<DashboardExport> exports = Arrays.asList(new DashboardExport(), new DashboardExport());

        when(dashboardRepository.findAll(nullable(Specification.class))).thenReturn(entities);
        when(dashboardExportMapper.toDashboardExport(entities, estadisticaClientHelper, atributsVisualsHelper))
                .thenReturn(exports);

        ReportGenerator<DashboardEntity, Serializable, DashboardExport> reportGenerator = createDashboardExportReportGenerator();
        List<DashboardExport> result = reportGenerator.generateData(Dashboard.DASHBOARD_EXPORT, null, null);

        assertThat(result).hasSize(2);
        verify(dashboardRepository).findAll(nullable(Specification.class));
        verify(dashboardExportMapper).toDashboardExport(entities, estadisticaClientHelper, atributsVisualsHelper);
    }

    // ==========================================
    // Tests per a la nova lògica
    // ==========================================

    @Test
    @DisplayName("beforeUpdateEntity delega a dashboardHelper quan és admin")
    void beforeUpdateEntity_delegaAHelper() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardEntity entity = new DashboardEntity();
        Dashboard resource = new Dashboard();
        Map<String, AnswerRequiredException.AnswerValue> answers = new HashMap<>();
        ReflectionTestUtils.invokeMethod(dashboardService, "beforeUpdateEntity", entity, resource, answers);
        verify(dashboardHelper).beforeUpdateEntityLogic(entity, resource, answers);
    }

    @Test
    @DisplayName("beforeCreateEntity: permet crear quan és ADMIN")
    void beforeCreateEntity_quanAdmin_permetCrear() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardEntity entity = new DashboardEntity();
        Dashboard resource = new Dashboard();
        resource.setAppId(1L);
        Map<String, AnswerRequiredException.AnswerValue> answers = new HashMap<>();

        ReflectionTestUtils.invokeMethod(dashboardService, "beforeCreateEntity", entity, resource, answers);
    }

    @Test
    @DisplayName("beforeCreateEntity: llança AccessDeniedException quan no té permisos de disseny")
    void beforeCreateEntity_quanSensePermisos_llancaAccessDeniedException() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(authenticationHelper.getCurrentUserName()).thenReturn("user");
        when(authenticationHelper.getCurrentUserRealmRoles()).thenReturn(new String[]{"ROLE_USER"});
        when(httpAuthorizationHeaderHelper.getAuthorizationHeader()).thenReturn("auth");
        when(aclServiceClient.anyPermissionGranted(any(), any(), any(), any(), any(), any()))
            .thenReturn(ResponseEntity.ok(false));

        DashboardEntity entity = new DashboardEntity();
        Dashboard resource = new Dashboard();
        resource.setAppId(1L);
        Map<String, AnswerRequiredException.AnswerValue> answers = new HashMap<>();

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(dashboardService, "beforeCreateEntity", entity, resource, answers))
            .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    @DisplayName("beforeUpdateEntity: llança AccessDeniedException quan no té permisos de disseny")
    void beforeUpdateEntity_quanSensePermisos_llancaAccessDeniedException() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(authenticationHelper.getCurrentUserName()).thenReturn("user");
        when(authenticationHelper.getCurrentUserRealmRoles()).thenReturn(new String[]{"ROLE_USER"});
        when(httpAuthorizationHeaderHelper.getAuthorizationHeader()).thenReturn("auth");
        when(aclServiceClient.anyPermissionGranted(any(), any(), any(), any(), any(), any()))
            .thenReturn(ResponseEntity.ok(false));

        DashboardEntity entity = new DashboardEntity();
        entity.setId(10L);
        entity.setAppId(1L);
        Dashboard resource = new Dashboard();
        Map<String, AnswerRequiredException.AnswerValue> answers = new HashMap<>();

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(dashboardService, "beforeUpdateEntity", entity, resource, answers))
            .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    @DisplayName("beforeDelete: llança AccessDeniedException quan no té permisos de disseny")
    void beforeDelete_quanSensePermisos_llancaAccessDeniedException() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(authenticationHelper.getCurrentUserName()).thenReturn("user");
        when(authenticationHelper.getCurrentUserRealmRoles()).thenReturn(new String[]{"ROLE_USER"});
        when(httpAuthorizationHeaderHelper.getAuthorizationHeader()).thenReturn("auth");
        when(aclServiceClient.anyPermissionGranted(any(), any(), any(), any(), any(), any()))
            .thenReturn(ResponseEntity.ok(false));

        DashboardEntity entity = new DashboardEntity();
        entity.setId(10L);
        entity.setAppId(1L);
        Map<String, AnswerRequiredException.AnswerValue> answers = new HashMap<>();

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(dashboardService, "beforeDelete", entity, answers))
            .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    @DisplayName("additionalSpringFilter: usuari ADMIN retorna el filtre actual sense modificar")
    void additionalSpringFilter_usuariAdmin_retornaFiltreActual() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        String currentFilter = "nom:'test'";

        String result = ReflectionTestUtils.invokeMethod(dashboardService, "additionalSpringFilter", currentFilter, new String[]{}, false);

        assertThat(result).isEqualTo(currentFilter);
    }

    @Test
    @DisplayName("additionalSpringFilter: usuari CONSULTA retorna el filtre actual sense modificar")
    void additionalSpringFilter_usuariConsulta_retornaFiltreActual() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_CONSULTA)).thenReturn(true);
        String currentFilter = "nom:'test'";

        String result = ReflectionTestUtils.invokeMethod(dashboardService, "additionalSpringFilter", currentFilter, new String[]{}, false);

        assertThat(result).isEqualTo(currentFilter);
    }

    @Test
    @DisplayName("additionalSpringFilter: usuari normal sense permisos retorna id:0")
    void additionalSpringFilter_usuariNormalSensePermisos_retornaId0() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_CONSULTA)).thenReturn(false);
        when(authenticationHelper.getCurrentUserName()).thenReturn("user");
        when(authenticationHelper.getCurrentUserRealmRoles()).thenReturn(new String[]{});
        when(httpAuthorizationHeaderHelper.getAuthorizationHeader()).thenReturn("auth");

        ResponseEntity<Set<Serializable>> response = new ResponseEntity<>(Collections.emptySet(), HttpStatus.OK);
        when(aclServiceClient.findIdsWithAnyPermission(any(), any(), any(), any(), any())).thenReturn(response);

        try (MockedStatic<SpringFilterHelper> mockedStatic = mockStatic(SpringFilterHelper.class)) {
            mockedStatic.when(() -> SpringFilterHelper.buildOrFilter(anyString(), any())).thenReturn("");
            mockedStatic.when(() -> SpringFilterHelper.or(any(), any(), any())).thenReturn("");
            mockedStatic.when(() -> SpringFilterHelper.and(eq("current"), eq("id:0"))).thenReturn("current AND id:0");

            String result = ReflectionTestUtils.invokeMethod(dashboardService, "additionalSpringFilter", "current", new String[]{}, false);

            assertThat(result).isEqualTo("current AND id:0");
            verify(aclServiceClient, times(3)).findIdsWithAnyPermission(any(), any(), any(), any(), any());
        }
    }

    @Test
    @DisplayName("DashboardExport: generateFile escriu JSON i retorna DownloadableFile")
    void dashboardExport_generateFile_retornaDownloadableFile() throws Exception {
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        ReportGenerator<DashboardEntity, Serializable, DashboardExport> reportGenerator = createDashboardExportReportGenerator();

        List<DashboardExport> data = List.of(new DashboardExport());
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        DownloadableFile file = reportGenerator.generateFile(Dashboard.DASHBOARD_EXPORT, data, ReportFileType.JSON, out);

        assertThat(file).isNotNull();
        assertThat(file.getName()).isEqualTo("dashboards.json");
        assertThat(file.getContentType()).isEqualTo("application/json");
        assertThat(out.toByteArray()).isNotEmpty();

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardExport: generateFile genera el nom del fitxer a partir del títol del dashboard sanejat")
    void dashboardExport_generateFile_usaNomDashboardSanejat() throws Exception {
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        ReportGenerator<DashboardEntity, Serializable, DashboardExport> reportGenerator = createDashboardExportReportGenerator();

        // 1. Dashboard amb caràcters especials i accents
        DashboardExport export1 = new DashboardExport();
        export1.setTitol("Estadístiques d'ús: Vendes / Facturació (2024)");
        ByteArrayOutputStream out1 = new ByteArrayOutputStream();
        DownloadableFile file1 = reportGenerator.generateFile(Dashboard.DASHBOARD_EXPORT, List.of(export1), ReportFileType.JSON, out1);

        assertThat(file1).isNotNull();
        assertThat(file1.getName()).isEqualTo("Estadistiques d_us_ Vendes _ Facturacio (2024).json");

        // 2. Dashboard amb nom estàndard
        DashboardExport export2 = new DashboardExport();
        export2.setTitol("Tauler General");
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        DownloadableFile file2 = reportGenerator.generateFile(Dashboard.DASHBOARD_EXPORT, List.of(export2), ReportFileType.JSON, out2);

        assertThat(file2).isNotNull();
        assertThat(file2.getName()).isEqualTo("Tauler General.json");

        // 3. Múltiples dashboards -> dashboards.json
        DashboardExport export3 = new DashboardExport();
        export3.setTitol("Tauler 2");
        ByteArrayOutputStream out3 = new ByteArrayOutputStream();
        DownloadableFile file3 = reportGenerator.generateFile(Dashboard.DASHBOARD_EXPORT, List.of(export2, export3), ReportFileType.JSON, out3);

        assertThat(file3).isNotNull();
        assertThat(file3.getName()).isEqualTo("dashboards.json");

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec importa dashboards correctament")
    void dashboardImport_exec_importaCorrectament() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        String json = "[{\"titol\":\"Titol\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        DashboardServiceImpl.DashboardImportResult result = executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params);

        assertThat(result).isNotNull();
        verify(dashboardImportHelper).importDashboardFromExport(anyList(), any());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec llança ActionExecutionException si falla la importació")
    void dashboardImport_exec_llancaExcepcioSiFall() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        String invalidJson = "invalid json";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", invalidJson.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
            .isInstanceOf(ActionExecutionException.class);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange amb fitxer null buida els conflictes")
    void dashboardImport_onChange_ambFitxerNull_buidaConflictes() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        target.setConflicts(List.of(new DashboardServiceImpl.Conflict("t", "t")));

        executor.onChange(null, null, DashboardServiceImpl.DashboardImportParams.Fields.file, null, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).isEmpty();
    }

    @Test
    @DisplayName("DashboardImport: onChange amb fitxer JSON buit o d'objecte buit retorna conflictes buits")
    void dashboardImport_onChange_ambFitxerSenseItems_retornaConflictesBuits() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", "[]".getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, null, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).isNotNull().isEmpty();

        ReflectionTestUtils.setField(fileRef, "content", "{}".getBytes(StandardCharsets.UTF_8));
        DashboardServiceImpl.DashboardImportParams targetObj = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, null, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, targetObj);

        assertThat(targetObj.getConflicts()).isNotNull().isEmpty();

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec amb objecte JSON únic importa correctament")
    void dashboardImport_exec_ambObjecteUnic_importaCorrectament() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "{\"titol\":\"Titol Unic\"}";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        DashboardServiceImpl.DashboardImportResult result = executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params);

        assertThat(result).isNotNull();
        verify(dashboardImportHelper, atLeastOnce()).importDashboardFromExport(anyList(), any());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec retorna els dashboards importats en el DashboardImportResult")
    void dashboardImport_exec_retornaDashboardsImportatsEnElResultat() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        DashboardEntity importedEntity = new DashboardEntity();
        importedEntity.setId(10L);
        importedEntity.setTitol("Tauler 1");
        when(dashboardImportHelper.importDashboardFromExport(anyList(), any())).thenReturn(List.of(importedEntity));

        Dashboard expectedDashboard = new Dashboard();
        expectedDashboard.setId(10L);
        expectedDashboard.setTitol("Tauler 1");
        when(resourceEntityMappingHelper.entityToResource(importedEntity, Dashboard.class)).thenReturn(expectedDashboard);

        DashboardServiceImpl.DashboardImportResult result = executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params);

        assertThat(result).isNotNull();
        assertThat(result.getDashboards()).hasSize(1);
        assertThat(result.getDashboards().get(0)).isSameAs(expectedDashboard);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange amb dashboard sense items ni titols popula conflictes sense fallar")
    void dashboardImport_onChange_ambDashboardSenseItemsNiTitols_populaConflictes() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[\n" +
                "  {\n" +
                "    \"titol\": \"Dashboard de prova2\",\n" +
                "    \"descripcio\": \"Dashboard de prova\",\n" +
                "    \"entornCodi\": \"DEV\"\n" +
                "  }\n" +
                "]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, null, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).isNotNull();
        verify(dashboardImportHelper, atLeastOnce()).checkDashboardConflicts(anyList(), any());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec llança ActionExecutionException quan la validació falla")
    void dashboardImport_exec_llancaExcepcioQuanValidacioFalla() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        String json = "[{\"titol\":\"Titol\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        doThrow(new IllegalArgumentException("Dades del tauler invàlides (titol: no pot ser buit)"))
                .when(dashboardImportHelper).validateDashboardExport(anyList());

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(ActionExecutionException.class)
                .hasMessageContaining("Dades del tauler invàlides (titol: no pot ser buit)");

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange preserva les eleccions d'usuari (overwrite i nouNom)")
    void dashboardImport_onChange_preservaEleccionsUsuari() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Dashboard 1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.Conflict prevConflict = new DashboardServiceImpl.Conflict("Dashboard 1", "DashboardExport");
        prevConflict.setOverwrite(OverwriteEnum.CREAR_AMB_ALTRE_NOM);
        prevConflict.setNouNom("Dashboard Nou");

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        previous.setConflicts(List.of(prevConflict));

        doAnswer(invocation -> {
            List<DashboardServiceImpl.Conflict> conflicts = invocation.getArgument(1);
            conflicts.add(new DashboardServiceImpl.Conflict("Dashboard 1", "DashboardExport"));
            return null;
        }).when(dashboardImportHelper).checkDashboardConflicts(anyList(), anyList());

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).hasSize(1);
        DashboardServiceImpl.Conflict resultConflict = target.getConflicts().get(0);
        assertThat(resultConflict.getOverwrite()).isEqualTo(OverwriteEnum.CREAR_AMB_ALTRE_NOM);
        assertThat(resultConflict.getNouNom()).isEqualTo("Dashboard Nou");

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange preserva les eleccions d'indicador per codi i entornAppId fins i tot si el títol ha canviat")
    void dashboardImport_onChange_preservaEleccionsIndicadorPerCodiIEntornAppId() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Dashboard 1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        // Conflicte previ per a entornAppId = 10L amb errata al nom ("Total Comades"), però codi = "IND_COM"
        DashboardServiceImpl.Conflict prevConflict1 = new DashboardServiceImpl.Conflict("Total Comades", "IndicadorExport");
        prevConflict1.setCodi("IND_COM");
        prevConflict1.setEntornAppId(10L);
        prevConflict1.setAppId(2L);
        prevConflict1.setOverwrite(OverwriteEnum.SOBRESCRIURE);

        // Conflicte previ per a entornAppId = 20L
        DashboardServiceImpl.Conflict prevConflict2 = new DashboardServiceImpl.Conflict("Total Comades", "IndicadorExport");
        prevConflict2.setCodi("IND_COM");
        prevConflict2.setEntornAppId(20L);
        prevConflict2.setAppId(2L);
        prevConflict2.setOverwrite(OverwriteEnum.EMPRAR_EXISTENT);

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        previous.setConflicts(List.of(prevConflict1, prevConflict2));

        // Nous conflictes generats per checkDashboardConflicts (ara el títol és "Total Comandes" corregit)
        doAnswer(invocation -> {
            List<DashboardServiceImpl.Conflict> conflicts = invocation.getArgument(1);
            DashboardServiceImpl.Conflict newC1 = new DashboardServiceImpl.Conflict("Total Comandes", "IndicadorExport");
            newC1.setCodi("IND_COM");
            newC1.setEntornAppId(10L);
            newC1.setAppId(2L);
            conflicts.add(newC1);

            DashboardServiceImpl.Conflict newC2 = new DashboardServiceImpl.Conflict("Total Comandes", "IndicadorExport");
            newC2.setCodi("IND_COM");
            newC2.setEntornAppId(20L);
            newC2.setAppId(2L);
            conflicts.add(newC2);
            return null;
        }).when(dashboardImportHelper).checkDashboardConflicts(anyList(), anyList());

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).hasSize(2);
        DashboardServiceImpl.Conflict res1 = target.getConflicts().stream()
                .filter(c -> Objects.equals(10L, c.getEntornAppId())).findFirst().orElseThrow();
        assertThat(res1.getOverwrite()).isEqualTo(OverwriteEnum.SOBRESCRIURE);

        DashboardServiceImpl.Conflict res2 = target.getConflicts().stream()
                .filter(c -> Objects.equals(20L, c.getEntornAppId())).findFirst().orElseThrow();
        assertThat(res2.getOverwrite()).isEqualTo(OverwriteEnum.EMPRAR_EXISTENT);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec llança ActionExecutionException quan hi ha conflictes bloquejants")
    void dashboardImport_exec_llancaExcepcioQuanHiHaConflictesBloquejants() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Dashboard 1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.Conflict blockingConflict = new DashboardServiceImpl.Conflict("IND_ERR", "IndicadorExport");
        blockingConflict.setBloquejant(true);
        blockingConflict.setMissatgeError("Indicador no trobat");

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);
        params.setConflicts(List.of(blockingConflict));

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(ActionExecutionException.class);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("PreferitUsuariActualPerspective: applySingle marca esPreferit=true quan existeix")
    void preferitPerspective_applySingle_esPreferitTrue() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        Dashboard resource = new Dashboard();

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(true);

        DashboardServiceImpl.PreferitUsuariActualPerspective perspective = createPreferitUsuariActualPerspective();
        perspective.applySingle("test_code", entity, resource);

        assertThat(resource.isEsPreferit()).isTrue();
    }

    @Test
    @DisplayName("PreferitUsuariActualPerspective: applySingle marca esPreferit=false quan no existeix")
    void preferitPerspective_applySingle_esPreferitFalse() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        Dashboard resource = new Dashboard();

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(false);

        DashboardServiceImpl.PreferitUsuariActualPerspective perspective = createPreferitUsuariActualPerspective();
        perspective.applySingle("test_code", entity, resource);

        assertThat(resource.isEsPreferit()).isFalse();
    }

    @Test
    @DisplayName("PreferitUsuariActualPerspective: applyMultiple aplica la lògica a tots els elements")
    void preferitPerspective_applyMultiple_aplicaCorrectament() throws Exception {
        DashboardEntity entity1 = new DashboardEntity(); entity1.setId(1L);
        DashboardEntity entity2 = new DashboardEntity(); entity2.setId(2L);
        Dashboard resource1 = new Dashboard();
        Dashboard resource2 = new Dashboard();

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(true);
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 2L)).thenReturn(false);

        DashboardServiceImpl.PreferitUsuariActualPerspective perspective = createPreferitUsuariActualPerspective();
        boolean result = perspective.applyMultiple("test_code", List.of(entity1, entity2), List.of(resource1, resource2));

        assertThat(result).isTrue();
        assertThat(resource1.isEsPreferit()).isTrue();
        assertThat(resource2.isEsPreferit()).isFalse();
    }

    @Test
    @DisplayName("MarcarPreferitActionExecutor: exec afegeix un preferit quan no existia")
    void marcarPreferit_exec_afegeixQuanNoExisteix() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        DashboardServiceImpl.MarcarPreferitParams params = new DashboardServiceImpl.MarcarPreferitParams();
        params.setMarcar(true);

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(false);

        DashboardServiceImpl.MarcarPreferitActionExecutor executor = createMarcarPreferitActionExecutor();
        Boolean result = executor.exec("marcar_preferit", entity, params);

        assertThat(result).isTrue();
        verify(dashboardPreferitRepository).save(argThat(preferit ->
            preferit.getUsuariCodi().equals("usuari_test") && preferit.getDashboard().equals(entity)
        ));
        verify(dashboardPreferitRepository, never()).deleteByUsuariCodiAndDashboardId(anyString(), anyLong());
    }

    @Test
    @DisplayName("MarcarPreferitActionExecutor: exec esborra un preferit quan existia")
    void marcarPreferit_exec_esborraQuanExisteix() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        DashboardServiceImpl.MarcarPreferitParams params = new DashboardServiceImpl.MarcarPreferitParams();
        params.setMarcar(false);

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(true);

        DashboardServiceImpl.MarcarPreferitActionExecutor executor = createMarcarPreferitActionExecutor();
        Boolean result = executor.exec("marcar_preferit", entity, params);

        assertThat(result).isFalse();
        verify(dashboardPreferitRepository).deleteByUsuariCodiAndDashboardId("usuari_test", 1L);
        verify(dashboardPreferitRepository, never()).save(any(DashboardPreferitEntity.class));
    }

    @Test
    @DisplayName("MarcarPreferitActionExecutor: exec és idempotent (no fa res si ja està en l'estat desitjat: marcar)")
    void marcarPreferit_exec_idempotentJaMarcats() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        DashboardServiceImpl.MarcarPreferitParams params = new DashboardServiceImpl.MarcarPreferitParams();
        params.setMarcar(true);

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(true);

        DashboardServiceImpl.MarcarPreferitActionExecutor executor = createMarcarPreferitActionExecutor();
        Boolean result = executor.exec("marcar_preferit", entity, params);

        assertThat(result).isTrue();
        verify(dashboardPreferitRepository, never()).save(any(DashboardPreferitEntity.class));
        verify(dashboardPreferitRepository, never()).deleteByUsuariCodiAndDashboardId(anyString(), anyLong());
    }

    @Test
    @DisplayName("MarcarPreferitActionExecutor: exec és idempotent (no fa res si ja està en l'estat desitjat: desmarcar)")
    void marcarPreferit_exec_idempotentJaDesmarcats() throws Exception {
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        DashboardServiceImpl.MarcarPreferitParams params = new DashboardServiceImpl.MarcarPreferitParams();
        params.setMarcar(false);

        when(authenticationHelper.getCurrentUserName()).thenReturn("usuari_test");
        when(dashboardPreferitRepository.existsByUsuariCodiAndDashboardId("usuari_test", 1L)).thenReturn(false);

        DashboardServiceImpl.MarcarPreferitActionExecutor executor = createMarcarPreferitActionExecutor();
        Boolean result = executor.exec("marcar_preferit", entity, params);

        assertThat(result).isFalse();
        verify(dashboardPreferitRepository, never()).save(any(DashboardPreferitEntity.class));
        verify(dashboardPreferitRepository, never()).deleteByUsuariCodiAndDashboardId(anyString(), anyLong());
    }

    @Test
    @DisplayName("DashboardImport: exec llança AccessDeniedException si l'usuari no té permisos a l'app destí")
    void dashboardImport_exec_quanSensePermisos_llancaAccessDeniedException() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        String json = "[{\"titol\":\"Titol\",\"appCodi\":\"APP_PROTECTED\",\"entornCodi\":\"PROD\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(aclServiceClient.findIdsWithAnyPermission(eq(ResourceType.APP), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(Set.of(1L)));
        App protectedApp = new App();
        ReflectionTestUtils.setField(protectedApp, "id", 99L);
        when(estadisticaClientHelper.appFindByCodi("APP_PROTECTED")).thenReturn(protectedApp);
        Entorn prodEntorn = new Entorn();
        ReflectionTestUtils.setField(prodEntorn, "id", 10L);
        when(estadisticaClientHelper.entornByCodi("PROD")).thenReturn(prodEntorn);
        when(aclServiceClient.anyPermissionGranted(any(), eq(99L), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(false));

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(AccessDeniedException.class);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("beforeUpdateEntity llança AccessDeniedException si es canvia d'aplicació sense permisos a la destí")
    void beforeUpdateEntity_quanCanviarAppSensePermis_llancaAccessDeniedException() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);

        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        entity.setAppId(10L);

        Dashboard resource = new Dashboard();
        resource.setAppId(20L);

        // Permís de disseny sobre el dashboard actual 1
        when(aclServiceClient.anyPermissionGranted(eq(ResourceType.DASHBOARD), eq(1L), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(true));
        // Sense permís sobre la nova app 20
        when(aclServiceClient.anyPermissionGranted(eq(ResourceType.APP), eq(20L), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(false));

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(dashboardService, "beforeUpdateEntity", entity, resource, Collections.emptyMap()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("beforeDelete permet esborrar si l'usuari té permís d'escriptura a l'APP")
    void beforeDelete_quanPermisApp_permetEsborrar() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(aclServiceClient.anyPermissionGranted(eq(ResourceType.APP), eq(10L), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(true));

        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        entity.setAppId(10L);

        // No ha de llançar excepció
        ReflectionTestUtils.invokeMethod(dashboardService, "beforeDelete", entity, Collections.emptyMap());
    }

    @Test
    @DisplayName("beforeDelete llança AccessDeniedException si l'usuari només té permís sobre el DASHBOARD però no sobre l'APP")
    void beforeDelete_quanNomesPermisDashboard_llancaAccessDeniedException() {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(aclServiceClient.anyPermissionGranted(eq(ResourceType.APP), eq(10L), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(false));
        lenient().when(estadisticaClientHelper.entornAppFindByAppAndEntorn(any(), any())).thenReturn(null);

        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        entity.setAppId(10L);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(dashboardService, "beforeDelete", entity, Collections.emptyMap()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("DashboardImport exec llança AccessDeniedException si és no-admin i el dashboard és multientorn/multiapp")
    void dashboardImport_exec_quanMultientornNoAdmin_llancaAccessDeniedException() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        // Falta entornCodi -> multientorn
        String json = "[{\"titol\":\"Multientorn Dashboard\",\"appCodi\":\"APP_1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(aclServiceClient.findIdsWithAnyPermission(eq(ResourceType.APP), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(Set.of(1L)));
        App app1 = new App();
        ReflectionTestUtils.setField(app1, "id", 1L);
        when(estadisticaClientHelper.appFindByCodi("APP_1")).thenReturn(app1);

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(AccessDeniedException.class);

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport exec llança AccessDeniedException si usuari no té permisos de creació en general")
    void dashboardImport_exec_sensePermisCreacio_llancaAccessDeniedException() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        String json = "[{\"titol\":\"Dashboard\",\"appCodi\":\"APP_1\",\"entornCodi\":\"DEV\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);

        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(false);
        when(aclServiceClient.findIdsWithAnyPermission(eq(ResourceType.APP), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(Collections.emptySet()));
        when(aclServiceClient.findIdsWithAnyPermission(eq(ResourceType.ENTORN_APP), any(), any(), any(), any()))
                .thenReturn(ResponseEntity.ok(Collections.emptySet()));

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ========================================================================
    // TESTOS PER A afterDelete (NETEJA DE WIDGETS ORFES)
    // ========================================================================

    @Test
    @DisplayName("afterDelete: quan el dashboard no té items, no fa res i no falla")
    void afterDelete_quanDashboardSenseItems_noFaRes() {
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(1L);
        dashboard.setItems(Collections.emptyList());

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(dashboardItemRepository, never()).findByWidgetId(anyLong());
        verify(estadisticaWidgetRepository, never()).delete(any());
        verify(estadisticaWidgetHelper, never()).clearDashboardWidgetCache(anyLong());
        verify(estadisticaWidgetHelper, never()).clearDashboardWidgetCacheByWidget(anyLong());
    }

    @Test
    @DisplayName("afterDelete: quan el dashboard té items nulls, no fa res")
    void afterDelete_quanDashboardItemsNull_noFaRes() {
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(1L);
        dashboard.setItems(null);

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(dashboardItemRepository, never()).findByWidgetId(anyLong());
        verify(estadisticaWidgetRepository, never()).delete(any());
    }

    @Test
    @DisplayName("afterDelete: quan els widgets només s'usen a aquest dashboard, esborra els widgets orfes")
    void afterDelete_quanWidgetsNomesSUtilitzenAAquestDashboard_esborraTotsElsWidgets() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);

        EstadisticaSimpleWidgetEntity widget1 = new EstadisticaSimpleWidgetEntity();
        widget1.setId(101L);
        EstadisticaSimpleWidgetEntity widget2 = new EstadisticaSimpleWidgetEntity();
        widget2.setId(102L);

        DashboardItemEntity item1 = new DashboardItemEntity();
        item1.setId(11L);
        item1.setDashboard(dashboard);
        item1.setWidget(widget1);

        DashboardItemEntity item2 = new DashboardItemEntity();
        item2.setId(12L);
        item2.setDashboard(dashboard);
        item2.setWidget(widget2);

        dashboard.setItems(List.of(item1, item2));

        when(dashboardItemRepository.findByWidgetId(101L)).thenReturn(Collections.emptyList());
        when(dashboardItemRepository.findByWidgetId(102L)).thenReturn(List.of(item2));
        when(estadisticaWidgetRepository.findById(101L)).thenReturn(Optional.of(widget1));
        when(estadisticaWidgetRepository.findById(102L)).thenReturn(Optional.of(widget2));

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(11L);
        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(12L);
        verify(estadisticaWidgetHelper).clearDashboardWidgetCacheByWidget(101L);
        verify(estadisticaWidgetHelper).clearDashboardWidgetCacheByWidget(102L);
        verify(estadisticaWidgetRepository).delete(widget1);
        verify(estadisticaWidgetRepository).delete(widget2);
        verify(estadisticaWidgetRepository, times(2)).flush();
    }

    @Test
    @DisplayName("afterDelete: quan els widgets s'utilitzen en altres dashboards, no els esborra")
    void afterDelete_quanWidgetsSUtilitzenAAltresDashboards_noEsborraElsWidgets() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);

        EstadisticaSimpleWidgetEntity widget1 = new EstadisticaSimpleWidgetEntity();
        widget1.setId(101L);

        DashboardItemEntity item1 = new DashboardItemEntity();
        item1.setId(11L);
        item1.setDashboard(dashboard);
        item1.setWidget(widget1);

        dashboard.setItems(List.of(item1));

        DashboardEntity altreDashboard = new DashboardEntity();
        altreDashboard.setId(2L);
        DashboardItemEntity itemAltre = new DashboardItemEntity();
        itemAltre.setId(21L);
        itemAltre.setDashboard(altreDashboard);
        itemAltre.setWidget(widget1);

        when(dashboardItemRepository.findByWidgetId(101L)).thenReturn(List.of(item1, itemAltre));

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(11L);
        verify(estadisticaWidgetHelper, never()).clearDashboardWidgetCacheByWidget(101L);
        verify(estadisticaWidgetRepository, never()).delete(any());
        verify(estadisticaWidgetRepository, never()).flush();
    }

    @Test
    @DisplayName("afterDelete: quan el mateix widget és usat en múltiples items del mateix dashboard, s'esborra un sol cop")
    void afterDelete_quanMateixWidgetUsatEnMultiplesItemsDelMateixDashboard_esborraWidgetUnSolCop() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);

        EstadisticaSimpleWidgetEntity widget1 = new EstadisticaSimpleWidgetEntity();
        widget1.setId(101L);

        DashboardItemEntity item1 = new DashboardItemEntity();
        item1.setId(11L);
        item1.setDashboard(dashboard);
        item1.setWidget(widget1);

        DashboardItemEntity item2 = new DashboardItemEntity();
        item2.setId(12L);
        item2.setDashboard(dashboard);
        item2.setWidget(widget1);

        dashboard.setItems(List.of(item1, item2));

        when(dashboardItemRepository.findByWidgetId(101L)).thenReturn(List.of(item1, item2));
        when(estadisticaWidgetRepository.findById(101L)).thenReturn(Optional.of(widget1));

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(11L);
        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(12L);
        verify(estadisticaWidgetHelper, times(1)).clearDashboardWidgetCacheByWidget(101L);
        verify(estadisticaWidgetRepository, times(1)).delete(widget1);
        verify(estadisticaWidgetRepository, times(1)).flush();
    }

    @Test
    @DisplayName("afterDelete: quan alguns widgets són orfes i altres s'usen a altres llocs, només esborra els orfes")
    void afterDelete_quanAlgunsWidgetsSonOrfesIAltresCompartits_nomesEsborraElsOrfes() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);

        EstadisticaSimpleWidgetEntity widgetOrfe = new EstadisticaSimpleWidgetEntity();
        widgetOrfe.setId(101L);
        EstadisticaSimpleWidgetEntity widgetCompartit = new EstadisticaSimpleWidgetEntity();
        widgetCompartit.setId(102L);

        DashboardItemEntity item1 = new DashboardItemEntity();
        item1.setId(11L);
        item1.setDashboard(dashboard);
        item1.setWidget(widgetOrfe);

        DashboardItemEntity item2 = new DashboardItemEntity();
        item2.setId(12L);
        item2.setDashboard(dashboard);
        item2.setWidget(widgetCompartit);

        dashboard.setItems(List.of(item1, item2));

        DashboardEntity altreDashboard = new DashboardEntity();
        altreDashboard.setId(99L);
        DashboardItemEntity itemAltre = new DashboardItemEntity();
        itemAltre.setId(991L);
        itemAltre.setDashboard(altreDashboard);
        itemAltre.setWidget(widgetCompartit);

        when(dashboardItemRepository.findByWidgetId(101L)).thenReturn(Collections.emptyList());
        when(dashboardItemRepository.findByWidgetId(102L)).thenReturn(List.of(item2, itemAltre));
        when(estadisticaWidgetRepository.findById(101L)).thenReturn(Optional.of(widgetOrfe));

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(11L);
        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(12L);
        verify(estadisticaWidgetHelper, times(1)).clearDashboardWidgetCacheByWidget(101L);
        verify(estadisticaWidgetHelper, never()).clearDashboardWidgetCacheByWidget(102L);
        verify(estadisticaWidgetRepository, times(1)).delete(widgetOrfe);
        verify(estadisticaWidgetRepository, never()).delete(widgetCompartit);
        verify(estadisticaWidgetRepository, times(1)).flush();
    }

    @Test
    @DisplayName("afterDelete: quan un item té widget null, no fa res i no falla")
    void afterDelete_quanItemSenseWidget_noFalla() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);

        DashboardItemEntity item1 = new DashboardItemEntity();
        item1.setId(11L);
        item1.setDashboard(dashboard);
        item1.setWidget(null);

        dashboard.setItems(List.of(item1));

        ReflectionTestUtils.invokeMethod(dashboardService, "afterDelete", dashboard, Collections.emptyMap());

        verify(estadisticaWidgetHelper).clearDashboardWidgetCache(11L);
        verify(dashboardItemRepository, never()).findByWidgetId(anyLong());
        verify(estadisticaWidgetRepository, never()).delete(any());
    }

    @Test
    @DisplayName("beforeDelete: inicialitza items i widgets del dashboard si estan presents")
    void beforeDelete_quanHiHaItems_inicialitzaWidgets() {
        Long dashboardId = 1L;
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(dashboardId);
        dashboard.setAppId(10L);
        dashboard.setEntornId(20L);

        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setId(101L);

        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(11L);
        item.setDashboard(dashboard);
        item.setWidget(widget);

        dashboard.setItems(List.of(item));

        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);

        ReflectionTestUtils.invokeMethod(dashboardService, "beforeDelete", dashboard, Collections.emptyMap());

        verify(dashboardPermisosHelper).checkCanDeleteDashboard(eq(10L), eq(20L), any());
    }

    // ========================================================================
    // TESTOS PER A entornDesti A LA IMPORTACIÓ DE DASHBOARDS
    // ========================================================================

    @Test
    @DisplayName("DashboardImport: onChange en entornDesti amb fitxer existent aplica override i comprova conflictes")
    void dashboardImport_onChange_entornDestiAmbFitxerExistent_aplicaOverrideIComprovaConflictes() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\",\"entornCodi\":\"DEV\",\"appCodi\":\"APP1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        previous.setFile(fileRef);

        Entorn entornPro = new Entorn(20L, "PRO", "Producció");
        when(estadisticaClientHelper.entornById(20L)).thenReturn(entornPro);

        ResourceReference<EntornResource, Long> entornDesti = ResourceReference.toResourceReference(20L, "Producció");
        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();

        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.entornDesti, entornDesti, new HashMap<>(), new String[]{}, target);

        verify(dashboardImportHelper).applyEntornOverride(anyList(), eq("PRO"));
        verify(dashboardImportHelper).checkDashboardConflicts(anyList(), anyList());
        assertThat(target.getConflicts()).isNotNull();

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange en file quan entornDesti ja està seleccionat aplica override")
    void dashboardImport_onChange_fileAmbEntornDestiSeleccionat_aplicaOverride() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\",\"entornCodi\":\"DEV\",\"appCodi\":\"APP1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        previous.setEntornDesti(ResourceReference.toResourceReference(20L, "Producció"));

        Entorn entornPro = new Entorn(20L, "PRO", "Producció");
        when(estadisticaClientHelper.entornById(20L)).thenReturn(entornPro);

        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();
        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.file, fileRef, new HashMap<>(), new String[]{}, target);

        verify(dashboardImportHelper).applyEntornOverride(anyList(), eq("PRO"));
        verify(dashboardImportHelper).checkDashboardConflicts(anyList(), anyList());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: onChange en entornDesti sense fitxer no comprova conflictes ni inicialitza conflicts")
    void dashboardImport_onChange_entornDestiSenseFitxer_noFaRes() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        ResourceReference<EntornResource, Long> entornDesti = ResourceReference.toResourceReference(20L, "Producció");
        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();

        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.entornDesti, entornDesti, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).isNull();
        verify(dashboardImportHelper, never()).applyEntornOverride(anyList(), anyString());
        verify(dashboardImportHelper, never()).checkDashboardConflicts(anyList(), anyList());
    }

    @Test
    @DisplayName("DashboardImport: onChange en entornDesti inexistent afegeix conflicte bloquejant")
    void dashboardImport_onChange_entornDestiInexistent_afegeixConflicteBloquejant() throws Exception {
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\",\"entornCodi\":\"DEV\",\"appCodi\":\"APP1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        DashboardServiceImpl.DashboardImportParams previous = new DashboardServiceImpl.DashboardImportParams();
        previous.setFile(fileRef);

        when(estadisticaClientHelper.entornById(999L)).thenReturn(null);

        ResourceReference<EntornResource, Long> entornDesti = ResourceReference.toResourceReference(999L, "Inexistent");
        DashboardServiceImpl.DashboardImportParams target = new DashboardServiceImpl.DashboardImportParams();

        executor.onChange(null, previous, DashboardServiceImpl.DashboardImportParams.Fields.entornDesti, entornDesti, new HashMap<>(), new String[]{}, target);

        assertThat(target.getConflicts()).hasSize(1);
        assertThat(target.getConflicts().get(0).isBloquejant()).isTrue();
        assertThat(target.getConflicts().get(0).getTipo()).isEqualTo("EntornExport");
        verify(dashboardImportHelper, never()).checkDashboardConflicts(anyList(), anyList());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec amb entornDesti aplica override i comprova permisos contra l'entorn destí")
    void dashboardImport_exec_ambEntornDesti_aplicaOverrideIComprovaPermisosDesti() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\",\"entornCodi\":\"DEV\",\"appCodi\":\"APP1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        Entorn entornPro = new Entorn(20L, "PRO", "Producció");
        when(estadisticaClientHelper.entornById(20L)).thenReturn(entornPro);
        when(estadisticaClientHelper.entornByCodi("PRO")).thenReturn(entornPro);
        App app = new App();
        ReflectionTestUtils.setField(app, "id", 1L);
        when(estadisticaClientHelper.appFindByCodi("APP1")).thenReturn(app);

        doAnswer(invocation -> {
            List<DashboardExport> list = invocation.getArgument(0);
            String targetCodi = invocation.getArgument(1);
            list.forEach(d -> d.setEntornCodi(targetCodi));
            return null;
        }).when(dashboardImportHelper).applyEntornOverride(anyList(), eq("PRO"));

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);
        params.setEntornDesti(ResourceReference.toResourceReference(20L, "Producció"));

        DashboardServiceImpl.DashboardImportResult result = executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params);

        assertThat(result).isNotNull();
        verify(dashboardImportHelper).applyEntornOverride(anyList(), eq("PRO"));
        verify(estadisticaClientHelper).entornByCodi("PRO");
        verify(estadisticaClientHelper, never()).entornByCodi("DEV");
        verify(dashboardImportHelper).importDashboardFromExport(anyList(), anyList());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("DashboardImport: exec amb entornDesti inexistent llança ActionExecutionException")
    void dashboardImport_exec_ambEntornDestiInexistent_llancaActionExecutionException() throws Exception {
        when(authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)).thenReturn(true);
        DashboardServiceImpl.DashboardImportActionExecutor executor = createDashboardImportActionExecutor();
        ObjectMapper realMapper = new ObjectMapper();
        ReflectionTestUtils.setField(dashboardService, "objectMapper", realMapper);

        String json = "[{\"titol\":\"Tauler 1\",\"entornCodi\":\"DEV\",\"appCodi\":\"APP1\"}]";
        FileReference fileRef = new FileReference();
        ReflectionTestUtils.setField(fileRef, "content", json.getBytes(StandardCharsets.UTF_8));

        when(estadisticaClientHelper.entornById(999L)).thenReturn(null);

        DashboardServiceImpl.DashboardImportParams params = new DashboardServiceImpl.DashboardImportParams();
        params.setFile(fileRef);
        params.setEntornDesti(ResourceReference.toResourceReference(999L, "Inexistent"));

        assertThatThrownBy(() -> executor.exec(Dashboard.DASHBOARD_IMPORT, new DashboardEntity(), params))
                .isInstanceOf(ActionExecutionException.class);
        verify(dashboardImportHelper, never()).importDashboardFromExport(anyList(), anyList());

        ReflectionTestUtils.setField(dashboardService, "objectMapper", objectMapper);
    }

}
