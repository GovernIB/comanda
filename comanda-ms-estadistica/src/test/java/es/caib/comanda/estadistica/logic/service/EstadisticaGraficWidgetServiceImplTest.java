package es.caib.comanda.estadistica.logic.service;

import es.caib.comanda.estadistica.logic.helper.AtributsVisualsHelper;
import es.caib.comanda.estadistica.logic.helper.EstadisticaGraficWidgetHelper;
import es.caib.comanda.estadistica.logic.helper.EstadisticaWidgetHelper;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsGrafic;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetBaseResource;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.intf.exception.ResourceFieldNotFoundException;
import es.caib.comanda.ms.logic.intf.exception.ResourceNotCreatedException;
import es.caib.comanda.ms.logic.intf.exception.ResourceNotUpdatedException;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests per a EstadisticaGraficWidgetServiceImpl")
class EstadisticaGraficWidgetServiceImplTest {

    @Mock
    private EstadisticaGraficWidgetHelper estadisticaGraficWidgetHelper;

    @Mock
    private EstadisticaWidgetHelper estadisticaWidgetHelper;

    @Mock
    private AtributsVisualsHelper atributsVisualsHelper;

    @Mock
    private es.caib.comanda.estadistica.logic.helper.DashboardPermisosHelper dashboardPermisosHelper;

    @Mock
    private I18nUtil i18nUtil;

    @Mock
    private ApplicationContext applicationContext;

