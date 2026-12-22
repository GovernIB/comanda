package es.caib.comanda.estadistica.logic.helper;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import es.caib.comanda.estadistica.persist.repository.dialect.TestEntityManagerFactoryHelper;
import org.hibernate.dialect.PostgreSQL10Dialect;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Executa {@link AbstractEstadisticaPipelineValuesTest} contra un PostgreSQL 15 real (Testcontainers), amb
 * l'esquema mínim de {@code com_est_temps} / {@code com_est_fet} (columnes JSON de tipus {@code VARCHAR},
 * com a Liquibase). S'utilitza intencionadament PostgreSQL 15 (no 16) perquè les subconsultes
 * {@code FROM (...)} sense àlies fallin immediatament.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgreSQLEstadisticaPipelineValuesTest extends AbstractEstadisticaPipelineValuesTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine");

    private static HikariDataSource dataSource;
    private static NamedParameterJdbcTemplate jdbcTemplate;
    private static TestEntityManagerFactoryHelper.Handle emfHandle;

    @BeforeAll
    static void setUpDatabase() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(POSTGRES.getJdbcUrl());
        config.setUsername(POSTGRES.getUsername());
        config.setPassword(POSTGRES.getPassword());
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(1);
        dataSource = new HikariDataSource(config);
        jdbcTemplate = new NamedParameterJdbcTemplate(dataSource);

        jdbcTemplate.getJdbcTemplate().execute(
                "CREATE TABLE com_est_temps (" +
                        "id BIGINT PRIMARY KEY, " +
                        "data DATE NOT NULL, " +
                        "anualitat INT NOT NULL, " +
                        "trimestre INT NOT NULL, " +
                        "mes INT NOT NULL, " +
                        "setmana INT NOT NULL, " +
                        "dia INT NOT NULL, " +
                        "dia_setmana VARCHAR(2) NOT NULL)");
        jdbcTemplate.getJdbcTemplate().execute(
                "CREATE TABLE com_est_fet (" +
                        "id BIGINT PRIMARY KEY, " +
                        "temps_id BIGINT NOT NULL, " +
                        "dimensions_json VARCHAR(4000), " +
                        "indicadors_json VARCHAR(4000), " +
                        "entorn_app_id BIGINT NOT NULL)");

        emfHandle = TestEntityManagerFactoryHelper.create(dataSource, PostgreSQL10Dialect.class.getName());
    }

    @AfterAll
    static void tearDownDatabase() {
        if (emfHandle != null) {
            emfHandle.close();
        }
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @Override
    protected TestEntityManagerFactoryHelper.Handle emfHandle() {
        return emfHandle;
    }

    @Override
    protected NamedParameterJdbcTemplate jdbc() {
        return jdbcTemplate;
    }
}
