package es.caib.comanda.estadistica.logic.helper;

import es.caib.comanda.estadistica.logic.intf.model.consulta.DashboardFiltreSeleccio;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.GraficValueTypeEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.IndicadorRolEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.OrdreDireccioEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TableColumnsEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficDataEnum;
import es.caib.comanda.estadistica.logic.intf.model.enumerats.TipusGraficEnum;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Dimensio;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.Indicador;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTaula;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.IndicadorTipus;
import es.caib.comanda.estadistica.logic.intf.model.estadistiques.OperadorFormulaEnum;
import es.caib.comanda.estadistica.logic.intf.model.periode.Periode;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAbsolutTipus;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAlineacio;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeAnchor;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeMode;
import es.caib.comanda.estadistica.logic.intf.model.periode.PeriodeUnitat;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaGraficWidget;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaSimpleWidget;
import es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaTaulaWidget;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardEntity;
import es.caib.comanda.estadistica.persist.entity.dashboard.DashboardItemEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.DimensioValorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorFormulaTermeEntity;
import es.caib.comanda.estadistica.persist.entity.estadistiques.IndicadorTaulaEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaGraficWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaSimpleWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaTaulaWidgetEntity;
import es.caib.comanda.estadistica.persist.entity.widget.EstadisticaWidgetEntity;
import es.caib.comanda.estadistica.persist.repository.FetRepository;
import es.caib.comanda.estadistica.persist.repository.FetRepositoryCustom;
import es.caib.comanda.estadistica.persist.repository.FetRepositoryCustomImpl;
import es.caib.comanda.ms.logic.intf.model.ResourceReference;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Dades deterministes, factories d'entitats/models i proxy JDK de {@link FetRepository} compartits per
 * {@link AbstractEstadisticaPipelineValuesTest} sobre PostgreSQL 15 i Oracle.
 *
 * <p><b>Resum de les finestres temporals (totes amb entornAppId = 1, excepte el fet 13 de soroll amb entornAppId = 2):</b></p>
 * <pre>
 * Finestra principal (2024-01-01 .. 2024-04-30):
 *   t=101 2024-01-05 (W01) fet  1: dept=RRHH      canal=web        sessions=3                          (sense visites)
 *   t=102 2024-01-08 (W02) fet  2: dept=RRHH      canal=web        visites=0   rebutjats=0             (zero explícit)
 *   t=103 2024-01-10 (W02) fet  3: dept=RRHH      canal=web        visites=10  rebutjats=2 sessions=2 ind-llarg=5
 *   t=103 2024-01-10 (W02) fet  4: dept=O'Higgins canal=web        visites=100 rebutjats=10            (cometa simple)
 *   t=103 2024-01-10 (W02) fet  5: (sense dept)   canal=web        visites=4                           (dept NULL)
 *   t=104 2024-01-20 (W03) fet  6: dept=RRHH      canal=presencial visites=20  rebutjats=5 sessions=4 ind-llarg=15
 *   t=105 2024-01-30 (W05) fet  7: dept=dept-a    canal=web        visites=8   sessions=1              (gen, setmana 5)
 *   t=106 2024-02-02 (W05) fet  8: dept=dept_a    canal=web        visites=12  sessions=3              (feb, setmana 5)
 *   t=107 2024-02-15 (W07) fet  9: dept=IT        canal=web        visites=5   rebutjats=1 sessions=1
 *   t=108 2024-03-12 (W11) fet 10: dept=Educació  canal=presencial visites=15  rebutjats=3             (accent, fila única)
 *   t=109 2024-04-05 (W14) fet 11: dept=IT        canal=presencial visites=7   rebutjats=2
 *   t=110 2025-01-10 (W02) fet 12: dept=RRHH      canal=web        visites=50  sessions=5              (any 2025)
 *   t=103 2024-01-10 (W02) fet 13: dept=RRHH      canal=web        visites=99999 rebutjats=99999 sessions=99999 [entornAppId=2]
 *
 * Subfinestres aïllades:
 *   Decimal       (2024-05-01..2024-05-05): fet 14 2024-05-02 visites=12.5
 *   Negatiu petit (2024-05-10..2024-05-12): fet 15 2024-05-11 visites=-0.001
 *   Cancel·lació  (2024-06-01..2024-06-10): fet 16 2024-06-03 RRHH visites=50; fet 17 2024-06-05 IT visites=-50 (total=0)
 *   Pos/Neg mixt  (2024-07-01..2024-07-10): fet 18 2024-07-02 RRHH visites=20; fet 19 2024-07-04 IT visites=-5; fet 20 2024-07-06 Educació visites=10
 *   Fórmula mixta (2024-08-01..2024-08-10): fet 21 2024-08-02 visites=10 rebutjats=4 (net=6); fet 22 2024-08-04 visites=10 (net=10); fet 23 2024-08-06 sessions=7 (net=NULL)
 *   Fórmula nul·la(2024-08-20..2024-08-25): fet 24 2024-08-22 sessions=9 (net=NULL)
 *   Comparació    (2024-09-01..2024-11-10): fet 25 2024-09-05 visites=20; fet 26 2024-09-15 visites=30; fet 27 2024-10-15 visites=15
 *   Zero dates    (2024-11-15..2024-11-25): fet 28 2024-11-18 visites=0; fet 29 2024-11-22 visites=0
 * </pre>
 */
