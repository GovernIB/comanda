package es.caib.comanda.estadistica.logic.service;

import es.caib.comanda.estadistica.logic.helper.EstadisticaWidgetHelper;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaTaulaWidgetEntity;
import es.caib.comanda.ms.logic.helper.CacheHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests per a IndicadorTaulaServiceImpl")
class IndicadorTaulaServiceImplTest {

    @Mock
    private EstadisticaWidgetHelper estadisticaWidgetHelper;
    @Mock
    private CacheHelper cacheHelper;

    @InjectMocks
    private IndicadorTaulaServiceImpl indicadorTaulaService;

    @Test
    @DisplayName("El servei s'inicialitza correctament")
    void servei_inicialitzatCorrectament() {
        assertThat(indicadorTaulaService).isNotNull();
    }

    @Test
    @DisplayName("afterUpdateSave i afterDelete invaliden la cache del widget associat")
    void afterUpdateAndDelete_ambWidget_invalidaCacheDelWidget() {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setId(42L);
        IndicadorTaulaEntity entity = new IndicadorTaulaEntity();
        entity.setWidget(widget);

        indicadorTaulaService.afterUpdateSave(entity, null, null, false);
        indicadorTaulaService.afterDelete(entity, null);

        verify(estadisticaWidgetHelper, org.mockito.Mockito.times(2)).clearDashboardWidgetCacheByWidget(42L);
    }

    @Test
    @DisplayName("afterCreateSave sense widget associat invalida la cache global de widgets")
    void afterCreateSave_senseWidget_invalidaCacheGlobal() {
        indicadorTaulaService.afterCreateSave(new IndicadorTaulaEntity(), null, null, false);

        verify(cacheHelper).evictCache(DASHBOARD_WIDGET_CACHE);
    }
}
