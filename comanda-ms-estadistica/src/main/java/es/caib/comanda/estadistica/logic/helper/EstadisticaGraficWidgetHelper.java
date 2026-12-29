package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.IndicadorRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorTaulaRepository;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Lògica per a obtenir i consultar informació per als widgets estadístics simples.
 *
 * @author Límit Tecnologies
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EstadisticaGraficWidgetHelper {

    private final IndicadorRepository indicadorRepository;
    private final IndicadorTaulaRepository indicadorTaulaRepository;

    public void upsertColumnes(EstadisticaGraficWidgetEntity entity, EstadisticaGraficWidget resource) {

        if (TipusGraficDataEnum.VARIS_INDICADORS.equals(entity.getTipusDades())) {
            // Eliminar indicadors existents i sincronitzar amb BD abans de crear els nous
            if (entity.getIndicadorsInfo() != null && !entity.getIndicadorsInfo().isEmpty()) {
                indicadorTaulaRepository.deleteAll(new ArrayList<>(entity.getIndicadorsInfo()));
                replaceIndicadorsInfo(entity, new ArrayList<>());
                indicadorTaulaRepository.flush();
            }

            if (resource.getIndicadorsInfo() == null) {
                return;
            }

            // Crear indicadors noves
            var indicadors = resource.getIndicadorsInfo().stream()
                    .filter(columnaResource -> columnaResource != null && columnaResource.getIndicador() != null && columnaResource.getIndicador().getId() != null)
                    .map(columnaResource -> {
                        var columna = new IndicadorTaulaEntity();
                        columna.setWidget(entity);
                        columna.setTitol(columnaResource.getTitol());
                        columna.setAgregacio(columnaResource.getAgregacio());
                        columna.setUnitatAgregacio((columnaResource.getAgregacio() != null && columnaResource.getAgregacio().isUnitatAgregacioPermesa()) ? columnaResource.getUnitatAgregacio() : null);
                        indicadorRepository.findById(columnaResource.getIndicador().getId())
                                .ifPresent(columna::setIndicador);
                        return columna;
                    }).collect(Collectors.toList());
            indicadorTaulaRepository.saveAll(indicadors);
            replaceIndicadorsInfo(entity, indicadors);
            indicadorTaulaRepository.flush();
        } else {
            IndicadorTaulaEntity indicadorTaulaEntity = findIndicadorValor(entity);
            if (indicadorTaulaEntity == null) {
                indicadorTaulaEntity = new IndicadorTaulaEntity();
                indicadorTaulaEntity.setWidget(entity);
            }
            indicadorTaulaEntity.setTitol(resource.getTitolIndicador());
            indicadorTaulaEntity.setAgregacio(resource.getAgregacio());
            indicadorTaulaEntity.setUnitatAgregacio((resource.getAgregacio() != null && resource.getAgregacio().isUnitatAgregacioPermesa()) ? resource.getUnitatAgregacio() : null);
            indicadorTaulaEntity.setRol(TipusGraficDataEnum.DOS_INDICADORS.equals(entity.getTipusDades()) ? IndicadorRolEnum.VALOR : null);
            if (resource.getIndicador() != null && resource.getIndicador().getId() != null) {
                if (Objects.isNull(indicadorTaulaEntity.getIndicadorId()) ||
                        !Objects.equals(indicadorTaulaEntity.getIndicadorId(), resource.getIndicador().getId())) {
                    indicadorRepository.findById(resource.getIndicador().getId())
                            .ifPresent(indicadorTaulaEntity::setIndicador);
                }
            }
            indicadorTaulaEntity = indicadorTaulaRepository.save(indicadorTaulaEntity);

            List<IndicadorTaulaEntity> novaLlista = new ArrayList<>();
            novaLlista.add(indicadorTaulaEntity);

            if (TipusGraficDataEnum.DOS_INDICADORS.equals(entity.getTipusDades())) {
                IndicadorTaulaEntity indicadorMaxEntity = upsertIndicadorMax(entity, resource);
                if (indicadorMaxEntity != null) {
                    novaLlista.add(indicadorMaxEntity);
                }
            }
            // Eliminar qualsevol fila residual (p. ex. MAXIM anterior o files extra d'un VARIS_INDICADORS previ)
            if (entity.getIndicadorsInfo() != null && !entity.getIndicadorsInfo().isEmpty()) {
                List<IndicadorTaulaEntity> residuals = entity.getIndicadorsInfo().stream()
                        .filter(existing -> novaLlista.stream().noneMatch(kept -> kept == existing
                                || (kept.getId() != null && kept.getId().equals(existing.getId()))))
                        .collect(Collectors.toList());
                if (!residuals.isEmpty()) {
                    indicadorTaulaRepository.deleteAll(residuals);
                }
            }
            replaceIndicadorsInfo(entity, novaLlista);
            indicadorTaulaRepository.flush();
        }
    }

    /**
     * Mutació in-place de la col·lecció {@code indicadorsInfo} per mantenir la referència del {@code PersistentBag}
     * gestionat per JPA/Hibernate.
     */
    private void replaceIndicadorsInfo(EstadisticaGraficWidgetEntity entity, List<IndicadorTaulaEntity> novaLlista) {
        List<IndicadorTaulaEntity> current = entity.getIndicadorsInfo();
        if (current == null) {
            entity.setIndicadorsInfo(new ArrayList<>(novaLlista));
            return;
        }
        try {
            current.clear();
            current.addAll(novaLlista);
        } catch (UnsupportedOperationException e) {
            entity.setIndicadorsInfo(new ArrayList<>(novaLlista));
        }
    }

    private IndicadorTaulaEntity upsertIndicadorMax(EstadisticaGraficWidgetEntity entity, EstadisticaGraficWidget resource) {
        if (resource.getIndicadorMax() == null || resource.getIndicadorMax().getId() == null) {
            return null;
        }
        IndicadorTaulaEntity indicadorMaxEntity = findIndicadorTaulaByRol(entity, IndicadorRolEnum.MAXIM);
        if (indicadorMaxEntity == null) {
            indicadorMaxEntity = new IndicadorTaulaEntity();
            indicadorMaxEntity.setWidget(entity);
        }
        indicadorMaxEntity.setTitol(resource.getTitolIndicadorMax());
        indicadorMaxEntity.setAgregacio(resource.getAgregacioMax());
        indicadorMaxEntity.setUnitatAgregacio((resource.getAgregacioMax() != null && resource.getAgregacioMax().isUnitatAgregacioPermesa()) ? resource.getUnitatAgregacioMax() : null);
        indicadorMaxEntity.setRol(IndicadorRolEnum.MAXIM);
        if (Objects.isNull(indicadorMaxEntity.getIndicadorId()) ||
                !Objects.equals(indicadorMaxEntity.getIndicadorId(), resource.getIndicadorMax().getId())) {
            indicadorRepository.findById(resource.getIndicadorMax().getId())
                    .ifPresent(indicadorMaxEntity::setIndicador);
        }
        return indicadorTaulaRepository.save(indicadorMaxEntity);
    }

    private IndicadorTaulaEntity findIndicadorTaulaByRol(EstadisticaGraficWidgetEntity entity, IndicadorRolEnum rol) {
        if (entity.getIndicadorsInfo() == null) {
            return null;
        }
        return entity.getIndicadorsInfo().stream()
                .filter(Objects::nonNull)
                .filter(ind -> rol.equals(ind.getRol()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Resol la fila d'indicador de valor: cerca primer {@code rol == VALOR} i, com a fallback
     * (compatibilitat amb UN_INDICADOR/UN_INDICADOR_AMB_DESCOMPOSICIO o widgets DOS_INDICADORS
     * sense rol explícit a la fila de valor), retorna la primera fila no nul·la que no tingui rol
     * {@code MAXIM}, o {@code null} si no n'hi ha cap.
     */
    private IndicadorTaulaEntity findIndicadorValor(EstadisticaGraficWidgetEntity entity) {
        IndicadorTaulaEntity byRol = findIndicadorTaulaByRol(entity, IndicadorRolEnum.VALOR);
        if (byRol != null) {
            return byRol;
        }
        if (entity.getIndicadorsInfo() == null) {
            return null;
        }
        return entity.getIndicadorsInfo().stream()
                .filter(Objects::nonNull)
                .filter(ind -> !IndicadorRolEnum.MAXIM.equals(ind.getRol()))
                .findFirst()
                .orElse(null);
    }

    public void afterCoversionGetColumnes(EstadisticaGraficWidgetEntity entity, EstadisticaGraficWidget resource) {
        if (TipusGraficDataEnum.VARIS_INDICADORS.equals(entity.getTipusDades())) {
            if (entity.getIndicadorsInfo() == null || entity.getIndicadorsInfo().isEmpty())
                return;

            var indicadorsResource = entity.getIndicadorsInfo().stream()
                    .map(columna -> {
                        var columnaResource = new IndicadorTaula();
                        columnaResource.setTitol(columna.getTitol());
                        columnaResource.setAgregacio(columna.getAgregacio());
                        columnaResource.setUnitatAgregacio(columna.getUnitatAgregacio());
                        columnaResource.setIndicador(ResourceReference.toResourceReference(
                                columna.getIndicador().getId(),
                                columna.getIndicador().getCodiNomDescription()));
                        return columnaResource;
                    }).collect(Collectors.toList());
            resource.setIndicadorsInfo(indicadorsResource);
        } else {
            IndicadorTaulaEntity indicadorTaula = findIndicadorValor(entity);
            if (indicadorTaula != null) {
                IndicadorEntity indicador = indicadorTaula.getIndicador();
                resource.setIndicador(ResourceReference.toResourceReference(indicador.getId(), indicador.getCodiNomDescription()));
                resource.setTitolIndicador(indicadorTaula.getTitol());
                resource.setAgregacio(indicadorTaula.getAgregacio());
                resource.setUnitatAgregacio(indicadorTaula.getUnitatAgregacio());
            }

            if (TipusGraficDataEnum.DOS_INDICADORS.equals(entity.getTipusDades())) {
                IndicadorTaulaEntity indicadorMaxTaula = findIndicadorTaulaByRol(entity, IndicadorRolEnum.MAXIM);
                if (indicadorMaxTaula != null) {
                    IndicadorEntity indicadorMax = indicadorMaxTaula.getIndicador();
                    resource.setIndicadorMax(ResourceReference.toResourceReference(indicadorMax.getId(), indicadorMax.getCodiNomDescription()));
                    resource.setTitolIndicadorMax(indicadorMaxTaula.getTitol());
                    resource.setAgregacioMax(indicadorMaxTaula.getAgregacio());
                    resource.setUnitatAgregacioMax(indicadorMaxTaula.getUnitatAgregacio());
                }
            }
        }
    }
}
