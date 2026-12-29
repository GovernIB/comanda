package es.caib.comanda.estadistica.logic.service;

import com.turkraft.springfilter.FilterBuilder;
import com.turkraft.springfilter.parser.Filter;
import es.caib.comanda.client.model.EntornApp;
import es.caib.comanda.estadistica.logic.helper.EstadisticaClientHelper;
import es.caib.comanda.estadistica.logic.helper.SpringFilterHelper;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Indicador;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.service.IndicadorService;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity;
import es.caib.comanda.estadistica.persist.repository.IndicadorFormulaTermeRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorRepository;
import es.caib.comanda.ms.logic.intf.exception.ActionExecutionException;
import es.caib.comanda.ms.logic.intf.exception.AnswerRequiredException;
import es.caib.comanda.ms.logic.intf.util.I18nUtil;
import es.caib.comanda.ms.logic.service.BaseMutableResourceService;
import es.caib.comanda.base.config.BaseConfig;
import es.caib.comanda.estadistica.logic.helper.DashboardPermisosHelper;
import es.caib.comanda.estadistica.logic.helper.EstadisticaHelper;
import es.caib.comanda.ms.logic.helper.AuthenticationHelper;
import es.caib.comanda.ms.logic.helper.CacheHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import static es.caib.comanda.ms.logic.config.HazelCastCacheConfig.DASHBOARD_WIDGET_CACHE;

