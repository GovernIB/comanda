package es.caib.comanda.estadistica.logic.service;

import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity;
import es.caib.comanda.ms.logic.helper.CacheHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests per a IndicadorFormulaTermeServiceImpl")
class IndicadorFormulaTermeServiceImplTest {

    @Mock
    private CacheHelper cacheHelper;

    @InjectMocks
    private IndicadorFormulaTermeServiceImpl service;

    @Test
    @DisplayName("afterCreateSave, afterUpdateSave i afterDelete invaliden DASHBOARD_WIDGET_CACHE")
    void operacionsMutables_invalidenCacheDeWidgets() {
        IndicadorFormulaTermeEntity entity = new IndicadorFormulaTermeEntity();

        service.afterCreateSave(entity, null, null, false);
        service.afterUpdateSave(entity, null, null, false);
        service.afterDelete(entity, null);

        verify(cacheHelper, times(3)).evictCache(DASHBOARD_WIDGET_CACHE);
    }
}
