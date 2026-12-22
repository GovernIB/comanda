package es.caib.comanda.estadistica.logic.service;

import es.caib.comanda.estadistica.logic.helper.EstadisticaWidgetHelper;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.service.IndicadorTaulaService;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.ms.logic.helper.CacheHelper;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.service.BaseMutableResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;

/**
 * Implementació del servei per gestionar widgets d'estadística simple.
 * Aquesta classe proporciona funcionalitats de només lectura per interactuar amb dades de widgets d'estadística simple.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class IndicadorTaulaServiceImpl extends BaseMutableResourceService<IndicadorTaula, Long, IndicadorTaulaEntity> implements IndicadorTaulaService {

    private final EstadisticaWidgetHelper estadisticaWidgetHelper;
    private final CacheHelper cacheHelper;

    @Override
    protected void afterCreateSave(IndicadorTaulaEntity entity, IndicadorTaula resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache(entity);
    }

    @Override
    protected void afterUpdateSave(IndicadorTaulaEntity entity, IndicadorTaula resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache(entity);
    }

    @Override
    protected void afterDelete(IndicadorTaulaEntity entity, Map<String, AnswerRequiredException.AnswerValue> answers) {
        evictWidgetCache(entity);
    }

    private void evictWidgetCache(IndicadorTaulaEntity entity) {
        if (entity != null && entity.getWidget() != null && entity.getWidget().getId() != null && estadisticaWidgetHelper != null) {
            estadisticaWidgetHelper.clearDashboardWidgetCacheByWidget(entity.getWidget().getId());
        } else if (cacheHelper != null) {
            cacheHelper.evictCache(DASHBOARD_WIDGET_CACHE);
        }
    }

}
