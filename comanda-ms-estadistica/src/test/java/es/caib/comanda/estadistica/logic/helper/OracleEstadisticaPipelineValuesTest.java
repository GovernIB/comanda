package es.caib.comanda.estadistica.logic.helper;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetItem;
import es.caib.comanda.estadistica.logic.intf.model.consulta.InformeWidgetSimpleItem;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.dialect.TestEntityManagerFactoryHelper;
import org.hibernate.dialect.Oracle12cDialect;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.containers.wait.strategy.LogMessageWaitStrategy;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.oracle.OracleContainer;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static es.caib.comanda.estadistica.logic.helper.EstadisticaPipelineTestFixture.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Executa {@link AbstractEstadisticaPipelineValuesTest} contra un Oracle real (Testcontainers,
 * {@code gvenzl/oracle-free:23-slim-faststart}), amb l'esquema mínim de {@code com_est_temps} /
 * {@code com_est_fet} ({@code NUMBER(19)} / {@code VARCHAR2(4000)}). Inclou una prova específica amb
 * {@code NLS_NUMERIC_CHARACTERS = ',.'} per verificar el parseig segur de decimals (`12.5`) sense
 * {@code ORA-01722}.
 */
@Testcontainers(disabledWithoutDocker = true)
class OracleEstadisticaPipelineValuesTest extends AbstractEstadisticaPipelineValuesTest {

    @Container
    private static final OracleContainer ORACLE = new OracleContainer("gvenzl/oracle-free:23-slim-faststart")
            .waitingFor(new LogMessageWaitStrategy()
                    .withRegEx(".*DATABASE IS READY TO USE!.*\\s")
                    .withTimes(1)
                    .withStartupTimeout(Duration.ofMinutes(5)));

    private static HikariDataSource dataSource;
    private static NamedParameterJdbcTemplate jdbcTemplate;
    private static TestEntityManagerFactoryHelper.Handle emfHandle;

    @BeforeAll
    static void setUpDatabase() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(ORACLE.getJdbcUrl());
        config.setUsername(ORACLE.getUsername());
        config.setPassword(ORACLE.getPassword());
        config.setDriverClassName("oracle.jdbc.OracleDriver");
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(1);
        dataSource = new HikariDataSource(config);
        jdbcTemplate = new NamedParameterJdbcTemplate(dataSource);

        jdbcTemplate.getJdbcTemplate().execute(
                "CREATE TABLE com_est_temps (" +
                        "id NUMBER(19) PRIMARY KEY, " +
                        "data DATE NOT NULL, " +
                        "anualitat NUMBER(4) NOT NULL, " +
                        "trimestre NUMBER(1) NOT NULL, " +
                        "mes NUMBER(2) NOT NULL, " +
                        "setmana NUMBER(2) NOT NULL, " +
                        "dia NUMBER(2) NOT NULL, " +
                        "dia_setmana VARCHAR2(2) NOT NULL)");
        jdbcTemplate.getJdbcTemplate().execute(
                "CREATE TABLE com_est_fet (" +
                        "id NUMBER(19) PRIMARY KEY, " +
                        "temps_id NUMBER(19) NOT NULL, " +
                        "dimensions_json VARCHAR2(4000), " +
                        "indicadors_json VARCHAR2(4000), " +
                        "entorn_app_id NUMBER(19) NOT NULL)");

        emfHandle = TestEntityManagerFactoryHelper.create(dataSource, Oracle12cDialect.class.getName());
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

    @Test
    void simpleWidget_oracleNlsCommaDecimal_parsesDecimalCleanly() {
        HikariConfig nlsConfig = new HikariConfig();
        nlsConfig.setJdbcUrl(ORACLE.getJdbcUrl());
        nlsConfig.setUsername(ORACLE.getUsername());
        nlsConfig.setPassword(ORACLE.getPassword());
        nlsConfig.setDriverClassName("oracle.jdbc.OracleDriver");
        nlsConfig.setMaximumPoolSize(1);
        nlsConfig.setMinimumIdle(1);
        nlsConfig.setConnectionInitSql("ALTER SESSION SET NLS_NUMERIC_CHARACTERS = ',.'");

        try (HikariDataSource nlsDataSource = new HikariDataSource(nlsConfig);
             TestEntityManagerFactoryHelper.Handle nlsHandle =
                     TestEntityManagerFactoryHelper.create(nlsDataSource, Oracle12cDialect.class.getName())) {
            Map<Long, DashboardItemEntity> localStore = new HashMap<>();
            ConsultaEstadisticaHelper nlsHelper = buildHelper(nlsHandle, localStore,
                    Collections.singletonList(indVisites),
                    Collections.emptyMap(),
                    Arrays.asList(dimDepartament, dimCanal));

            EstadisticaSimpleWidgetEntity widget = simpleWidget(
                    "NLS-DEC", indVisites, TableColumnsEnum.SUM, null, DECIMAL_START, DECIMAL_END);
            DashboardItemEntity item = dashboardItem(widget);
            localStore.put(item.getId(), item);

            InformeWidgetItem result = nlsHelper.getDadesWidget(item, false, null);
            assertThat(result).isInstanceOf(InformeWidgetSimpleItem.class);
            assertThat(result.isError()).isFalse();
            assertThat(((InformeWidgetSimpleItem) result).getValor()).isEqualTo("12.5");
        }
    }
}