final class EstadisticaPipelineTestFixture {

    static final long ENTORN_APP_ID = 1L;
    static final long OTHER_ENTORN_APP_ID = 2L;
    static final long APP_ID = 100L;
    static final long ENTORN_ID = 10L;
    static final String ENTORN_CODI = "PRO";

    static final String IND_VISITES = "visites";
    static final String IND_REBUTJATS = "rebutjats";
    static final String IND_SESSIONS = "sessions";
    static final String IND_LONG_CODE = "ind-molt-llarg-per-provar-truncament-i-sanititzacio";
    static final String IND_FORMULA_NETES = "visites_netes";
    static final String IND_FORMULA_BUIDA = "formula_buida";

    static final String DIM_DEPARTAMENT = "departament";
    static final String DIM_CANAL = "canal";

    // Date windows
    static final LocalDate MAIN_START = LocalDate.of(2024, 1, 1);
    static final LocalDate MAIN_END = LocalDate.of(2024, 4, 30);
    static final LocalDate YEAR_2025_END = LocalDate.of(2025, 1, 31);
    static final LocalDate CROSS_MONTH_WEEK_START = LocalDate.of(2024, 1, 29);
    static final LocalDate CROSS_MONTH_WEEK_END = LocalDate.of(2024, 2, 4);
    static final LocalDate SINGLE_ROW_START = LocalDate.of(2024, 3, 10);
    static final LocalDate SINGLE_ROW_END = LocalDate.of(2024, 3, 15);
    static final LocalDate DECIMAL_START = LocalDate.of(2024, 5, 1);
    static final LocalDate DECIMAL_END = LocalDate.of(2024, 5, 5);
    static final LocalDate TINY_NEG_START = LocalDate.of(2024, 5, 10);
    static final LocalDate TINY_NEG_END = LocalDate.of(2024, 5, 12);
    static final LocalDate CANCEL_START = LocalDate.of(2024, 6, 1);
    static final LocalDate CANCEL_END = LocalDate.of(2024, 6, 10);
    static final LocalDate MIXED_NEG_START = LocalDate.of(2024, 7, 1);
    static final LocalDate MIXED_NEG_END = LocalDate.of(2024, 7, 10);
    static final LocalDate FORMULA_START = LocalDate.of(2024, 8, 1);
    static final LocalDate FORMULA_END = LocalDate.of(2024, 8, 10);
    static final LocalDate FORMULA_NULL_START = LocalDate.of(2024, 8, 20);
    static final LocalDate FORMULA_NULL_END = LocalDate.of(2024, 8, 25);
    static final LocalDate CMP_POS_START = LocalDate.of(2024, 9, 11);
    static final LocalDate CMP_POS_END = LocalDate.of(2024, 9, 20);
    static final LocalDate CMP_PREV_ZERO_START = LocalDate.of(2024, 10, 11);
    static final LocalDate CMP_PREV_ZERO_END = LocalDate.of(2024, 10, 20);
    static final LocalDate CMP_NEG_START = LocalDate.of(2024, 10, 21);
    static final LocalDate CMP_NEG_END = LocalDate.of(2024, 10, 30);
    static final LocalDate CMP_BOTH_ZERO_START = LocalDate.of(2024, 11, 1);
    static final LocalDate CMP_BOTH_ZERO_END = LocalDate.of(2024, 11, 10);
    static final LocalDate ZERO_DATE_START = LocalDate.of(2024, 11, 15);
    static final LocalDate ZERO_DATE_END = LocalDate.of(2024, 11, 25);

