package es.caib.comanda.estadistica.logic.mapper;

import es.caib.comanda.client.model.App;
import es.caib.comanda.client.model.Entorn;
import es.caib.comanda.client.model.EntornApp;
import es.caib.comanda.estadistica.logic.helper.AtributsVisualsHelper;
import es.caib.comanda.estadistica.logic.helper.EstadisticaClientHelper;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsGrafic;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsSimple;
import es.caib.comanda.estadistica.logic.intf.model.atributsvisuals.AtributsVisualsTaula;
import es.caib.comanda.estadistica.logic.intf.model.export.*;
import es.caib.comanda.estadistica.logic.intf.model.widget.WidgetTipus;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioValorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.logic.intf.model.paleta.PaletteRole;
import es.caib.comanda.estadistica.persist.entity.paleta.PaletaColorEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.PaletaEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.PlantillaEntity;
import es.caib.comanda.estadistica.persist.entity.paleta.WidgetStylePropertyEntity;
import es.caib.comanda.estadistica.persist.entity.widget.*;
import es.caib.comanda.estadistica.persist.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardExportMapperTest {

    private DashboardExportMapper mapper;

    @Mock
    private EstadisticaClientHelper estadisticaClientHelper;

    @Mock
    private AtributsVisualsHelper atributsVisualsHelper;

    @Mock
    private IndicadorRepository indicadorRepository;

    @Mock
    private DimensioRepository dimensioRepository;

    @Mock
    private DimensioValorRepository dimensioValorRepository;

    private Entorn entorn = new Entorn(10L, "ENTORN001", null);
    private App app = new App();
    private EntornApp entornApp = new EntornApp();
    private DimensioEntity dimensio = new DimensioEntity();

    @BeforeEach
    void setUp() {
        mapper = Mappers.getMapper(DashboardExportMapper.class);

        ReflectionTestUtils.setField(app, "id", 20L);
        ReflectionTestUtils.setField(app, "codi", "APP001");
        entornApp.setId(30L);
        dimensio.setCodi("DIM001");

        lenient().when(estadisticaClientHelper.entornById(10L)).thenReturn(entorn);
        lenient().when(estadisticaClientHelper.appFindById(20L)).thenReturn(app);

        lenient().when(estadisticaClientHelper.entornByCodi("ENTORN001")).thenReturn(entorn);
        lenient().when(estadisticaClientHelper.appFindByCodi("APP001")).thenReturn(app);

        lenient().when(estadisticaClientHelper.entornAppFindByAppAndEntorn(20L, 10L)).thenReturn(entornApp);
        lenient().when(dimensioRepository.findByCodiAndEntornAppId("DIM001", 30L)).thenReturn(Optional.of(dimensio));
    }

    // ============================================================================
    // TESTS DE CONVERSIÓN: Entity → Export
    // ============================================================================

    @Test
    void testToDashboardExport_Success() {
        // Given
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        entity.setTitol("Dashboard Test");
        entity.setEntornId(entorn.getId());
        entity.setAppId(app.getId());
        entity.setColorFonsClar("#111111");
        entity.setColorFonsFosc("#222222");

        PlantillaEntity plantilla = new PlantillaEntity();
        plantilla.setNom("Plantilla Test");
        entity.setPlantilla(plantilla);

        // When
        DashboardExport result = mapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertEquals("Dashboard Test", result.getTitol());
        assertEquals("ENTORN001", result.getEntornCodi());
        assertEquals("APP001", result.getAppCodi());
        assertEquals("Plantilla Test", result.getPlantilla().getNom());
        assertEquals("#111111", result.getColorFonsClar());
        assertEquals("#222222", result.getColorFonsFosc());

        verify(estadisticaClientHelper).entornById(10L);
        verify(estadisticaClientHelper).appFindById(20L);
    }

    @Test
    void testToDashboardExport_NullEntity() {
        // When
        DashboardExport result = mapper.toDashboardExport((DashboardEntity) null, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNull(result);
    }

    @Test
    void testToDashboardExport_NullEntornId() {
        // Given
        DashboardEntity entity = new DashboardEntity();
        entity.setEntornId(null);

        // When
        DashboardExport result = mapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertNull(result.getEntornCodi());
        verify(estadisticaClientHelper, never()).entornById(anyLong());
    }

    @Test
    void testToDashboardExport_EntornNotFound() {
        // Given
        DashboardEntity entity = new DashboardEntity();
        entity.setEntornId(99L);

        when(estadisticaClientHelper.entornById(99L)).thenReturn(null);

        // When
        DashboardExport result = mapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertNull(result.getEntornCodi());
    }

    @Test
    void testToDashboardExportList_Success() {
        // Given
        DashboardEntity entity1 = new DashboardEntity();
        entity1.setId(1L);
        entity1.setTitol("Dashboard 1");

        DashboardEntity entity2 = new DashboardEntity();
        entity2.setId(2L);
        entity2.setTitol("Dashboard 2");

        List<DashboardEntity> entities = Arrays.asList(entity1, entity2);

        // When
        List<DashboardExport> result = mapper.toDashboardExport(entities, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("Dashboard 1", result.get(0).getTitol());
        assertEquals("Dashboard 2", result.get(1).getTitol());
    }

    @Test
    void testToDashboardExportList_Null() {
        // When
        List<DashboardExport> result = mapper.toDashboardExport((List<DashboardEntity>) null, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNull(result);
    }

    @Test
    void testToDashboardItemExport_SimpleWidget() {
        // Given
        DashboardItemEntity itemEntity = new DashboardItemEntity();
        itemEntity.setId(1L);
        itemEntity.setEntornId(entorn.getId());

        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setAppId(app.getId());
        itemEntity.setWidget(widget);

        AtributsVisualsSimple atributs = new AtributsVisualsSimple();

        when(atributsVisualsHelper.getAtributsVisuals(widget)).thenReturn(atributs);

        // When
        DashboardItemExport result = mapper.toDashboardItemExport(itemEntity, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertEquals(entorn.getCodi(), result.getEntornCodi());
        assertEquals(app.getCodi(), result.getAppCodi());
        assertNotNull(result.getWidget());
        assertInstanceOf(EstadisticaSimpleWidgetExport.class, result.getWidget());
        assertEquals(WidgetTipus.SIMPLE, result.getWidget().getTipus());
    }

    @Test
    void testToWidgetExport_GraficWidget() {
        // Given
        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setId(1L);

        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("DIM001");
        widget.setDescomposicioDimensio(dimensio);

        AtributsVisualsGrafic atributs = new AtributsVisualsGrafic();
        when(atributsVisualsHelper.getAtributsVisuals(widget)).thenReturn(atributs);

        // When
        EstadisticaWidgetExport result = mapper.toWidgetExport(widget, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertInstanceOf(EstadisticaGraficWidgetExport.class, result);
        EstadisticaGraficWidgetExport graficExport = (EstadisticaGraficWidgetExport) result;
        assertEquals(WidgetTipus.GRAFIC, graficExport.getTipus());
        assertEquals(dimensio.getCodi(), graficExport.getDescomposicioDimensioCodi());
        assertEquals(atributs, graficExport.getAtributsVisuals());
    }

    @Test
    void testToWidgetExport_TaulaWidget() {
        // Given
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setId(1L);
        widget.setAmagarFilesZero(true);
        widget.setColumnaOrdenacio(0);
        widget.setDireccioOrdenacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum.DESC);
        widget.setLimitResultats(15);

        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("DIM002");
        widget.setDimensioAgrupacio(dimensio);

        AtributsVisualsTaula atributs = new AtributsVisualsTaula();
        when(atributsVisualsHelper.getAtributsVisuals(widget)).thenReturn(atributs);

        // When
        EstadisticaWidgetExport result = mapper.toWidgetExport(widget, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertInstanceOf(EstadisticaTaulaWidgetExport.class, result);
        EstadisticaTaulaWidgetExport taulaExport = (EstadisticaTaulaWidgetExport) result;
        assertEquals(WidgetTipus.TAULA, taulaExport.getTipus());
        assertEquals(dimensio.getCodi(), taulaExport.getDimensioAgrupacioCodi());
        assertEquals(atributs, taulaExport.getAtributsVisuals());
        assertEquals(Boolean.TRUE, taulaExport.getAmagarFilesZero());
        assertEquals(0, taulaExport.getColumnaOrdenacio());
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum.DESC, taulaExport.getDireccioOrdenacio());
        assertEquals(15, taulaExport.getLimitResultats());
    }

    @Test
    void testToWidgetExport_TaulaWidget_NullDimensioAgrupacio() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setId(2L);
        widget.setDimensioAgrupacio(null);

        AtributsVisualsTaula atributs = new AtributsVisualsTaula();
        when(atributsVisualsHelper.getAtributsVisuals(widget)).thenReturn(atributs);

        EstadisticaWidgetExport result = mapper.toWidgetExport(widget, atributsVisualsHelper);

        assertNotNull(result);
        assertInstanceOf(EstadisticaTaulaWidgetExport.class, result);
        EstadisticaTaulaWidgetExport taulaExport = (EstadisticaTaulaWidgetExport) result;
        assertEquals(WidgetTipus.TAULA, taulaExport.getTipus());
        assertNull(taulaExport.getDimensioAgrupacioCodi());
    }

    @Test
    void testToWidgetExport_Null() {
        // When
        EstadisticaWidgetExport result = mapper.toWidgetExport(null, atributsVisualsHelper);

        // Then
        assertNull(result);
    }

    @Test
    void testToDimensioValorExport_Success() {
        // Given
        DimensioValorEntity entity = new DimensioValorEntity();
        entity.setId(1L);
        entity.setValor("Valor Test");

        DimensioEntity dimensio = new DimensioEntity();
        dimensio.setCodi("DIM001");
        entity.setDimensio(dimensio);

        // When
        DimensioValorExport result = mapper.toDimensioValorExport(entity);

        // Then
        assertNotNull(result);
        assertEquals(entity.getValor(), result.getValor());
        assertEquals(dimensio.getCodi(), result.getDimensioCodi());
    }

    @Test
    void testToIndicadorTaulaExport_Success() {
        // Given
        IndicadorTaulaEntity entity = new IndicadorTaulaEntity();
        entity.setId(1L);

        IndicadorEntity indicador = new IndicadorEntity();
        indicador.setCodi("IND001");
        entity.setIndicador(indicador);

        // When
        IndicadorTaulaExport result = mapper.toIndicadorTaulaExport(entity);

        // Then
        assertNotNull(result);
        assertEquals(indicador.getCodi(), result.getIndicadorCodi());
    }

    @Test
    void testToIndicadorExport_Formula() {
        // Given
        IndicadorEntity component = new IndicadorEntity();
        component.setCodi("COMP");

        es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity terme =
                new es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity();
        terme.setIndicadorComponent(component);
        terme.setOperador(es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum.SUMA);
        terme.setOrdre(0);

        IndicadorEntity comptadorPerMitjana = new IndicadorEntity();
        comptadorPerMitjana.setCodi("COMPTADOR");

        IndicadorEntity indicador = new IndicadorEntity();
        indicador.setCodi("FORM");
        indicador.setNom("Formula");
        indicador.setEntornAppId(30L);
        indicador.setTipus(es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus.FORMULA);
        indicador.setIndicadorComptadorPerMitjana(comptadorPerMitjana);
        indicador.setFormula(List.of(terme));

        when(estadisticaClientHelper.entornAppFindById(30L)).thenReturn(entornApp);
        entornApp.setEntorn(new es.caib.comanda.client.model.EntornRef(10L, "Entorn"));
        entornApp.setApp(new es.caib.comanda.client.model.AppRef(20L, "App"));

        // When
        IndicadorExport result = mapper.toIndicadorExport(indicador, estadisticaClientHelper);

        // Then
        assertNotNull(result);
        assertEquals("FORM", result.getCodi());
        assertEquals("ENTORN001", result.getEntornCodi());
        assertEquals("APP001", result.getAppCodi());
        assertEquals("COMPTADOR", result.getIndicadorComptadorPerMitjanaCodi());
        assertEquals(1, result.getFormula().size());
        assertEquals("COMP", result.getFormula().get(0).getIndicadorComponentCodi());
    }

    @Test
    void testToIndicadorExport_EntornAppInexistent() {
        // Given
        IndicadorEntity indicador = new IndicadorEntity();
        indicador.setCodi("IND1");
        indicador.setEntornAppId(99L);

        when(estadisticaClientHelper.entornAppFindById(99L)).thenReturn(null);

        // When
        IndicadorExport result = mapper.toIndicadorExport(indicador, estadisticaClientHelper);

        // Then
        assertNotNull(result);
        assertNull(result.getEntornCodi());
        assertNull(result.getAppCodi());
    }

    // ============================================================================
    // TESTS DE CONVERSIÓN INVERSA: Export → Entity
    // ============================================================================

    @Test
    void testToDashboardEntity_Success() {
        // Given
        DashboardExport export = new DashboardExport();
        export.setTitol("Dashboard Test");
        export.setEntornCodi(entorn.getCodi());
        export.setAppCodi(app.getCodi());
        export.setColorFonsClar("#111111");
        export.setColorFonsFosc("#222222");

        PlantillaExport plantillaExport = new PlantillaExport();
        plantillaExport.setNom("Plantilla Test");
        export.setPlantilla(plantillaExport);

        // When
        DashboardEntity result = mapper.toDashboardEntity(export, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertEquals(export.getTitol(), result.getTitol());
        assertEquals(entorn.getId(), result.getEntornId());
        assertEquals(app.getId(), result.getAppId());
        assertEquals("Plantilla Test", result.getPlantilla().getNom());
        assertEquals("#111111", result.getColorFonsClar());
        assertEquals("#222222", result.getColorFonsFosc());
    }

    @Test
    void testToDashboardEntity_NullCodi() {
        // Given
        DashboardExport export = new DashboardExport();
        export.setEntornCodi(null);
        export.setAppCodi(null);

        // When
        DashboardEntity result = mapper.toDashboardEntity(export, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertNull(result.getEntornId());
        assertNull(result.getAppId());
        verify(estadisticaClientHelper, never()).entornByCodi(anyString());
        verify(estadisticaClientHelper, never()).appFindByCodi(anyString());
    }

    @Test
    void testToDashboardEntity_NotFound() {
        // Given
        DashboardExport export = new DashboardExport();
        export.setEntornCodi("INVALID");
        export.setAppCodi("INVALID");

        when(estadisticaClientHelper.entornByCodi("INVALID")).thenReturn(null);
        when(estadisticaClientHelper.appFindByCodi("INVALID")).thenReturn(null);

        // When
        DashboardEntity result = mapper.toDashboardEntity(export, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertNull(result.getEntornId());
        assertNull(result.getAppId());
    }

    @Test
    void testToWidgetEntity_SimpleWidget() {
        // Given
        DashboardItemExport itemExport = new DashboardItemExport();
        itemExport.setEntornCodi(entorn.getCodi());
        itemExport.setAppCodi(app.getCodi());

        EstadisticaSimpleWidgetExport widgetExport = new EstadisticaSimpleWidgetExport();
        AtributsVisualsSimple atributs = new AtributsVisualsSimple();
        widgetExport.setAtributsVisuals(atributs);
        itemExport.setWidget(widgetExport);

        when(atributsVisualsHelper.getAtributsVisualsJson(atributs)).thenReturn("{\"test\":true}");

        // When
        EstadisticaWidgetEntity result = mapper.toWidgetEntity(itemExport, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertInstanceOf(EstadisticaSimpleWidgetEntity.class, result);
        assertEquals(app.getId(), result.getAppId());
        assertEquals("{\"test\":true}", result.getAtributsVisualsJson());
    }

    @Test
    void testToWidgetEntity_GraficWidget() {
        // Given
        DashboardItemExport itemExport = new DashboardItemExport();
        itemExport.setEntornCodi(entorn.getCodi());
        itemExport.setAppCodi(app.getCodi());

        EstadisticaGraficWidgetExport widgetExport = new EstadisticaGraficWidgetExport();
        widgetExport.setDescomposicioDimensioCodi(dimensio.getCodi());
        AtributsVisualsGrafic atributs = new AtributsVisualsGrafic();
        widgetExport.setAtributsVisuals(atributs);
        itemExport.setWidget(widgetExport);

        when(atributsVisualsHelper.getAtributsVisualsJson(atributs)).thenReturn("{\"grafic\":true}");

        // When
        EstadisticaWidgetEntity result = mapper.toWidgetEntity(itemExport, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertInstanceOf(EstadisticaGraficWidgetEntity.class, result);
        EstadisticaGraficWidgetEntity graficEntity = (EstadisticaGraficWidgetEntity) result;
        assertEquals(app.getId(), graficEntity.getAppId());
        assertEquals(dimensio, graficEntity.getDescomposicioDimensio());
        assertEquals("{\"grafic\":true}", graficEntity.getAtributsVisualsJson());
    }

    @Test
    void testToWidgetEntity_TaulaWidget() {
        // Given
        DashboardItemExport itemExport = new DashboardItemExport();
        itemExport.setEntornCodi(entorn.getCodi());
        itemExport.setAppCodi(app.getCodi());

        EstadisticaTaulaWidgetExport widgetExport = new EstadisticaTaulaWidgetExport();
        widgetExport.setDimensioAgrupacioCodi(dimensio.getCodi());
        widgetExport.setAmagarFilesZero(true);
        widgetExport.setColumnaOrdenacio(1);
        widgetExport.setDireccioOrdenacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum.ASC);
        widgetExport.setLimitResultats(20);
        AtributsVisualsTaula atributs = new AtributsVisualsTaula();
        widgetExport.setAtributsVisuals(atributs);
        itemExport.setWidget(widgetExport);

        when(atributsVisualsHelper.getAtributsVisualsJson(atributs)).thenReturn("{\"taula\":true}");

        // When
        EstadisticaWidgetEntity result = mapper.toWidgetEntity(itemExport, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertInstanceOf(EstadisticaTaulaWidgetEntity.class, result);
        EstadisticaTaulaWidgetEntity taulaEntity = (EstadisticaTaulaWidgetEntity) result;
        assertEquals(app.getId(), taulaEntity.getAppId());
        assertEquals(dimensio, taulaEntity.getDimensioAgrupacio());
        assertEquals("{\"taula\":true}", taulaEntity.getAtributsVisualsJson());
        assertEquals(Boolean.TRUE, taulaEntity.getAmagarFilesZero());
        assertEquals(1, taulaEntity.getColumnaOrdenacio());
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum.ASC, taulaEntity.getDireccioOrdenacio());
        assertEquals(20, taulaEntity.getLimitResultats());
    }

    @Test
    void testToWidgetEntity_TaulaWidgetSenseAmagarFilesZero_posaFalsePerDefecte() {
        DashboardItemExport itemExport = new DashboardItemExport();
        itemExport.setEntornCodi(entorn.getCodi());
        itemExport.setAppCodi(app.getCodi());

        EstadisticaTaulaWidgetExport widgetExport = new EstadisticaTaulaWidgetExport();
        widgetExport.setDimensioAgrupacioCodi(dimensio.getCodi());
        widgetExport.setAmagarFilesZero(null);
        itemExport.setWidget(widgetExport);

        EstadisticaWidgetEntity result = mapper.toWidgetEntity(itemExport, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        assertInstanceOf(EstadisticaTaulaWidgetEntity.class, result);
        assertEquals(Boolean.FALSE, ((EstadisticaTaulaWidgetEntity) result).getAmagarFilesZero());
    }

    @Test
    void testToWidgetEntity_Null() {
        // When
        EstadisticaWidgetEntity result = mapper.toWidgetEntity(null, estadisticaClientHelper, atributsVisualsHelper,
                indicadorRepository, dimensioRepository, dimensioValorRepository);

        // Then
        assertNull(result);
    }

    @Test
    void testToDimensioEntity_Success() {
        // When
        DimensioEntity result = mapper.toDimensioEntity(dimensio.getCodi(), entornApp.getId(), dimensioRepository);

        // Then
        assertNotNull(result);
        assertEquals(dimensio, result);
    }

    @Test
    void testToDimensioEntity_NullCodi() {
        // When
        DimensioEntity result = mapper.toDimensioEntity(null, 30L, dimensioRepository);

        // Then
        assertNull(result);
        verify(dimensioRepository, never()).findByCodiAndEntornAppId(anyString(), anyLong());
    }

    @Test
    void testToDimensioEntity_NotFound() {
        // Given
        when(dimensioRepository.findByCodiAndEntornAppId("INVALID", 30L)).thenReturn(Optional.empty());

        // When
        DimensioEntity result = mapper.toDimensioEntity("INVALID", 30L, dimensioRepository);

        // Then
        assertNull(result);
    }

    @Test
    void testToIndicadorEntity_Success() {
        // Given
        IndicadorTaulaExport export = new IndicadorTaulaExport();
        export.setIndicadorCodi("IND001");

        IndicadorEntity indicador = new IndicadorEntity();
        indicador.setCodi("IND001");

        when(indicadorRepository.findByCodiAndEntornAppId("IND001", 30L)).thenReturn(Optional.of(indicador));

        // When
        IndicadorEntity result = mapper.toIndicadorEntity(export, 30L, indicadorRepository);

        // Then
        assertNotNull(result);
        assertEquals(indicador, result);
    }

    @Test
    void testToIndicadorEntity_Null() {
        // When
        IndicadorEntity result = mapper.toIndicadorEntity(null, 30L, indicadorRepository);

        // Then
        assertNull(result);
    }

    @Test
    void testToDimensioValorEntity_Success() {
        // Given
        DimensioValorExport export = new DimensioValorExport();
        export.setDimensioCodi(dimensio.getCodi());
        export.setValor("Valor Test");

        DimensioValorEntity valor = new DimensioValorEntity();
        valor.setValor("Valor Test");

        when(dimensioValorRepository.findByDimensioAndValor(dimensio, export.getValor())).thenReturn(Optional.of(valor));

        // When
        DimensioValorEntity result = mapper.toDimensioValorEntity(export, 30L, dimensioRepository, dimensioValorRepository);

        // Then
        assertNotNull(result);
        assertEquals("Valor Test", result.getValor());
    }

    @Test
    void testToDimensioValorEntity_DimensioNotFound() {
        // Given
        DimensioValorExport export = new DimensioValorExport();
        export.setDimensioCodi("INVALID");
        export.setValor("Valor Test");

        when(dimensioRepository.findByCodiAndEntornAppId("INVALID", 30L)).thenReturn(Optional.empty());

        // When
        DimensioValorEntity result = mapper.toDimensioValorEntity(export, 30L, dimensioRepository, dimensioValorRepository);

        // Then
        assertNull(result);
        verify(dimensioValorRepository, never()).findByDimensioAndValor(any(), anyString());
    }

    @Test
    void testToDashboardFiltreExport_DimensioType() {
        // Given
        es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity filtreEntity =
                new es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity();
        filtreEntity.setTipus(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO);
        filtreEntity.setDimensioCodi("DIM001");
        filtreEntity.setTitol("Filtre per dimensió");
        filtreEntity.setOrdre(1);
        filtreEntity.setMultiple(true);

        // When
        DashboardFiltreExport result = mapper.toDashboardFiltreExport(filtreEntity);

        // Then
        assertNotNull(result);
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO, result.getTipus());
        assertEquals("DIM001", result.getDimensioCodi());
        assertEquals("Filtre per dimensió", result.getTitol());
        assertEquals(1, result.getOrdre());
        assertTrue(result.isMultiple());
    }

    @Test
    void testToDashboardFiltreExport_PeriodeType() {
        // Given
        es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity filtreEntity =
                new es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity();
        filtreEntity.setTipus(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.PERIODE);
        filtreEntity.setDimensioCodi(null);
        filtreEntity.setTitol("Període");
        filtreEntity.setOrdre(2);
        filtreEntity.setMultiple(false);

        // When
        DashboardFiltreExport result = mapper.toDashboardFiltreExport(filtreEntity);

        // Then
        assertNotNull(result);
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.PERIODE, result.getTipus());
        assertNull(result.getDimensioCodi());
        assertEquals("Període", result.getTitol());
        assertEquals(2, result.getOrdre());
        assertFalse(result.isMultiple());
    }

    @Test
    void testToDashboardFiltreExport_NullEntity() {
        // When
        DashboardFiltreExport result = mapper.toDashboardFiltreExport(null);

        // Then
        assertNull(result);
    }

    @Test
    void testToDashboardFiltreEntity_FromExport() {
        // Given
        DashboardFiltreExport export = new DashboardFiltreExport();
        export.setTipus(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO);
        export.setDimensioCodi("DIM001");
        export.setTitol("Filtre test");
        export.setOrdre(3);
        export.setMultiple(true);

        // When
        es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity result =
                mapper.toDashboardFiltreEntity(export);

        // Then
        assertNotNull(result);
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO, result.getTipus());
        assertEquals("DIM001", result.getDimensioCodi());
        assertEquals("Filtre test", result.getTitol());
        assertEquals(3, result.getOrdre());
        assertTrue(result.isMultiple());
        assertNull(result.getDashboard()); // dashboard is ignored in the mapping
    }

    @Test
    void testToDashboardExport_WithFiltres() {
        // Given
        DashboardEntity entity = new DashboardEntity();
        entity.setId(1L);
        entity.setTitol("Dashboard amb filtres");
        entity.setEntornId(entorn.getId());
        entity.setAppId(app.getId());

        es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity filtre1 =
                new es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity();
        filtre1.setTipus(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO);
        filtre1.setDimensioCodi("DIM001");
        filtre1.setOrdre(1);
        filtre1.setMultiple(true);

        es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity filtre2 =
                new es.caib.comanda.estadistica.persist.entity.dashboard.DashboardFiltreEntity();
        filtre2.setTipus(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.PERIODE);
        filtre2.setOrdre(2);
        filtre2.setMultiple(false);

        entity.setFiltres(Arrays.asList(filtre1, filtre2));

        // When
        DashboardExport result = mapper.toDashboardExport(entity, estadisticaClientHelper, atributsVisualsHelper);

        // Then
        assertNotNull(result);
        assertNotNull(result.getFiltres());
        assertEquals(2, result.getFiltres().size());
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.DIMENSIO, result.getFiltres().get(0).getTipus());
        assertEquals("DIM001", result.getFiltres().get(0).getDimensioCodi());
        assertEquals(es.caib.comanda.estadistica.logic.intf.model.dashboard.DashboardFiltreTipus.PERIODE, result.getFiltres().get(1).getTipus());
        assertNull(result.getFiltres().get(1).getDimensioCodi());
    }

    @Test
    void updateWidgetStylePropertyEntityFromEntity_quanValorsFontNull_llavorsSobreescriuDestiAmbNull() {
        LocalDateTime createdDate = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime lastModDate = LocalDateTime.of(2026, 1, 2, 10, 0);

        PlantillaEntity plantilla = new PlantillaEntity();
        plantilla.setId(10L);

        WidgetStylePropertyEntity target = new WidgetStylePropertyEntity();
        target.setId(100L);
        ReflectionTestUtils.setField(target, "v", 1L);
        target.setPaletteIndex(2);
        target.setScalarValue("#112233");
        target.setPaletteRole(PaletteRole.WIDGET);
        target.setPlantilla(plantilla);
        target.updateCreated("user1", createdDate);
        target.updateLastModified("user1", lastModDate);

        WidgetStylePropertyEntity source = new WidgetStylePropertyEntity();
        source.setId(200L);
        ReflectionTestUtils.setField(source, "v", 2L);
        source.setPaletteIndex(null);
        source.setScalarValue(null);
        source.setPaletteRole(null);
        source.setPlantilla(null);
        source.updateCreated("user2", createdDate.plusDays(1));
        source.updateLastModified("user2", lastModDate.plusDays(1));

        mapper.updateWidgetStylePropertyEntityFromEntity(target, source);

        assertThat(target.getId()).isEqualTo(100L);
        assertThat(ReflectionTestUtils.getField(target, "v")).isEqualTo(1L);
        assertThat(target.getPlantilla()).isSameAs(plantilla);
        assertThat(target.getCreatedBy()).isEqualTo("user1");
        assertThat(target.getCreatedDate()).isEqualTo(createdDate);
        assertThat(target.getLastModifiedBy()).isEqualTo("user1");
        assertThat(target.getLastModifiedDate()).isEqualTo(lastModDate);
        assertThat(target.getPaletteIndex()).isNull();
        assertThat(target.getScalarValue()).isNull();
        assertThat(target.getPaletteRole()).isNull();
    }

    @Test
    void updatePaletaEntityFromEntity_quanDescripcioNull_llavorsSobreescriuDestiAmbNull() {
        LocalDateTime createdDate = LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime lastModDate = LocalDateTime.of(2026, 1, 2, 10, 0);

        PaletaColorEntity color = new PaletaColorEntity();
        color.setPosicio(0);
        color.setValor("#FFFFFF");
        List<PaletaColorEntity> colors = List.of(color);

        PaletaEntity target = new PaletaEntity();
        target.setId(50L);
        ReflectionTestUtils.setField(target, "v", 1L);
        target.setNom("Paleta 1");
        target.setDescripcio("Descripció antiga");
        target.updateCreated("user1", createdDate);
        target.updateLastModified("user1", lastModDate);
        target.setColors(colors);

        PaletaEntity source = new PaletaEntity();
        source.setId(99L);
        ReflectionTestUtils.setField(source, "v", 2L);
        source.setNom("Paleta Modificada");
        source.setDescripcio(null);
        source.updateCreated("user2", createdDate.plusDays(1));
        source.updateLastModified("user2", lastModDate.plusDays(1));
        source.setColors(null);

        mapper.updatePaletaEntityFromEntity(target, source);

        assertThat(target.getId()).isEqualTo(50L);
        assertThat(ReflectionTestUtils.getField(target, "v")).isEqualTo(1L);
        assertThat(target.getNom()).isEqualTo("Paleta 1");
        assertThat(target.getDescripcio()).isNull();
        assertThat(target.getCreatedBy()).isEqualTo("user1");
        assertThat(target.getCreatedDate()).isEqualTo(createdDate);
        assertThat(target.getLastModifiedBy()).isEqualTo("user1");
        assertThat(target.getLastModifiedDate()).isEqualTo(lastModDate);
        assertThat(target.getColors()).isSameAs(colors);
    }

    @Test
    void updatePlantillaEntityFromEntity_quanFontNull_llavorsPreservaCampsHistorics() {
        PlantillaEntity target = new PlantillaEntity();
        target.setId(10L);
        target.setNom("Plantilla Existent");
        target.setMostrarVora(true);
        target.setAmpleVora(2);
        target.setMidaFontTitol("16");
        target.setHeatmapMinValue(0);
        target.setHeatmapMaxValue(100);
        target.setInnerRadius(50);
        target.setPieShowLabels(true);

        PlantillaEntity source = new PlantillaEntity();
        source.setId(20L);
        source.setNom("Plantilla Nova");
        source.setMostrarVora(null);
        source.setAmpleVora(null);
        source.setMidaFontTitol(null);
        source.setHeatmapMinValue(null);
        source.setHeatmapMaxValue(null);
        source.setInnerRadius(null);
        source.setPieShowLabels(null);

        mapper.updatePlantillaEntityFromEntity(target, source);

        // Els camps històrics no s'han d'haver esborrat a null gràcies a IGNORE
        assertThat(target.getId()).isEqualTo(10L);
        assertThat(target.getNom()).isEqualTo("Plantilla Existent");
        assertThat(target.getMostrarVora()).isTrue();
        assertThat(target.getAmpleVora()).isEqualTo(2);
        assertThat(target.getMidaFontTitol()).isEqualTo("16");
        assertThat(target.getHeatmapMinValue()).isEqualTo(0);
        assertThat(target.getHeatmapMaxValue()).isEqualTo(100);
        assertThat(target.getInnerRadius()).isEqualTo(50);
        assertThat(target.getPieShowLabels()).isTrue();
    }

    @Test
    void toGraficWidgetEntity_ambIndicadorInfoLegacy_elPlegaAIndicadorsInfoSenseDuplicar() {
        IndicadorEntity indVal = new IndicadorEntity();
        indVal.setCodi("VAL_IND");
        IndicadorEntity indMax = new IndicadorEntity();
        indMax.setCodi("MAX_IND");
        when(indicadorRepository.findByCodiAndEntornAppId("VAL_IND", 30L)).thenReturn(Optional.of(indVal));
        when(indicadorRepository.findByCodiAndEntornAppId("MAX_IND", 30L)).thenReturn(Optional.of(indMax));

        IndicadorTaulaExport legacyVal = new IndicadorTaulaExport();
        legacyVal.setIndicadorCodi("VAL_IND");
        legacyVal.setAgregacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum.SUM);
        legacyVal.setTitol("Valor");

        // Cas 1: només indicadorInfo (indicadorsInfo == null)
        EstadisticaGraficWidgetExport exportUn = new EstadisticaGraficWidgetExport();
        exportUn.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.BAR_CHART);
        exportUn.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.UN_INDICADOR);
        exportUn.setIndicadorInfo(legacyVal);

        EstadisticaGraficWidgetEntity entityUn = mapper.toGraficWidgetEntity(
                exportUn, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityUn.getIndicadorsInfo()).hasSize(1);
        assertThat(entityUn.getIndicadorsInfo().get(0).getIndicador()).isSameAs(indVal);

        // Cas 2: indicadorInfo + indicadorsInfo=[MAXIM] -> plega valor al principi sense perdre MAXIM
        IndicadorTaulaExport maxExp = new IndicadorTaulaExport();
        maxExp.setIndicadorCodi("MAX_IND");
        maxExp.setAgregacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum.SUM);
        maxExp.setRol(es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum.MAXIM);

        EstadisticaGraficWidgetExport exportDos = new EstadisticaGraficWidgetExport();
        exportDos.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.GAUGE_CHART);
        exportDos.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.DOS_INDICADORS);
        exportDos.setIndicadorInfo(legacyVal);
        exportDos.setIndicadorsInfo(List.of(maxExp));

        EstadisticaGraficWidgetEntity entityDos = mapper.toGraficWidgetEntity(
                exportDos, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityDos.getIndicadorsInfo()).hasSize(2);
        assertThat(entityDos.getIndicadorsInfo().get(0).getIndicador()).isSameAs(indVal);
        assertThat(entityDos.getIndicadorsInfo().get(1).getIndicador()).isSameAs(indMax);

        // Cas 3: ja present a indicadorsInfo -> no el duplica
        EstadisticaGraficWidgetExport exportDup = new EstadisticaGraficWidgetExport();
        exportDup.setIndicadorInfo(legacyVal);
        exportDup.setIndicadorsInfo(List.of(legacyVal));
        EstadisticaGraficWidgetEntity entityDup = mapper.toGraficWidgetEntity(
                exportDup, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityDup.getIndicadorsInfo()).hasSize(1);

        // Cas 4: DOS_INDICADORS mesclant indicadorInfo (rol=null) i indicadorsInfo[0] (rol=VALOR) -> no el duplica
        IndicadorTaulaExport valAmbRol = new IndicadorTaulaExport();
        valAmbRol.setIndicadorCodi("VAL_IND");
        valAmbRol.setAgregacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum.SUM);
        valAmbRol.setTitol("Valor");
        valAmbRol.setRol(es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum.VALOR);

        EstadisticaGraficWidgetExport exportDosDupRol = new EstadisticaGraficWidgetExport();
        exportDosDupRol.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.GAUGE_CHART);
        exportDosDupRol.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.DOS_INDICADORS);
        exportDosDupRol.setIndicadorInfo(legacyVal);
        exportDosDupRol.setIndicadorsInfo(List.of(valAmbRol, maxExp));

        EstadisticaGraficWidgetEntity entityDosDupRol = mapper.toGraficWidgetEntity(
                exportDosDupRol, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityDosDupRol.getIndicadorsInfo()).hasSize(2);
        assertThat(entityDosDupRol.getIndicadorsInfo().get(0).getIndicador()).isSameAs(indVal);
        assertThat(entityDosDupRol.getIndicadorsInfo().get(1).getIndicador()).isSameAs(indMax);

        // Cas 5: DOS_INDICADORS amb el mateix indicador a indicadorInfo (rol=null) i a indicadorsInfo (rol=MAXIM) -> manté ambdós
        IndicadorTaulaExport mateixIndComMaxim = new IndicadorTaulaExport();
        mateixIndComMaxim.setIndicadorCodi("VAL_IND");
        mateixIndComMaxim.setAgregacio(es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum.SUM);
        mateixIndComMaxim.setTitol("Valor");
        mateixIndComMaxim.setRol(es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum.MAXIM);

        EstadisticaGraficWidgetExport exportDosMateixInd = new EstadisticaGraficWidgetExport();
        exportDosMateixInd.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.GAUGE_CHART);
        exportDosMateixInd.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.DOS_INDICADORS);
        exportDosMateixInd.setIndicadorInfo(legacyVal);
        exportDosMateixInd.setIndicadorsInfo(List.of(mateixIndComMaxim));

        EstadisticaGraficWidgetEntity entityDosMateixInd = mapper.toGraficWidgetEntity(
                exportDosMateixInd, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityDosMateixInd.getIndicadorsInfo()).hasSize(2);

        // Cas 6: UN_INDICADOR mesclant indicadorInfo (rol=null) i indicadorsInfo[0] (rol=VALOR) -> no el duplica
        EstadisticaGraficWidgetExport exportUnDupRol = new EstadisticaGraficWidgetExport();
        exportUnDupRol.setTipusGrafic(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum.BAR_CHART);
        exportUnDupRol.setTipusDades(es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum.UN_INDICADOR);
        exportUnDupRol.setIndicadorInfo(legacyVal);
        exportUnDupRol.setIndicadorsInfo(List.of(valAmbRol));

        EstadisticaGraficWidgetEntity entityUnDupRol = mapper.toGraficWidgetEntity(
                exportUnDupRol, 30L, indicadorRepository, dimensioRepository, dimensioValorRepository);
        assertThat(entityUnDupRol.getIndicadorsInfo()).hasSize(1);
    }

    @Test
    void estadisticaWidgetExport_serialitzacioJson_noDuplicaClauTipusIDeserialitzaCorrectament() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

        EstadisticaSimpleWidgetExport simple = new EstadisticaSimpleWidgetExport();
        simple.setTitol("Simple");
        simple.setTipus(WidgetTipus.SIMPLE);

        EstadisticaGraficWidgetExport grafic = new EstadisticaGraficWidgetExport();
        grafic.setTitol("Grafic");
        grafic.setTipus(WidgetTipus.GRAFIC);

        EstadisticaTaulaWidgetExport taula = new EstadisticaTaulaWidgetExport();
        taula.setTitol("Taula");
        taula.setTipus(WidgetTipus.TAULA);

        // També comprovam que sense setTipus(...) explícit, Jackson continua escrivint "tipus" exactament una vegada
        EstadisticaGraficWidgetExport graficSenseTipus = new EstadisticaGraficWidgetExport();
        graficSenseTipus.setTitol("Grafic Sense Tipus");

        for (EstadisticaWidgetExport widget : List.of(simple, grafic, taula, graficSenseTipus)) {
            DashboardItemExport item = new DashboardItemExport();
            item.setWidget(widget);

            String json = objectMapper.writeValueAsString(item);
            int tipusOccurrences = json.split("\"tipus\"", -1).length - 1;
            assertThat(tipusOccurrences)
                    .as("La clau \"tipus\" ha d'aparèixer exactament una vegada al JSON: %s", json)
                    .isEqualTo(1);

            DashboardItemExport restored = objectMapper.readValue(json, DashboardItemExport.class);
            assertThat(restored.getWidget()).isInstanceOf(widget.getClass());
            WidgetTipus expectedTipus = widget instanceof EstadisticaSimpleWidgetExport ? WidgetTipus.SIMPLE
                    : widget instanceof EstadisticaGraficWidgetExport ? WidgetTipus.GRAFIC
                    : WidgetTipus.TAULA;
            assertThat(restored.getWidget().getTipus()).isEqualTo(expectedTipus);
            assertThat(restored.getWidget().getTitol()).isEqualTo(widget.getTitol());
        }

        // Retrocompatibilitat: JSON antic amb clau "tipus" duplicada continua deserialitzant-se correctament
        String legacyDupJson = "{\"widget\":{\"tipus\":\"GRAFIC\",\"titol\":\"Legacy\",\"tipus\":\"GRAFIC\"}}";
        DashboardItemExport restoredLegacy = objectMapper.readValue(legacyDupJson, DashboardItemExport.class);
        assertThat(restoredLegacy.getWidget()).isInstanceOf(EstadisticaGraficWidgetExport.class);
        assertThat(restoredLegacy.getWidget().getTipus()).isEqualTo(WidgetTipus.GRAFIC);
        assertThat(restoredLegacy.getWidget().getTitol()).isEqualTo("Legacy");
    }
}
