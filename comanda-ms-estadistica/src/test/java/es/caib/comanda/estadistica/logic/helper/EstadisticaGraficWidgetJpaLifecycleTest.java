package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.EstadisticaGraficWidgetRepository;
import es.caib.comanda.estadistica.persist.repository.FetRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorRepository;
import es.caib.comanda.estadistica.persist.repository.IndicadorTaulaRepository;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import es.caib.comanda.ms.persist.repository.BaseRepositoryImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves d'integració JPA reals (Hibernate + H2) del cicle de vida de {@link EstadisticaGraficWidgetEntity}
 * reproduint exactament la seqüència de {@code BaseMutableResourceService}:
 * {@code saveAndFlush -> refresh -> afterCreateSave/afterUpdateSave (upsertColumnes) -> detach -> merge -> commit}.
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.liquibase.enabled=false"
})
@ContextConfiguration(classes = EstadisticaGraficWidgetJpaLifecycleTest.JpaTestConfig.class)
@DisplayName("Cicle de vida JPA real d'EstadisticaGraficWidgetEntity.indicadorsInfo")
class EstadisticaGraficWidgetJpaLifecycleTest {

    @Autowired
    private EstadisticaGraficWidgetRepository widgetRepository;

    @Autowired
    private IndicadorRepository indicadorRepository;

    @Autowired
    private IndicadorTaulaRepository indicadorTaulaRepository;

    @Autowired
    private EstadisticaGraficWidgetHelper helper;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TransactionTemplate tx;
    private Long ind1Id;
    private Long ind2Id;
    private Long ind3Id;

    @BeforeEach
    void setUp() {
        // Hibernate ddl-auto sobre SINGLE_TABLE marca les columnes nullable=false d'altres subclasses
        // sense DEFAULT; a Liquibase tenen valor per defecte o admeten NULL per altres discriminadors.
        jdbcTemplate.execute("ALTER TABLE com_est_widget ALTER COLUMN amagar_files_zero SET NULL");
        jdbcTemplate.execute("ALTER TABLE com_est_widget ALTER COLUMN comparar_periode_anterior SET NULL");

        tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        tx.executeWithoutResult(status -> {
            indicadorTaulaRepository.deleteAll();
            widgetRepository.deleteAll();
            indicadorRepository.deleteAll();
        });

        ind1Id = createIndicador("IND1", "Indicador 1");
        ind2Id = createIndicador("IND2", "Indicador 2");
        ind3Id = createIndicador("IND3", "Indicador 3");
    }

    private Long createIndicador(String codi, String nom) {
        return tx.execute(status -> {
            IndicadorEntity ind = new IndicadorEntity();
            ind.setCodi(codi);
            ind.setNom(nom);
            ind.setEntornAppId(1L);
            ind.setTipus(IndicadorTipus.SIMPLE);
            ind.setCompactable(true);
            return indicadorRepository.saveAndFlush(ind).getId();
        });
    }

    /**
     * Reprodueix el flux complet de {@code BaseMutableResourceService#create}.
     */
    private Long simulateCreate(EstadisticaGraficWidget resource) {
        return tx.execute(status -> {
            EstadisticaGraficWidgetEntity entity = new EstadisticaGraficWidgetEntity();
            entity.setAppId(1L);
            entity.setTitol(resource.getTitol());
            entity.setTipusGrafic(resource.getTipusGrafic());
            entity.setTipusDades(resource.getTipusDades());
            entity.setTipusValors(resource.getTipusValors());
            entity.setTempsAgrupacio(resource.getTempsAgrupacio());
            entity.setLlegendaX("X");
            entity.setLlegendaY("Y");

            EstadisticaGraficWidgetEntity saved = widgetRepository.saveAndFlush(entity);
            widgetRepository.refresh(saved);
            helper.upsertColumnes(saved, resource);

            widgetRepository.detach(saved);
            EstadisticaGraficWidget response = new EstadisticaGraficWidget();
            EstadisticaGraficWidgetEntity merged = widgetRepository.merge(saved);
            helper.afterCoversionGetColumnes(merged, response);
            return merged.getId();
        });
    }