    private static final AtomicLong ID_SEQ = new AtomicLong(1000L);

    private EstadisticaPipelineTestFixture() {
    }

    static long nextId() {
        return ID_SEQ.incrementAndGet();
    }

    static void seedData(NamedParameterJdbcTemplate jdbc) {
        // Window 1: main multi-span calendar with gaps + 2025 row
        insertTemps(jdbc, 101L, LocalDate.of(2024, 1, 5), 2024, 1, 1, 1, 5);
        insertTemps(jdbc, 102L, LocalDate.of(2024, 1, 8), 2024, 1, 1, 2, 8);
        insertTemps(jdbc, 103L, LocalDate.of(2024, 1, 10), 2024, 1, 1, 2, 10);
        insertTemps(jdbc, 104L, LocalDate.of(2024, 1, 20), 2024, 1, 1, 3, 20);
        insertTemps(jdbc, 105L, LocalDate.of(2024, 1, 30), 2024, 1, 1, 5, 30);
        insertTemps(jdbc, 106L, LocalDate.of(2024, 2, 2), 2024, 1, 2, 5, 2);
        insertTemps(jdbc, 107L, LocalDate.of(2024, 2, 15), 2024, 1, 2, 7, 15);
        insertTemps(jdbc, 108L, LocalDate.of(2024, 3, 12), 2024, 1, 3, 11, 12);
        insertTemps(jdbc, 109L, LocalDate.of(2024, 4, 5), 2024, 2, 4, 14, 5);
        insertTemps(jdbc, 110L, LocalDate.of(2025, 1, 10), 2025, 1, 1, 2, 10);

        // Sub-windows
        insertTemps(jdbc, 201L, LocalDate.of(2024, 5, 2), 2024, 2, 5, 18, 2);
        insertTemps(jdbc, 202L, LocalDate.of(2024, 5, 11), 2024, 2, 5, 19, 11);
        insertTemps(jdbc, 203L, LocalDate.of(2024, 6, 3), 2024, 2, 6, 23, 3);
        insertTemps(jdbc, 204L, LocalDate.of(2024, 6, 5), 2024, 2, 6, 23, 5);
        insertTemps(jdbc, 205L, LocalDate.of(2024, 7, 2), 2024, 3, 7, 27, 2);
        insertTemps(jdbc, 206L, LocalDate.of(2024, 7, 4), 2024, 3, 7, 27, 4);
        insertTemps(jdbc, 207L, LocalDate.of(2024, 7, 6), 2024, 3, 7, 27, 6);
        insertTemps(jdbc, 208L, LocalDate.of(2024, 8, 2), 2024, 3, 8, 31, 2);
        insertTemps(jdbc, 209L, LocalDate.of(2024, 8, 4), 2024, 3, 8, 31, 4);
        insertTemps(jdbc, 210L, LocalDate.of(2024, 8, 6), 2024, 3, 8, 31, 6);
        insertTemps(jdbc, 211L, LocalDate.of(2024, 8, 22), 2024, 3, 8, 34, 22);
        insertTemps(jdbc, 212L, LocalDate.of(2024, 9, 5), 2024, 3, 9, 36, 5);
        insertTemps(jdbc, 213L, LocalDate.of(2024, 9, 15), 2024, 3, 9, 37, 15);
        insertTemps(jdbc, 214L, LocalDate.of(2024, 10, 15), 2024, 4, 10, 42, 15);
        insertTemps(jdbc, 215L, LocalDate.of(2024, 11, 18), 2024, 4, 11, 47, 18);
        insertTemps(jdbc, 216L, LocalDate.of(2024, 11, 22), 2024, 4, 11, 47, 22);

        // Window 1 facts
        insertFet(jdbc, 1L, ENTORN_APP_ID, 101L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"sessions\":3}");
        insertFet(jdbc, 2L, ENTORN_APP_ID, 102L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":0,\"rebutjats\":0}");
        insertFet(jdbc, 3L, ENTORN_APP_ID, 103L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":10,\"rebutjats\":2,\"sessions\":2,\"" + IND_LONG_CODE + "\":5}");
        insertFet(jdbc, 4L, ENTORN_APP_ID, 103L, "{\"departament\":\"O'Higgins\",\"canal\":\"web\"}",
                "{\"visites\":100,\"rebutjats\":10}");
        insertFet(jdbc, 5L, ENTORN_APP_ID, 103L, "{\"canal\":\"web\"}",
                "{\"visites\":4}");
        insertFet(jdbc, 6L, ENTORN_APP_ID, 104L, "{\"departament\":\"RRHH\",\"canal\":\"presencial\"}",
                "{\"visites\":20,\"rebutjats\":5,\"sessions\":4,\"" + IND_LONG_CODE + "\":15}");
        insertFet(jdbc, 7L, ENTORN_APP_ID, 105L, "{\"departament\":\"dept-a\",\"canal\":\"web\"}",
                "{\"visites\":8,\"sessions\":1}");
        insertFet(jdbc, 8L, ENTORN_APP_ID, 106L, "{\"departament\":\"dept_a\",\"canal\":\"web\"}",
                "{\"visites\":12,\"sessions\":3}");
        insertFet(jdbc, 9L, ENTORN_APP_ID, 107L, "{\"departament\":\"IT\",\"canal\":\"web\"}",
                "{\"visites\":5,\"rebutjats\":1,\"sessions\":1}");
        insertFet(jdbc, 10L, ENTORN_APP_ID, 108L, "{\"departament\":\"Educació\",\"canal\":\"presencial\"}",
                "{\"visites\":15,\"rebutjats\":3}");
        insertFet(jdbc, 11L, ENTORN_APP_ID, 109L, "{\"departament\":\"IT\",\"canal\":\"presencial\"}",
                "{\"visites\":7,\"rebutjats\":2}");
        insertFet(jdbc, 12L, ENTORN_APP_ID, 110L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":50,\"sessions\":5}");
        insertFet(jdbc, 13L, OTHER_ENTORN_APP_ID, 103L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":99999,\"rebutjats\":99999,\"sessions\":99999}");

        // Sub-window facts
        insertFet(jdbc, 14L, ENTORN_APP_ID, 201L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":12.5}");
        insertFet(jdbc, 15L, ENTORN_APP_ID, 202L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":-0.001}");
        insertFet(jdbc, 16L, ENTORN_APP_ID, 203L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":50}");
        insertFet(jdbc, 17L, ENTORN_APP_ID, 204L, "{\"departament\":\"IT\",\"canal\":\"web\"}",
                "{\"visites\":-50}");
        insertFet(jdbc, 18L, ENTORN_APP_ID, 205L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":20}");
        insertFet(jdbc, 19L, ENTORN_APP_ID, 206L, "{\"departament\":\"IT\",\"canal\":\"web\"}",
                "{\"visites\":-5}");
        insertFet(jdbc, 20L, ENTORN_APP_ID, 207L, "{\"departament\":\"Educació\",\"canal\":\"web\"}",
                "{\"visites\":10}");
        insertFet(jdbc, 21L, ENTORN_APP_ID, 208L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":10,\"rebutjats\":4}");
        insertFet(jdbc, 22L, ENTORN_APP_ID, 209L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":10}");
        insertFet(jdbc, 23L, ENTORN_APP_ID, 210L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"sessions\":7}");
        insertFet(jdbc, 24L, ENTORN_APP_ID, 211L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"sessions\":9}");
        insertFet(jdbc, 25L, ENTORN_APP_ID, 212L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":20}");
        insertFet(jdbc, 26L, ENTORN_APP_ID, 213L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":30}");
        insertFet(jdbc, 27L, ENTORN_APP_ID, 214L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":15}");
        insertFet(jdbc, 28L, ENTORN_APP_ID, 215L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":0}");
        insertFet(jdbc, 29L, ENTORN_APP_ID, 216L, "{\"departament\":\"RRHH\",\"canal\":\"web\"}",
                "{\"visites\":0}");
    }

