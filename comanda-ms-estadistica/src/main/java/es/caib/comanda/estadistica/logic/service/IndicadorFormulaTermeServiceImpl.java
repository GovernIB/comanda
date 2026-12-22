package es.caib.comanda.estadistica.logic.service;

import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorFormulaTerme;
import es.caib.comanda.estadistica.logic.intf.service.IndicadorFormulaTermeService;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity;
import es.caib.comanda.ms.logic.helper.CacheHelper;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.service.BaseMutableResourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;

/**
 * Implementació del servei per gestionar els termes de fórmula d'indicadors.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class IndicadorFormulaTermeServiceImpl extends BaseMutableResourceService<IndicadorFormulaTerme, Long, IndicadorFormulaTermeEntity> implements IndicadorFormulaTermeService {

    private final CacheHelper cacheHelper;

    @Override
    protected void afterCreateSave(IndicadorFormulaTermeEntity entity, IndicadorFormulaTerme resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache();
    }

    @Override
    protected void afterUpdateSave(IndicadorFormulaTermeEntity entity, IndicadorFormulaTerme resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache();
    }

    @Override
    protected void afterDelete(IndicadorFormulaTermeEntity entity, Map<String, AnswerRequiredException.AnswerValue> answers) {
        evictWidgetCache();
    }

    private void evictWidgetCache() {
        if (cacheHelper != null) {
            cacheHelper.evictCache(DASHBOARD_WIDGET_CACHE);
        }
    }
}