    /**
     * Reprodueix el flux complet de {@code BaseMutableResourceService#update}.
     */
    private EstadisticaGraficWidget simulateUpdate(Long widgetId, EstadisticaGraficWidget resource) {
        return tx.execute(status -> {
            EstadisticaGraficWidgetEntity entity = widgetRepository.findById(widgetId).orElseThrow();
            entity.setTitol(resource.getTitol());
            entity.setTipusGrafic(resource.getTipusGrafic());
            entity.setTipusDades(resource.getTipusDades());
            entity.setTipusValors(resource.getTipusValors());
            entity.setTempsAgrupacio(resource.getTempsAgrupacio());

            EstadisticaGraficWidgetEntity saved = widgetRepository.saveAndFlush(entity);
            widgetRepository.refresh(saved);
            helper.upsertColumnes(saved, resource);

            widgetRepository.detach(saved);
            EstadisticaGraficWidget response = new EstadisticaGraficWidget();
            EstadisticaGraficWidgetEntity merged = widgetRepository.merge(saved);
            helper.afterCoversionGetColumnes(merged, response);
            return response;
        });
    }

    private List<IndicadorTaulaEntity> loadIndicadorsInFreshTx(Long widgetId) {
        return tx.execute(status -> {
            EstadisticaGraficWidgetEntity reloaded = widgetRepository.findById(widgetId).orElseThrow();
            List<IndicadorTaulaEntity> list = reloaded.getIndicadorsInfo();
            list.forEach(it -> {
                if (it.getIndicador() != null) {
                    it.getIndicador().getCodi();
                }
            });
            return List.copyOf(list);
        });
    }

    private IndicadorTaula col(Long indId, String titol, TableColumnsEnum ag, PeriodeUnitat unitat) {
        IndicadorTaula c = new IndicadorTaula();
        c.setIndicador(ResourceReference.toResourceReference(indId));
        c.setTitol(titol);
        c.setAgregacio(ag);
        c.setUnitatAgregacio(unitat);
        return c;
    }

    private EstadisticaGraficWidget varisResource(String titol, List<IndicadorTaula> cols) {
        EstadisticaGraficWidget r = new EstadisticaGraficWidget();
        r.setTitol(titol);
        r.setTipusGrafic(TipusGraficEnum.BAR_CHART);
        r.setTipusDades(TipusGraficDataEnum.VARIS_INDICADORS);
        r.setTempsAgrupacio(PeriodeUnitat.MES);
        r.setIndicadorsInfo(cols);
        return r;
    }

    private EstadisticaGraficWidget unIndicadorResource(String titol, Long indId, String indTitol, TableColumnsEnum ag) {
        EstadisticaGraficWidget r = new EstadisticaGraficWidget();
        r.setTitol(titol);
        r.setTipusGrafic(TipusGraficEnum.LINE_CHART);
        r.setTipusDades(TipusGraficDataEnum.UN_INDICADOR);
        r.setTempsAgrupacio(PeriodeUnitat.MES);
        r.setIndicador(ResourceReference.toResourceReference(indId));
        r.setTitolIndicador(indTitol);
        r.setAgregacio(ag);
        return r;
    }

    private EstadisticaGraficWidget dosIndicadorsResource(String titol, Long valId, String valTitol, Long maxId, String maxTitol) {
        EstadisticaGraficWidget r = new EstadisticaGraficWidget();
        r.setTitol(titol);
        r.setTipusGrafic(TipusGraficEnum.GAUGE_CHART);
        r.setTipusDades(TipusGraficDataEnum.DOS_INDICADORS);
        r.setTipusValors(GraficValueTypeEnum.PERCENTAGE);
        r.setIndicador(ResourceReference.toResourceReference(valId));
        r.setTitolIndicador(valTitol);
        r.setAgregacio(TableColumnsEnum.SUM);
        r.setIndicadorMax(ResourceReference.toResourceReference(maxId));
        r.setTitolIndicadorMax(maxTitol);
        r.setAgregacioMax(TableColumnsEnum.SUM);
        return r;
    }