    static void cleanData(NamedParameterJdbcTemplate jdbc) {
        jdbc.getJdbcTemplate().update("DELETE FROM com_est_fet");
        jdbc.getJdbcTemplate().update("DELETE FROM com_est_temps");
    }

    private static void insertTemps(NamedParameterJdbcTemplate jdbc, long id, LocalDate data,
                                    int any, int trimestre, int mes, int setmana, int dia) {
        jdbc.update("INSERT INTO com_est_temps (id, data, anualitat, trimestre, mes, setmana, dia, dia_setmana) " +
                        "VALUES (:id, :data, :any, :trimestre, :mes, :setmana, :dia, :diaSetmana)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("data", Date.valueOf(data))
                        .addValue("any", any)
                        .addValue("trimestre", trimestre)
                        .addValue("mes", mes)
                        .addValue("setmana", setmana)
                        .addValue("dia", dia)
                        .addValue("diaSetmana", "1"));
    }

    private static void insertFet(NamedParameterJdbcTemplate jdbc, long id, long entornAppId, long tempsId,
                                  String dimensionsJson, String indicadorsJson) {
        jdbc.update("INSERT INTO com_est_fet (id, temps_id, dimensions_json, indicadors_json, entorn_app_id) " +
                        "VALUES (:id, :tempsId, :dimensions, :indicadors, :entornAppId)",
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("tempsId", tempsId)
                        .addValue("dimensions", dimensionsJson)
                        .addValue("indicadors", indicadorsJson)
                        .addValue("entornAppId", entornAppId));
    }