import javax.annotation.PostConstruct;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Classe de servei que implementa la interfície IndicadorService. Aquesta classe proporciona operacions específiques per gestionar
 * els recursos d'Indicador.
 *
 * Estén la classe BaseReadonlyResourceService per heretar funcionalitats comunes de gestió de recursos de només lectura, com ara la
 * recuperació d'informació d'Indicadors des de la base de dades.
 *
 * Utilitza l'annotació @Service, indicant que és un component de servei en el context de Spring.
 * També utilitza @Slf4j per habilitar el registre de logs en aquesta classe.
 *
 * La classe treballa amb entitats d'Indicador (model de negoci), identificadors de tipus Long, i entitats persistents IndicadorEntity.
 * Forma part del mòdul d'estadística dins de l'aplicació comanda.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class IndicadorServiceImpl extends BaseMutableResourceService<Indicador, Long, IndicadorEntity> implements IndicadorService {
    private final SpringFilterHelper springFilterHelper;
    private final EstadisticaClientHelper estadisticaClientHelper;
    private final IndicadorRepository indicadorRepository;
    private final IndicadorFormulaTermeRepository indicadorFormulaTermeRepository;
    private final EstadisticaHelper estadisticaHelper;
    private final AuthenticationHelper authenticationHelper;
    private final DashboardPermisosHelper dashboardPermisosHelper;
    private final CacheHelper cacheHelper;

    @PostConstruct
    public void init() {
        register(Indicador.COPIAR_ENTORN_ACTION, new CopiarIndicadorEntornAction());
        register(Indicador.ACTION_SINCRONITZAR_CATALEG, new SincronitzarCatalegActionExecutor());
    }

    @Override
    protected void afterCreateSave(IndicadorEntity entity, Indicador resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache();
    }

    @Override
    protected void afterUpdateSave(IndicadorEntity entity, Indicador resource, Map<String, AnswerRequiredException.AnswerValue> answers, boolean anyOrderChanged) {
        evictWidgetCache();
    }

    @Override
    protected void afterDelete(IndicadorEntity entity, Map<String, AnswerRequiredException.AnswerValue> answers) {
        evictWidgetCache();
    }

    private void evictWidgetCache() {
        if (cacheHelper != null) {
            cacheHelper.evictCache(DASHBOARD_WIDGET_CACHE);
        }
    }

	@Override
	protected Specification<IndicadorEntity> namedQueryToSpecification(String name) {
		if (name != null && name.startsWith(Indicador.NAMED_FILTER_BY_APP_GROUP_BY_NOM)) {
            List<Long> idsEntornApp = null;
            String[] parts = name.split(":", 2);
            if (parts.length == 2 && !parts[1].isBlank()) {
                idsEntornApp = estadisticaClientHelper.getEntornAppsIdByAppId(Long.valueOf(parts[1]));
            }
			return uniqueNomByMinEntornAppId(idsEntornApp);
		}
		return null;
	}

	/** Filtro para solo mostrar un resultado por nombre en la aplicación. Aprovechando el UK de entornAppId y nom.
     * Se requiere aplicar un filtro de entornApps, ya que si no se devolvería un resultado erróneo.
     **/
	private static Specification<IndicadorEntity> uniqueNomByMinEntornAppId(List<Long> idsEntornApp) {
        if (idsEntornApp == null || idsEntornApp.isEmpty()) {
            return (root, query, cb) -> cb.disjunction();
        }
		return (root, query, cb) -> {
			Subquery<Long> subquery = query.subquery(Long.class);
			Root<IndicadorEntity> subRoot = subquery.from(IndicadorEntity.class);
			subquery.select(cb.min(subRoot.get("entornAppId")));

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(subRoot.get("nom"), root.get("nom")));
            predicates.add(cb.equal(subRoot.get("codi"), root.get("codi")));
            predicates.add(subRoot.get("entornAppId").in(idsEntornApp));
            subquery.where(predicates.toArray(new Predicate[0]));
			return cb.equal(root.get("entornAppId"), subquery);
		};
	}

    @Override
    protected String additionalSpringFilter(String currentSpringFilter, String[] namedQueries, boolean isSingleResult) {
        List<Filter> filters = new ArrayList<>();
        if (currentSpringFilter != null && !currentSpringFilter.isEmpty()) {
            filters.add(Filter.parse(currentSpringFilter));
        }
        if (namedQueries != null) {
            for (String namedQuery : namedQueries) {
                if (namedQuery != null && namedQuery.contains(Indicador.FILTER_BY_APP_NAMEDFILTER) && namedQuery.contains(":")) {
                    try {
                        long appId = Long.parseLong(namedQuery.split(":")[1]);
                        filters.add(springFilterHelper.filterByApp(appId, Indicador.Fields.entornAppId));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        List<Filter> result = filters.stream().
                filter(f -> f != null && !String.valueOf(f).isEmpty()).
                collect(Collectors.toList());
        String baseFilter = result.isEmpty() ? null : FilterBuilder.and(result).generate();
        return dashboardPermisosHelper.buildEntornAppFilterForProperty(baseFilter, Indicador.Fields.entornAppId);
    }

    /**
     * Acció per copiar un indicador de tipus FORMULA (amb els seus termes) a un altre entorn de la mateixa App.
     * Els indicadors component de la fórmula (sempre SIMPLE) han d'existir ja a l'entornApp destí: es
     * gestionen només per sincronització automàtica des de les apps, mai es creen des d'aquí.
     */
    public class CopiarIndicadorEntornAction implements BaseMutableResourceService.ActionExecutor<IndicadorEntity, Indicador.CopiarIndicadorEntornParams, Indicador> {

        @Override
        public Indicador exec(String code, IndicadorEntity entity, Indicador.CopiarIndicadorEntornParams params) throws ActionExecutionException {
            if (entity == null || !IndicadorTipus.FORMULA.equals(entity.getTipus())) {
                throw new ActionExecutionException(Indicador.class, entity != null ? entity.getId() : null, code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.nomesFormula"));
            }
            if (params == null || params.getEntornDesti() == null || params.getEntornDesti().getId() == null) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.entornRequerit"));
            }

            EntornApp origenEntornApp = estadisticaClientHelper.entornAppFindById(entity.getEntornAppId());
            if (origenEntornApp == null || origenEntornApp.getApp() == null) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.entornAppInexistent"));
            }
            Long appId = origenEntornApp.getApp().getId();
            Long entornDestiId = params.getEntornDesti().getId();
            if (origenEntornApp.getEntorn() != null && Objects.equals(origenEntornApp.getEntorn().getId(), entornDestiId)) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.mateixEntorn"));
            }

            EntornApp destiEntornApp = estadisticaClientHelper.entornAppFindByAppAndEntorn(appId, entornDestiId);
            if (destiEntornApp == null) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.entornAppInexistent"));
            }
            if (indicadorRepository.findByCodiAndEntornAppId(entity.getCodi(), destiEntornApp.getId()).isPresent()) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.jaExisteix",
                                entity.getCodi()));
            }

            List<IndicadorFormulaTermeEntity> termesOrigen =
                    indicadorFormulaTermeRepository.findByIndicadorFormulaIdOrderByOrdreAsc(entity.getId());
            Map<String, IndicadorEntity> componentsDesti = new HashMap<>();
            List<String> componentsInexistents = new ArrayList<>();
            for (IndicadorFormulaTermeEntity terme : termesOrigen) {
                String componentCodi = terme.getIndicadorComponent() != null ? terme.getIndicadorComponent().getCodi() : null;
                if (componentCodi == null || componentsDesti.containsKey(componentCodi)) continue;
                indicadorRepository.findByCodiAndEntornAppId(componentCodi, destiEntornApp.getId())
                        .ifPresentOrElse(
                                component -> componentsDesti.put(componentCodi, component),
                                () -> componentsInexistents.add(componentCodi));
            }
            if (!componentsInexistents.isEmpty()) {
                throw new ActionExecutionException(Indicador.class, entity.getId(), code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.componentsInexistents",
                                String.join(", ", componentsInexistents)));
            }

            IndicadorEntity nou = new IndicadorEntity();
            nou.setCodi(entity.getCodi());
            nou.setNom(entity.getNom());
            nou.setDescripcio(entity.getDescripcio());
            nou.setEntornAppId(destiEntornApp.getId());
            nou.setFormat(entity.getFormat());
            nou.setTipus(IndicadorTipus.FORMULA);
            nou.setCompactable(false);
            indicadorRepository.save(nou);

            for (IndicadorFormulaTermeEntity termeOrigen : termesOrigen) {
                String componentCodi = termeOrigen.getIndicadorComponent() != null ? termeOrigen.getIndicadorComponent().getCodi() : null;
                IndicadorFormulaTermeEntity nouTerme = new IndicadorFormulaTermeEntity();
                nouTerme.setIndicadorFormula(nou);
                nouTerme.setIndicadorComponent(componentsDesti.get(componentCodi));
                nouTerme.setOperador(termeOrigen.getOperador());
                nouTerme.setOrdre(termeOrigen.getOrdre());
                indicadorFormulaTermeRepository.save(nouTerme);
            }

            evictWidgetCache();
            return null;
        }

        @Override
        public void onChange(Serializable id, Indicador.CopiarIndicadorEntornParams previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, Indicador.CopiarIndicadorEntornParams target) {
            // No es necessari implementar aquest mètode
        }
    }

    /**
     * Acció per sincronitzar manualment el catàleg estadístic (indicadors i dimensions) d'un entorn o de tots els entorns d'una app.
     */
    public class SincronitzarCatalegActionExecutor implements BaseMutableResourceService.ActionExecutor<IndicadorEntity, Indicador.SincronitzarCatalegParams, Indicador.SincronitzarCatalegResponse> {

        @Override
        public Indicador.SincronitzarCatalegResponse exec(String code, IndicadorEntity entity, Indicador.SincronitzarCatalegParams params) throws ActionExecutionException {
            if (!authenticationHelper.isCurrentUserInRole(BaseConfig.ROLE_ADMIN)) {
                throw new AccessDeniedException("Sense permisos per a sincronitzar el catàleg estadístic");
            }
            if (params == null || (params.getEntornAppId() == null && params.getAppId() == null)) {
                throw new ActionExecutionException(Indicador.class, null, code,
                        I18nUtil.getInstance().getI18nMessage(
                                "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.paramRequerit"));
            }

            if (params.getEntornAppId() != null) {
                EntornApp entornApp = estadisticaClientHelper.entornAppFindById(params.getEntornAppId());
                if (entornApp == null) {
                    throw new ActionExecutionException(Indicador.class, null, code,
                            I18nUtil.getInstance().getI18nMessage(
                                    "es.caib.comanda.estadistica.logic.service.IndicadorServiceImpl.error.entornAppInexistent"));
                }
                return estadisticaHelper.sincronitzarEstadisticaInfo(entornApp);
            } else {
                return estadisticaHelper.sincronitzarEstadisticaInfoPerApp(params.getAppId());
            }
        }

        @Override
        public void onChange(Serializable id, Indicador.SincronitzarCatalegParams previous, String fieldName, Object fieldValue, Map<String, AnswerRequiredException.AnswerValue> answers, String[] previousFieldNames, Indicador.SincronitzarCatalegParams target) {
        }
    }

}
