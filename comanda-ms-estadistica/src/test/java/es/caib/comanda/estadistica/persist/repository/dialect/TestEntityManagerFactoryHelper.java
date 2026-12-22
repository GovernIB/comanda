package es.caib.comanda.estadistica.persist.repository.dialect;

import es.caib.comanda.estadistica.persist.repository.FetRepositoryCustomImpl;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.test.util.ReflectionTestUtils;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import java.util.Properties;

/**
 * Utilitat de proves per arrencar un {@link EntityManagerFactory} mínim de Hibernate sobre un {@link DataSource}
 * real (PostgreSQL, Oracle o H2) sense aixecar el context complet de Spring Boot, i construir un
 * {@link FetRepositoryCustomImpl} i {@link FetRepositoryDialectFactory} funcionals per validar el flux complet
 * (binding de {@code LocalDate}, indexació posicional {@code Object[]}, formatació de cel·les i percentatges).
 */
public final class TestEntityManagerFactoryHelper {

    private TestEntityManagerFactoryHelper() {
    }

    public static Handle create(DataSource dataSource, String hibernateDialectClassName) {
        LocalContainerEntityManagerFactoryBean factoryBean = new LocalContainerEntityManagerFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setPackagesToScan(TestEntityManagerFactoryHelper.class.getPackageName());
        factoryBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Properties jpaProperties = new Properties();
        jpaProperties.put("hibernate.dialect", hibernateDialectClassName);
        jpaProperties.put("hibernate.hbm2ddl.auto", "none");
        jpaProperties.put("hibernate.temp.use_jdbc_metadata_defaults", "false");
        factoryBean.setJpaProperties(jpaProperties);
        factoryBean.afterPropertiesSet();

        EntityManagerFactory emf = factoryBean.getObject();
        FetRepositoryDialectFactory dialectFactory = createDialectFactory(emf);
        EntityManager entityManager = emf.createEntityManager();
        FetRepositoryCustomImpl repository = new FetRepositoryCustomImpl(dialectFactory);
        ReflectionTestUtils.setField(repository, "entityManager", entityManager);

        return new Handle(factoryBean, emf, entityManager, dialectFactory, repository);
    }

    public static FetRepositoryDialectFactory createDialectFactory(EntityManagerFactory emf) {
        FetRepositoryDialectFactory dialectFactory = new FetRepositoryDialectFactory();
        ReflectionTestUtils.setField(dialectFactory, "oracleFetRepositoryDialect", new OracleFetRepositoryDialect());
        ReflectionTestUtils.setField(dialectFactory, "postgreSQLFetRepositoryDialect", new PostgreSQLFetRepositoryDialect());
        ReflectionTestUtils.setField(dialectFactory, "entityManagerFactory", emf);
        dialectFactory.init();
        return dialectFactory;
    }

    public static final class Handle implements AutoCloseable {
        private final LocalContainerEntityManagerFactoryBean factoryBean;
        private final EntityManagerFactory entityManagerFactory;
        private final EntityManager entityManager;
        private final FetRepositoryDialectFactory dialectFactory;
        private final FetRepositoryCustomImpl repository;

        private Handle(LocalContainerEntityManagerFactoryBean factoryBean,
                       EntityManagerFactory entityManagerFactory,
                       EntityManager entityManager,
                       FetRepositoryDialectFactory dialectFactory,
                       FetRepositoryCustomImpl repository) {
            this.factoryBean = factoryBean;
            this.entityManagerFactory = entityManagerFactory;
            this.entityManager = entityManager;
            this.dialectFactory = dialectFactory;
            this.repository = repository;
        }

        public EntityManagerFactory entityManagerFactory() {
            return entityManagerFactory;
        }

        public EntityManager entityManager() {
            return entityManager;
        }

        public FetRepositoryDialectFactory dialectFactory() {
            return dialectFactory;
        }

        public FetRepositoryCustomImpl repository() {
            return repository;
        }

        @Override
        public void close() {
            if (entityManager != null && entityManager.isOpen()) {
                entityManager.close();
            }
            if (factoryBean != null) {
                factoryBean.destroy();
            }
        }
    }
}