    @Test
    @DisplayName("VARIS_INDICADORS: crear i actualitzar files sense deixar òrfenes ni errors de Hibernate")
    void varisIndicadors_createAndUpdate_substitueixFilesCorrectament() {
        Long id = simulateCreate(varisResource("W-VARIS", List.of(
                col(ind1Id, "Serie 1", TableColumnsEnum.SUM, null),
                col(ind2Id, "Serie 2", TableColumnsEnum.AVERAGE, PeriodeUnitat.DIA))));

        List<IndicadorTaulaEntity> initial = loadIndicadorsInFreshTx(id);
        assertThat(initial).hasSize(2);
        assertThat(indicadorTaulaRepository.count()).isEqualTo(2);

        // Modifica a 3 sèries
        EstadisticaGraficWidget resp1 = simulateUpdate(id, varisResource("W-VARIS-V2", List.of(
                col(ind1Id, "Serie 1B", TableColumnsEnum.MAX, PeriodeUnitat.DIA),
                col(ind2Id, "Serie 2B", TableColumnsEnum.MIN, PeriodeUnitat.MES),
                col(ind3Id, "Serie 3", TableColumnsEnum.SUM, null))));

        assertThat(resp1.getIndicadorsInfo()).hasSize(3);
        List<IndicadorTaulaEntity> afterV2 = loadIndicadorsInFreshTx(id);
        assertThat(afterV2).hasSize(3);
        assertThat(afterV2).extracting(IndicadorTaulaEntity::getTitol)
                .containsExactly("Serie 1B", "Serie 2B", "Serie 3");
        assertThat(indicadorTaulaRepository.count()).isEqualTo(3);

        // Redueix a 1 sèrie
        EstadisticaGraficWidget resp2 = simulateUpdate(id, varisResource("W-VARIS-V3", List.of(
                col(ind3Id, "Nomes 3", TableColumnsEnum.FINAL, null))));

        assertThat(resp2.getIndicadorsInfo()).hasSize(1);
        List<IndicadorTaulaEntity> afterV3 = loadIndicadorsInFreshTx(id);
        assertThat(afterV3).hasSize(1);
        assertThat(afterV3.get(0).getTitol()).isEqualTo("Nomes 3");
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Transició VARIS_INDICADORS -> UN_INDICADOR elimina totes les files residuals")
    void transicioVarisAUnIndicador_eliminaResidualsIBDCoherent() {
        Long id = simulateCreate(varisResource("W-TRANS-1", List.of(
                col(ind1Id, "S1", TableColumnsEnum.SUM, null),
                col(ind2Id, "S2", TableColumnsEnum.SUM, null),
                col(ind3Id, "S3", TableColumnsEnum.SUM, null))));
        assertThat(indicadorTaulaRepository.count()).isEqualTo(3);

        EstadisticaGraficWidget resp = simulateUpdate(id, unIndicadorResource("W-TRANS-1", ind2Id, "Principal", TableColumnsEnum.MAX));

        assertThat(resp.getTitolIndicador()).isEqualTo("Principal");
        assertThat(resp.getIndicador().getId()).isEqualTo(ind2Id);
        List<IndicadorTaulaEntity> rows = loadIndicadorsInFreshTx(id);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getTitol()).isEqualTo("Principal");
        assertThat(rows.get(0).getIndicador().getId()).isEqualTo(ind2Id);
        assertThat(rows.get(0).getRol()).isNull();
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Transicions UN_INDICADOR -> DOS_INDICADORS -> actualització -> UN_INDICADOR")
    void transicionsUnDosUnIndicador_persisteixIEliminaMaximCorrectament() {
        Long id = simulateCreate(unIndicadorResource("W-GAUGE", ind1Id, "Inicial", TableColumnsEnum.SUM));
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);

        // UN_INDICADOR -> DOS_INDICADORS
        EstadisticaGraficWidget respDos = simulateUpdate(id, dosIndicadorsResource("W-GAUGE", ind1Id, "Valor", ind2Id, "Maxim"));
        assertThat(respDos.getTitolIndicador()).isEqualTo("Valor");
        assertThat(respDos.getTitolIndicadorMax()).isEqualTo("Maxim");
        List<IndicadorTaulaEntity> rowsDos = loadIndicadorsInFreshTx(id);
        assertThat(rowsDos).hasSize(2);
        assertThat(rowsDos).extracting(IndicadorTaulaEntity::getRol)
                .containsExactlyInAnyOrder(IndicadorRolEnum.VALOR, IndicadorRolEnum.MAXIM);
        assertThat(indicadorTaulaRepository.count()).isEqualTo(2);

        // Actualització dins DOS_INDICADORS
        EstadisticaGraficWidget respDos2 = simulateUpdate(id, dosIndicadorsResource("W-GAUGE-2", ind2Id, "Valor 2", ind3Id, "Maxim 2"));
        assertThat(respDos2.getIndicador().getId()).isEqualTo(ind2Id);
        assertThat(respDos2.getIndicadorMax().getId()).isEqualTo(ind3Id);
        assertThat(indicadorTaulaRepository.count()).isEqualTo(2);

        // DOS_INDICADORS -> UN_INDICADOR (elimina la fila MAXIM i deixa rol = null)
        EstadisticaGraficWidget respUn = simulateUpdate(id, unIndicadorResource("W-GAUGE-3", ind3Id, "Tornat a Un", TableColumnsEnum.FINAL));
        assertThat(respUn.getTitolIndicador()).isEqualTo("Tornat a Un");
        assertThat(respUn.getIndicadorMax()).isNull();
        List<IndicadorTaulaEntity> rowsUn = loadIndicadorsInFreshTx(id);
        assertThat(rowsUn).hasSize(1);
        assertThat(rowsUn.get(0).getTitol()).isEqualTo("Tornat a Un");
        assertThat(rowsUn.get(0).getIndicador().getId()).isEqualTo(ind3Id);
        assertThat(rowsUn.get(0).getRol()).isNull();
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Transició UN_INDICADOR -> VARIS_INDICADORS elimina la fila anterior i crea les noves")
    void transicioUnAVarisIndicadors_substitueixCorrectament() {
        Long id = simulateCreate(unIndicadorResource("W-U2V", ind1Id, "Unic", TableColumnsEnum.SUM));
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);

        EstadisticaGraficWidget resp = simulateUpdate(id, varisResource("W-U2V", List.of(
                col(ind2Id, "Var A", TableColumnsEnum.SUM, null),
                col(ind3Id, "Var B", TableColumnsEnum.MAX, PeriodeUnitat.DIA))));

        assertThat(resp.getIndicadorsInfo()).hasSize(2);
        List<IndicadorTaulaEntity> rows = loadIndicadorsInFreshTx(id);
        assertThat(rows).hasSize(2);
        assertThat(rows).extracting(IndicadorTaulaEntity::getTitol).containsExactly("Var A", "Var B");
        assertThat(indicadorTaulaRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Actualització només de fills sense modificar camps del pare persisteix i no genera StaleStateException")
    void actualitzacioNomesFillsSenseCanvisAlPare_persisteixCorrectament() {
        Long id = simulateCreate(unIndicadorResource("W-SAME-PARENT", ind1Id, "Titol 1", TableColumnsEnum.SUM));

        // Mateixos camps al pare (titol, tipusGrafic, tipusDades, tempsAgrupacio), només canvia l'indicador fill
        EstadisticaGraficWidget resp = simulateUpdate(id, unIndicadorResource("W-SAME-PARENT", ind2Id, "Titol 2", TableColumnsEnum.MIN));

        assertThat(resp.getTitolIndicador()).isEqualTo("Titol 2");
        assertThat(resp.getAgregacio()).isEqualTo(TableColumnsEnum.MIN);
        assertThat(resp.getIndicador().getId()).isEqualTo(ind2Id);
        List<IndicadorTaulaEntity> rows = loadIndicadorsInFreshTx(id);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getTitol()).isEqualTo("Titol 2");
        assertThat(rows.get(0).getAgregacio()).isEqualTo(TableColumnsEnum.MIN);
        assertThat(rows.get(0).getIndicador().getId()).isEqualTo(ind2Id);
        assertThat(indicadorTaulaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Eliminar el widget elimina en cascada totes les files d'indicadorsInfo")
    void eliminarWidget_eliminaEnCascadaIndicadorsInfo() {
        Long id = simulateCreate(varisResource("W-DEL", List.of(
                col(ind1Id, "S1", TableColumnsEnum.SUM, null),
                col(ind2Id, "S2", TableColumnsEnum.MAX, PeriodeUnitat.DIA))));
        assertThat(indicadorTaulaRepository.count()).isEqualTo(2);

        tx.executeWithoutResult(status -> {
            EstadisticaGraficWidgetEntity w = widgetRepository.findById(id).orElseThrow();
            widgetRepository.delete(w);
            widgetRepository.flush();
        });

        assertThat(widgetRepository.findById(id)).isEmpty();
        assertThat(indicadorTaulaRepository.count()).isEqualTo(0);
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EnableJpaAuditing
    @EntityScan(basePackages = "es.caib.comanda.estadistica.persist.entity")
    @EnableJpaRepositories(
            basePackages = "es.caib.comanda.estadistica.persist.repository",
            excludeFilters = @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = FetRepository.class
            ),
            repositoryBaseClass = BaseRepositoryImpl.class
    )
    @Import(EstadisticaGraficWidgetHelper.class)
    static class JpaTestConfig {
        @Bean
        AuditorAware<String> auditorAware() {
            return () -> Optional.of("test-user");
        }
    }
}