    static FetRepository createFetRepositoryProxy(FetRepositoryCustomImpl delegate) {
        return (FetRepository) Proxy.newProxyInstance(
                FetRepository.class.getClassLoader(),
                new Class<?>[]{FetRepository.class},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return invokeObjectMethod(proxy, method, args);
                    }
                    if (method.getDeclaringClass() == FetRepositoryCustom.class) {
                        try {
                            return method.invoke(delegate, args);
                        } catch (InvocationTargetException e) {
                            throw e.getTargetException();
                        }
                    }
                    throw new UnsupportedOperationException(
                            "Unexpected FetRepository method invoked in pipeline test: " + method.getName());
                });
    }

    private static Object invokeObjectMethod(Object proxy, Method method, Object[] args) {
        switch (method.getName()) {
            case "toString":
                return "FetRepositoryPipelineProxy";
            case "hashCode":
                return System.identityHashCode(proxy);
            case "equals":
                return proxy == args[0];
            default:
                throw new UnsupportedOperationException(method.getName());
        }
    }

    static IndicadorEntity indicadorSimple(long id, String codi, String nom) {
        IndicadorEntity entity = new IndicadorEntity();
        entity.setId(id);
        entity.setCodi(codi);
        entity.setNom(nom);
        entity.setEntornAppId(ENTORN_APP_ID);
        entity.setTipus(IndicadorTipus.SIMPLE);
        return entity;
    }

    static IndicadorEntity indicadorFormula(long id, String codi, String nom) {
        IndicadorEntity entity = new IndicadorEntity();
        entity.setId(id);
        entity.setCodi(codi);
        entity.setNom(nom);
        entity.setEntornAppId(ENTORN_APP_ID);
        entity.setTipus(IndicadorTipus.FORMULA);
        return entity;
    }

    static IndicadorFormulaTermeEntity terme(long id, IndicadorEntity formula, IndicadorEntity component,
                                             OperadorFormulaEnum operador, int ordre) {
        IndicadorFormulaTermeEntity entity = new IndicadorFormulaTermeEntity();
        entity.setId(id);
        entity.setIndicadorFormula(formula);
        entity.setIndicadorComponent(component);
        entity.setOperador(operador);
        entity.setOrdre(ordre);
        return entity;
    }

    static DimensioEntity dimensio(long id, String codi, String nom) {
        DimensioEntity entity = new DimensioEntity();
        entity.setId(id);
        entity.setCodi(codi);
        entity.setNom(nom);
        entity.setEntornAppId(ENTORN_APP_ID);
        return entity;
    }

    static DimensioValorEntity dimensioValor(DimensioEntity dimensio, String valor) {
        DimensioValorEntity entity = new DimensioValorEntity();
        entity.setId(nextId());
        entity.setDimensio(dimensio);
        entity.setValor(valor);
        return entity;
    }

    static IndicadorTaulaEntity indTaula(EstadisticaWidgetEntity<?> widget, IndicadorEntity indicador,
                                         TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio,
                                         String titol, IndicadorRolEnum rol) {
        IndicadorTaulaEntity entity = new IndicadorTaulaEntity();
        entity.setId(nextId());
        entity.setWidget(widget);
        entity.setIndicador(indicador);
        entity.setAgregacio(agregacio);
        entity.setUnitatAgregacio(unitatAgregacio);
        entity.setTitol(titol);
        entity.setRol(rol);
        return entity;
    }

    static DashboardItemEntity dashboardItem(EstadisticaWidgetEntity<?> widget) {
        DashboardEntity dashboard = new DashboardEntity();
        dashboard.setId(1L);
        DashboardItemEntity item = new DashboardItemEntity();
        item.setId(nextId());
        item.setDashboard(dashboard);
        item.setWidget(widget);
        item.setEntornId(ENTORN_ID);
        item.setPosX(0);
        item.setPosY(0);
        item.setWidth(6);
        item.setHeight(4);
        item.setDestacat(false);
        return item;
    }

    static void setAbsolutDateRange(EstadisticaWidgetEntity<?> widget, LocalDate start, LocalDate end) {
        widget.setPeriodeMode(PeriodeMode.ABSOLUT);
        widget.setAbsolutTipus(PeriodeAbsolutTipus.DATE_RANGE);
        widget.setAbsolutDataInici(start);
        widget.setAbsolutDataFi(end);
    }

    static void setRelatiuPeriode(EstadisticaWidgetEntity<?> widget, PeriodeAnchor anchor, int count,
                                  PeriodeUnitat unitat, PeriodeAlineacio alineacio) {
        widget.setPeriodeMode(PeriodeMode.RELATIU);
        widget.setRelatiuPuntReferencia(anchor);
        widget.setRelatiuCount(count);
        widget.setRelatiueUnitat(unitat);
        widget.setRelatiuAlineacio(alineacio);
    }

    static EstadisticaSimpleWidgetEntity simpleWidget(String titol, IndicadorEntity indicador,
                                                      TableColumnsEnum agregacio, PeriodeUnitat unitatAgregacio,
                                                      LocalDate start, LocalDate end) {
        EstadisticaSimpleWidgetEntity widget = new EstadisticaSimpleWidgetEntity();
        widget.setId(nextId());
        widget.setAppId(APP_ID);
        widget.setTitol(titol);
        widget.setUnitat("unitats");
        setAbsolutDateRange(widget, start, end);
        widget.setIndicadorInfo(indTaula(widget, indicador, agregacio, unitatAgregacio, indicador.getNom(), null));
        return widget;
    }

    static EstadisticaGraficWidgetEntity graficWidget(String titol, TipusGraficEnum tipusGrafic,
                                                      TipusGraficDataEnum tipusDades, PeriodeUnitat tempsAgrupacio,
                                                      LocalDate start, LocalDate end) {
        EstadisticaGraficWidgetEntity widget = new EstadisticaGraficWidgetEntity();
        widget.setId(nextId());
        widget.setAppId(APP_ID);
        widget.setTitol(titol);
        widget.setTipusGrafic(tipusGrafic);
        widget.setTipusDades(tipusDades);
        widget.setTempsAgrupacio(tempsAgrupacio);
        widget.setLlegendaX("X");
        widget.setLlegendaY("Y");
        widget.setTipusValors(GraficValueTypeEnum.NUMERIC);
        widget.setIndicadorsInfo(new ArrayList<>());
        setAbsolutDateRange(widget, start, end);
        return widget;
    }

    static EstadisticaTaulaWidgetEntity taulaWidget(String titol, DimensioEntity dimensioAgrupacio,
                                                    String titolAgrupament, LocalDate start, LocalDate end) {
        EstadisticaTaulaWidgetEntity widget = new EstadisticaTaulaWidgetEntity();
        widget.setId(nextId());
        widget.setAppId(APP_ID);
        widget.setTitol(titol);
        widget.setDimensioAgrupacio(dimensioAgrupacio);
        widget.setTitolAgrupament(titolAgrupament);
        widget.setAmagarFilesZero(false);
        widget.setColumnes(new ArrayList<>());
        setAbsolutDateRange(widget, start, end);
        return widget;
    }

    static DashboardFiltreSeleccio filtreDates(LocalDate start, LocalDate end) {
        return DashboardFiltreSeleccio.builder()
                .periode(Periode.builder()
                        .periodeMode(PeriodeMode.ABSOLUT)
                        .absolutTipus(PeriodeAbsolutTipus.DATE_RANGE)
                        .absolutDataInici(start)
                        .absolutDataFi(end)
                        .build())
                .build();
    }

    static DashboardFiltreSeleccio filtreDimension(String codi, List<String> valors) {
        return DashboardFiltreSeleccio.builder()
                .dimensions(Collections.singletonMap(codi, valors))
                .build();
    }

    // ---------------------------------------------------------------- model converters for validator alignment

    static EstadisticaSimpleWidget toSimpleWidgetModel(EstadisticaSimpleWidgetEntity entity) {
        EstadisticaSimpleWidget model = new EstadisticaSimpleWidget();
        copyBaseWidgetModel(entity, model);
        model.setIndicador(ResourceReference.toResourceReference(entity.getIndicadorInfo().getIndicador().getId()));
        model.setTitolIndicador(entity.getIndicadorInfo().getTitol());
        model.setTipusIndicador(entity.getIndicadorInfo().getAgregacio());
        model.setPeriodeIndicador(entity.getIndicadorInfo().getUnitatAgregacio());
        model.setUnitat(entity.getUnitat());
        model.setCompararPeriodeAnterior(entity.isCompararPeriodeAnterior());
        return model;
    }

    static EstadisticaGraficWidget toGraficWidgetModel(EstadisticaGraficWidgetEntity entity) {
        EstadisticaGraficWidget model = new EstadisticaGraficWidget();
        copyBaseWidgetModel(entity, model);
        model.setTipusGrafic(entity.getTipusGrafic());
        model.setTipusDades(entity.getTipusDades());
        model.setTempsAgrupacio(entity.getTempsAgrupacio());
        model.setAgruparPerDimensioDescomposicio(entity.getAgruparPerDimensioDescomposicio());
        model.setTipusValors(entity.getTipusValors());
        model.setLlegendaX(entity.getLlegendaX());
        model.setLlegendaY(entity.getLlegendaY());
        if (entity.getDescomposicioDimensio() != null) {
            model.setDescomposicioDimensio(ResourceReference.toResourceReference(entity.getDescomposicioDimensio().getId()));
        }
        if (TipusGraficDataEnum.DOS_INDICADORS.equals(entity.getTipusDades())) {
            for (IndicadorTaulaEntity ind : entity.getIndicadorsInfo()) {
                if (IndicadorRolEnum.VALOR.equals(ind.getRol())) {
                    model.setIndicador(ResourceReference.toResourceReference(ind.getIndicador().getId()));
                    model.setTitolIndicador(ind.getTitol());
                    model.setAgregacio(ind.getAgregacio());
                    model.setUnitatAgregacio(ind.getUnitatAgregacio());
                } else if (IndicadorRolEnum.MAXIM.equals(ind.getRol())) {
                    model.setIndicadorMax(ResourceReference.toResourceReference(ind.getIndicador().getId()));
                    model.setTitolIndicadorMax(ind.getTitol());
                    model.setAgregacioMax(ind.getAgregacio());
                    model.setUnitatAgregacioMax(ind.getUnitatAgregacio());
                }
            }
        } else if (TipusGraficDataEnum.VARIS_INDICADORS.equals(entity.getTipusDades())) {
            List<IndicadorTaula> infos = new ArrayList<>();
            for (IndicadorTaulaEntity ind : entity.getIndicadorsInfo()) {
                infos.add(toIndicadorTaulaModel(ind));
            }
            model.setIndicadorsInfo(infos);
        } else if (entity.getIndicadorsInfo() != null && !entity.getIndicadorsInfo().isEmpty()) {
            IndicadorTaulaEntity ind = entity.getIndicadorsInfo().get(0);
            model.setIndicador(ResourceReference.toResourceReference(ind.getIndicador().getId()));
            model.setTitolIndicador(ind.getTitol());
            model.setAgregacio(ind.getAgregacio());
            model.setUnitatAgregacio(ind.getUnitatAgregacio());
        }
        return model;
    }

    static EstadisticaTaulaWidget toTaulaWidgetModel(EstadisticaTaulaWidgetEntity entity) {
        EstadisticaTaulaWidget model = new EstadisticaTaulaWidget();
        copyBaseWidgetModel(entity, model);
        model.setDimensioAgrupacio(ResourceReference.toResourceReference(entity.getDimensioAgrupacio().getId()));
        model.setTitolAgrupament(entity.getTitolAgrupament());
        model.setAmagarFilesZero(entity.getAmagarFilesZero());
        model.setColumnaOrdenacio(entity.getColumnaOrdenacio());
        model.setDireccioOrdenacio(entity.getDireccioOrdenacio());
        model.setLimitResultats(entity.getLimitResultats());
        List<IndicadorTaula> cols = new ArrayList<>();
        for (IndicadorTaulaEntity col : entity.getColumnes()) {
            cols.add(toIndicadorTaulaModel(col));
        }
        model.setColumnes(cols);
        return model;
    }

    private static IndicadorTaula toIndicadorTaulaModel(IndicadorTaulaEntity entity) {
        IndicadorTaula model = new IndicadorTaula();
        model.setIndicador(ResourceReference.toResourceReference(entity.getIndicador().getId()));
        model.setAgregacio(entity.getAgregacio());
        model.setUnitatAgregacio(entity.getUnitatAgregacio());
        model.setTitol(entity.getTitol());
        model.setRol(entity.getRol());
        return model;
    }

    private static void copyBaseWidgetModel(EstadisticaWidgetEntity<?> entity,
                                            es.caib.comanda.estadistica.logic.intf.model.widget.EstadisticaWidget model) {
        model.setTitol(entity.getTitol());
        model.setDescripcio(entity.getDescripcio());
        model.setPeriodeMode(entity.getPeriodeMode());
        model.setPresetPeriode(entity.getPresetPeriode());
        model.setPresetCount(entity.getPresetCount());
        model.setRelatiuPuntReferencia(entity.getRelatiuPuntReferencia());
        model.setRelatiuCount(entity.getRelatiuCount());
        model.setRelatiueUnitat(entity.getRelatiueUnitat());
        model.setRelatiuAlineacio(entity.getRelatiuAlineacio());
        model.setAbsolutTipus(entity.getAbsolutTipus());
        model.setAbsolutDataInici(entity.getAbsolutDataInici());
        model.setAbsolutDataFi(entity.getAbsolutDataFi());
        model.setAbsolutAnyReferencia(entity.getAbsolutAnyReferencia());
        model.setAbsolutAnyValor(entity.getAbsolutAnyValor());
        model.setAbsolutPeriodeUnitat(entity.getAbsolutPeriodeUnitat());
        model.setAbsolutPeriodeInici(entity.getAbsolutPeriodeInici());
        model.setAbsolutPeriodeFi(entity.getAbsolutPeriodeFi());
    }
}