    @InjectMocks
    private EstadisticaGraficWidgetServiceImpl estadisticaGraficWidgetService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(I18nUtil.class, "applicationContext", applicationContext);
        lenient().when(applicationContext.getBean(I18nUtil.class)).thenReturn(i18nUtil);
        lenient().when(i18nUtil.getI18nMessage(anyString())).thenAnswer(i -> i.getArgument(0));
        lenient().when(i18nUtil.getI18nMessage(anyString(), any())).thenAnswer(i -> i.getArgument(0));
    }

    // ========================================================================
    // 1. TESTOS PER A beforeCreateSave
    // ========================================================================

    @Test
    @DisplayName("beforeCreateSave: converteix atributs visuals a JSON correctament")
    void beforeCreateSave_quanEsValid_llavorsConverteixJson() throws ResourceNotCreatedException {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        AtributsVisualsGrafic atributs = new AtributsVisualsGrafic();
        resource.setAtributsVisuals(atributs);

        when(atributsVisualsHelper.getAtributsVisualsJson(atributs)).thenReturn("{\"test\":\"value\"}");

        // Act
        estadisticaGraficWidgetService.beforeCreateSave(entity, resource, null);

        // Assert
        assertThat(entity.getAtributsVisualsJson()).isEqualTo("{\"test\":\"value\"}");
        verify(atributsVisualsHelper, times(1)).getAtributsVisualsJson(atributs);
    }

    @Test
    @DisplayName("beforeCreateSave: neteja tipusValors residual fora de DOS_INDICADORS i el preserva en DOS_INDICADORS")
    void beforeCreateSave_sanejaTipusValorsSegonsTipusDades() throws ResourceNotCreatedException {
        EstadisticaGraficWidgetEntity unInd = new EstadisticaGraficWidgetEntity();
        unInd.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.UN_INDICADOR);
        unInd.setTipusValors(es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum.PERCENTAGE);
        EstadisticaGraficWidgetEntity dosInd = new EstadisticaGraficWidgetEntity();
        dosInd.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.DOS_INDICADORS);
        dosInd.setTipusValors(es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum.PERCENTAGE);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        when(atributsVisualsHelper.getAtributsVisualsJson(any())).thenReturn("{}");

        estadisticaGraficWidgetService.beforeCreateSave(unInd, resource, null);
        estadisticaGraficWidgetService.beforeCreateSave(dosInd, resource, null);

        assertThat(unInd.getTipusValors()).isNull();
        assertThat(dosInd.getTipusValors()).isEqualTo(es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum.PERCENTAGE);
    }

    @Test
    @DisplayName("beforeCreateSave: llança ResourceNotCreatedException quan falla la conversió JSON")
    void beforeCreateSave_quanFallaConversio_llancaExcepcioCreacio() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        resource.setAtributsVisuals(new AtributsVisualsGrafic());

        when(atributsVisualsHelper.getAtributsVisualsJson(any())).thenThrow(new RuntimeException("Error de serialització"));

        // Act & Assert
        assertThatThrownBy(() -> estadisticaGraficWidgetService.beforeCreateSave(entity, resource, null))
            .isInstanceOf(ResourceNotCreatedException.class)
            .hasMessageContaining("Error convertint atributs visuals a JSON");
    }

    // ========================================================================
    // 2. TESTOS PER A beforeUpdateSave
    // ========================================================================

    @Test
    @DisplayName("beforeUpdateSave: converteix atributs visuals a JSON correctament")
    void beforeUpdateSave_quanEsValid_llavorsConverteixJson() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        AtributsVisualsGrafic atributs = new AtributsVisualsGrafic();
        resource.setAtributsVisuals(atributs);

        when(atributsVisualsHelper.getAtributsVisualsJson(atributs)).thenReturn("{\"test\":\"value\"}");

        // Act
        estadisticaGraficWidgetService.beforeUpdateSave(entity, resource, null);

        // Assert
        assertThat(entity.getAtributsVisualsJson()).isEqualTo("{\"test\":\"value\"}");
        verify(atributsVisualsHelper, times(1)).getAtributsVisualsJson(atributs);
    }

    @Test
    @DisplayName("beforeUpdateSave: neteja tipusValors, descomposicioDimensio, agruparPerDimensio i tempsAgrupacio residuals")
    void beforeUpdateSave_quanNoEsDosIndicadors_netejaTipusValors() {
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        entity.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.GAUGE_CHART);
        entity.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.UN_INDICADOR);
        entity.setTipusValors(es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum.PERCENTAGE);
        entity.setDescomposicioDimensio(new es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioEntity());
        entity.setAgruparPerDimensioDescomposicio(true);
        entity.setTempsAgrupacio(es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat.MES);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        when(atributsVisualsHelper.getAtributsVisualsJson(any())).thenReturn("{}");

        estadisticaGraficWidgetService.beforeUpdateSave(entity, resource, null);

        assertThat(entity.getTipusValors()).isNull();
        assertThat(entity.getDescomposicioDimensio()).isNull();
        assertThat(entity.getAgruparPerDimensioDescomposicio()).isNull();
        assertThat(entity.getTempsAgrupacio()).isNull();
    }

    @Test
    @DisplayName("beforeUpdateSave: llança ResourceNotUpdatedException quan falla la conversió JSON")
    void beforeUpdateSave_quanFallaConversio_llancaExcepcioActualitzacio() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        resource.setAtributsVisuals(new AtributsVisualsGrafic());

        when(atributsVisualsHelper.getAtributsVisualsJson(any())).thenThrow(new RuntimeException("Error de serialització"));

        // Act & Assert
        assertThatThrownBy(() -> estadisticaGraficWidgetService.beforeUpdateSave(entity, resource, null))
            .isInstanceOf(ResourceNotUpdatedException.class)
            .hasMessageContaining("Error convertint atributs visuals a JSON");
    }

    // ========================================================================
    // 3. TESTOS PER A afterCreateSave i afterUpdateSave
    // ========================================================================

    @Test
    @DisplayName("afterCreateSave: crida als helpers per actualitzar columnes i dimensions")
    void afterCreateSave_quanEsValid_llavorsCridaHelpers() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();

        // Act
        estadisticaGraficWidgetService.afterCreateSave(entity, resource, null, false);

        // Assert
        verify(estadisticaGraficWidgetHelper, times(1)).upsertColumnes(entity, resource);
        verify(estadisticaWidgetHelper, times(1)).upsertDimensionsValors(entity, resource);
        verify(estadisticaWidgetHelper, never()).clearDashboardWidgetCacheByWidget(anyLong());
    }

    @Test
    @DisplayName("afterUpdateSave: crida als helpers per actualitzar columnes, dimensions i netejar cache")
    void afterUpdateSave_quanEsValid_llavorsCridaHelpersINetejaCache() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(42L);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();

        // Act
        estadisticaGraficWidgetService.afterUpdateSave(entity, resource, null, false);

        // Assert
        verify(estadisticaGraficWidgetHelper, times(1)).upsertColumnes(entity, resource);
        verify(estadisticaWidgetHelper, times(1)).upsertDimensionsValors(entity, resource);
        verify(estadisticaWidgetHelper, times(1)).clearDashboardWidgetCacheByWidget(42L);
    }

    // ========================================================================
    // 4. TESTOS PER A afterConversion i completeResource
    // ========================================================================

    @Test
    @DisplayName("afterConversion: assigna atributs visuals i crida als helpers de conversió")
    void afterConversion_quanEsValid_llavorsAssignaAtributsICridaHelpers() {
        // Arrange
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        AtributsVisualsGrafic atributs = new AtributsVisualsGrafic();

        when(atributsVisualsHelper.getAtributsVisuals(entity)).thenReturn(atributs);

        // Act
        estadisticaGraficWidgetService.afterConversion(entity, resource);

        // Assert
        verify(estadisticaGraficWidgetHelper, times(1)).afterCoversionGetColumnes(entity, resource);
        verify(estadisticaWidgetHelper, times(1)).afterConversionGetDimensions(entity, resource);
        verify(estadisticaWidgetHelper, times(1)).afterConversionGetAppNom(entity, resource);
        verify(atributsVisualsHelper, times(1)).getAtributsVisuals(entity);
        assertThat(resource.getAtributsVisuals()).isSameAs(atributs);
    }

    @Test
    @DisplayName("completeResource: estableix l'appId a partir de l'aplicació")
    void completeResource_quanEsValid_llavorsEstableixAppId() {
        // Arrange
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        ResourceReference aplicacio = new ResourceReference();
        aplicacio.setId(99L);
        resource.setAplicacio(aplicacio);

        // Act
        estadisticaGraficWidgetService.completeResource(resource);

        // Assert
        assertThat(resource.getAppId()).isEqualTo(99L);
    }

    // ========================================================================
    // 5. TESTOS PER A onChange
    // ========================================================================

    @Test
    @DisplayName("onChange: retorna canvis quan el camp aplicacio canvia i hi ha indicadorsInfo")
    void onChange_quanAplicacioCanviaIAmbIndicadorsInfo_llavorsRetornaCanvis() throws ResourceFieldNotFoundException, AnswerRequiredException {
        // Arrange
        Long id = 1L;
        EstadisticaGraficWidget previous = new EstadisticaGraficWidget();
        ResourceReference oldAplicacio = new ResourceReference();
        oldAplicacio.setId(1L);
        previous.setAplicacio(oldAplicacio);

        IndicadorTaula ind1 = new IndicadorTaula();
        ind1.setIndicador(ResourceReference.toResourceReference(10L, "Ind1"));
        previous.setIndicadorsInfo(Arrays.asList(ind1));

        ResourceReference newAplicacio = new ResourceReference();
        newAplicacio.setId(2L);

        // Act
        Map<String, Object> changes = estadisticaGraficWidgetService.onChange(id, previous, WidgetBaseResource.Fields.aplicacio, newAplicacio, new HashMap<>());

        // Assert
        assertThat(changes).containsEntry(WidgetBaseResource.Fields.dimensionsValor, null);
        assertThat(changes).containsEntry(EstadisticaGraficWidget.Fields.indicador, null);
        assertThat(changes).containsEntry(EstadisticaGraficWidget.Fields.indicadorMax, null);
        assertThat(changes).containsEntry(EstadisticaGraficWidget.Fields.descomposicioDimensio, null);

        @SuppressWarnings("unchecked")
        List<IndicadorTaula> indicadorsInfo = (List<IndicadorTaula>) changes.get(EstadisticaGraficWidget.Fields.indicadorsInfo);
        assertThat(indicadorsInfo).hasSize(1);
        assertThat(indicadorsInfo.get(0).getIndicador()).isNull();

        assertThat(changes).containsEntry(EstadisticaGraficWidget.Fields.indicadorsInfo + ".0." + IndicadorTaula.Fields.indicador, null);
    }

    @Test
    @DisplayName("onChange: retorna canvis quan el camp aplicacio canvia però indicadorsInfo és null")
    void onChange_quanAplicacioCanviaISenseIndicadorsInfo_llavorsRetornaCanvisSenseIndicadors() throws ResourceFieldNotFoundException, AnswerRequiredException {
        // Arrange
        Long id = 1L;
        EstadisticaGraficWidget previous = new EstadisticaGraficWidget();
        ResourceReference oldAplicacio = new ResourceReference();
        oldAplicacio.setId(1L);
        previous.setAplicacio(oldAplicacio);
        previous.setIndicadorsInfo(null);

        ResourceReference newAplicacio = new ResourceReference();
        newAplicacio.setId(2L);

        // Act
        Map<String, Object> changes = estadisticaGraficWidgetService.onChange(id, previous, WidgetBaseResource.Fields.aplicacio, newAplicacio, new HashMap<>());

        // Assert
        assertThat(changes).containsEntry(WidgetBaseResource.Fields.dimensionsValor, null);
        assertThat(changes).doesNotContainKey(EstadisticaGraficWidget.Fields.indicadorsInfo);
    }

    @Test
    @DisplayName("onChange: retorna mapa buit quan el camp no és aplicacio")
    void onChange_quanCampNoEsAplicacio_llavorsRetornaMapaBuit() throws ResourceFieldNotFoundException, AnswerRequiredException {
        // Arrange
        Long id = 1L;
        EstadisticaGraficWidget previous = new EstadisticaGraficWidget();

        // Act
        Map<String, Object> changes = estadisticaGraficWidgetService.onChange(id, previous, "altreCamp", "valor", new HashMap<>());

        // Assert
        assertThat(changes).isEmpty();
    }

    @Test
    @DisplayName("onChange: retorna mapa buit quan el valor d'aplicacio no ha canviat")
    void onChange_quanAplicacioNoCanvia_llavorsRetornaMapaBuit() throws ResourceFieldNotFoundException, AnswerRequiredException {
        // Arrange
        Long id = 1L;
        EstadisticaGraficWidget previous = new EstadisticaGraficWidget();
        ResourceReference aplicacio = new ResourceReference();
        aplicacio.setId(1L);
        previous.setAplicacio(aplicacio);

        // Act
        Map<String, Object> changes = estadisticaGraficWidgetService.onChange(id, previous, WidgetBaseResource.Fields.aplicacio, aplicacio, new HashMap<>());

        // Assert
        assertThat(changes).isEmpty();
    }

    // ========================================================================
    // 6. TESTOS PER A additionalSpringFilter
    // ========================================================================

    @Test
    @DisplayName("additionalSpringFilter: delega en DashboardPermisosHelper.buildWidgetFilter")
    void additionalSpringFilter_delegaEnDashboardPermisosHelper() {
        String[] namedQueries = new String[]{WidgetBaseResource.FILTER_BY_ENTORN_NAMEDFILTER + "1"};
        when(dashboardPermisosHelper.buildWidgetFilter("original", namedQueries)).thenReturn("filtrat");

        String result = estadisticaGraficWidgetService.additionalSpringFilter("original", namedQueries, false);

        assertThat(result).isEqualTo("filtrat");
        verify(dashboardPermisosHelper).buildWidgetFilter("original", namedQueries);
    }

    // ========================================================================
    // 7. TESTOS PER A namedQueryToSpecification
    // ========================================================================

    @Test
    @DisplayName("namedQueryToSpecification: delega en EstadisticaWidgetHelper.namedQueryToSpecification")
    @SuppressWarnings({"rawtypes", "unchecked"})
    void namedQueryToSpecification_delegaEnEstadisticaWidgetHelper() {
        String namedFilter = WidgetBaseResource.FILTER_NOT_IN_DASHBOARD_NAMEDFILTER + "10";
        org.springframework.data.jpa.domain.Specification mockSpec = org.mockito.Mockito.mock(org.springframework.data.jpa.domain.Specification.class);
        org.mockito.Mockito.doReturn(mockSpec).when(estadisticaWidgetHelper).namedQueryToSpecification(namedFilter);

        org.springframework.data.jpa.domain.Specification<EstadisticaGraficWidgetEntity> result = estadisticaGraficWidgetService.namedQueryToSpecification(namedFilter);

        assertThat(result).isSameAs(mockSpec);
        verify(estadisticaWidgetHelper).namedQueryToSpecification(namedFilter);
    }

    // ========================================================================
    // 8. TESTOS PER A PERMISOS (beforeCreateEntity, beforeUpdateEntity, beforeDelete)
    // ========================================================================

    @Test
    @DisplayName("beforeCreateEntity: verifica permisos de creació per a l'app")
    void beforeCreateEntity_verificaPermisosCreacio() {
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        resource.setAppId(10L);

        estadisticaGraficWidgetService.beforeCreateEntity(new EstadisticaGraficWidgetEntity(), resource, null);

        verify(dashboardPermisosHelper).checkCanCreateWidget(eq(10L), any());
    }

    @Test
    @DisplayName("beforeCreateEntity: llança AccessDeniedException si no té permisos")
    void beforeCreateEntity_quanSensePermisos_llancaAccessDeniedException() {
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        resource.setAppId(10L);
        doThrow(new AccessDeniedException("Sense permisos"))
                .when(dashboardPermisosHelper).checkCanCreateWidget(eq(10L), any());

        assertThatThrownBy(() -> estadisticaGraficWidgetService.beforeCreateEntity(new EstadisticaGraficWidgetEntity(), resource, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("beforeUpdateEntity: verifica permisos de disseny per al widget")
    void beforeUpdateEntity_verificaPermisosDisseny() {
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        entity.setAppId(10L);
        EstadisticaGraficWidget resource = new EstadisticaGraficWidget();
        resource.setAppId(10L);

        estadisticaGraficWidgetService.beforeUpdateEntity(entity, resource, null);

        verify(dashboardPermisosHelper).checkCanDesignWidget(eq(entity), any());
    }

    @Test
    @DisplayName("beforeUpdateEntity: llança AccessDeniedException si no té permisos de disseny")
    void beforeUpdateEntity_quanSensePermisos_llancaAccessDeniedException() {
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        doThrow(new AccessDeniedException("Sense permisos"))
                .when(dashboardPermisosHelper).checkCanDesignWidget(eq(entity), any());

        assertThatThrownBy(() -> estadisticaGraficWidgetService.beforeUpdateEntity(entity, new EstadisticaGraficWidget(), null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("beforeDelete: verifica permisos d'eliminació per al widget")
    void beforeDelete_verificaPermisosDisseny() {
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);

        estadisticaGraficWidgetService.beforeDelete(entity, null);

        verify(dashboardPermisosHelper).checkCanDeleteWidget(eq(entity), any());
    }

    @Test
    @DisplayName("beforeDelete: llança AccessDeniedException si no té permisos d'eliminació")
    void beforeDelete_quanSensePermisos_llancaAccessDeniedException() {
        EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
        entity.setId(1L);
        doThrow(new AccessDeniedException("Sense permisos"))
                .when(dashboardPermisosHelper).checkCanDeleteWidget(eq(entity), any());

        assertThatThrownBy(() -> estadisticaGraficWidgetService.beforeDelete(entity, null))
                .isInstanceOf(AccessDeniedException.class);
    }
}
