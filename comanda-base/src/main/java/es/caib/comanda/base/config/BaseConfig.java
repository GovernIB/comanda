package es.caib.comanda.base.config;

import java.util.AbstractMap;
import java.util.Map;

/**
 * Propietats de configuració de l'aplicació.
 *
 * @author Límit Tecnologies
 */
public class BaseConfig {

	public static final String APP_NAME = "comanda";
	public static final String DB_PREFIX = "com_";
	public static final String BASE_PACKAGE = "es.caib." + APP_NAME;
	public static final String PROPERTY_PREFIX = BASE_PACKAGE + ".";
	public static final String PROPERTY_PREFIX_FRONT = PROPERTY_PREFIX + "front.";

	public static final String APP_PROPERTIES = PROPERTY_PREFIX + "properties";
	public static final String APP_SYSTEM_PROPERTIES = PROPERTY_PREFIX + "system.properties";

	public static final String APP_URL = PROPERTY_PREFIX + "app.url";

	public static final String ROLE_ADMIN = "COM_ADMIN";
	public static final String ROLE_CONSULTA = "COM_CONSULTA";
	public static final String ROLE_WEBSERVICE = "COM_WS";

	public static final String API_PATH = "/api";
	public static final String PING_PATH = "/ping";
	public static final String AUTH_TOKEN_PATH = "/authToken";
	public static final String AUTH_ROLES_PATH = "/authRoles";
	public static final String SYSENV_PATH = "/sysenv";
	public static final String MANIFEST_PATH = "/manifest";
	public static final String API_SALUT_V1 = "/salut/v1";

	public static final String DEFAULT_LOCALE = "ca";

	public static final String PROP_FILES = PROPERTY_PREFIX + "fitxers";
	public static final String PROP_DEFAULT_AUDITOR = PROPERTY_PREFIX + "default.auditor";
	public static final String PROP_HTTP_HEADER_ANSWERS = PROPERTY_PREFIX + "http.header.answers";
	public static final String PROP_HTTP_CONNECT_TIMEOUT_SECONDS = PROPERTY_PREFIX + "http.connect.timeout.seconds";
	public static final String PROP_HTTP_READ_TIMEOUT_SHORT_SECONDS = PROPERTY_PREFIX + "http.read.timeout.short.seconds";
	public static final String PROP_HTTP_READ_TIMEOUT_MEDIUM_SECONDS = PROPERTY_PREFIX + "http.read.timeout.medium.seconds";
	public static final String PROP_HTTP_READ_TIMEOUT_LONG_SECONDS = PROPERTY_PREFIX + "http.read.timeout.long.seconds";
	public static final String PROP_PERSIST_CONTAINER_TRANSACTIONS_DISABLED = PROPERTY_PREFIX + "persist.container-transactions-disabled";
	public static final String PROP_PERSIST_TRANSACTION_MANAGER_ENABLED = PROPERTY_PREFIX + "persist.transaction-manager.enabled";
	public static final String PROP_SCHEDULER_LEADER = PROPERTY_PREFIX + "scheduler.leader";
	public static final String PROP_SCHEDULER_BACK = PROPERTY_PREFIX + "scheduler.back";
	public static final String PROP_SCHEDULER_ALARMES_CRON = PROPERTY_PREFIX + "scheduler.alarmes.cron";
	public static final String PROP_SCHEDULER_ALARMES_MAILS_AGRUPATS_CRON = PROPERTY_PREFIX + "scheduler.alarmes.mails.agrupats.cron";
	public static final String PROP_ALARMA_SALUT_FRESHNESS_SECONDS = PROPERTY_PREFIX + "alarma.salut.freshness.seconds";
	public static final String PROP_ALARMA_RECOVERY_STABILITY_SECONDS = PROPERTY_PREFIX + "alarma.recovery.stability.seconds";
	public static final String PROP_SCHEDULER_POOL_SIZE = PROPERTY_PREFIX + "scheduler.pool.size";
	public static final String PROP_WORKER_POOL_SIZE = PROPERTY_PREFIX + "worker.pool.size";
	public static final String PROP_WORKER_QUEUE_SIZE = PROPERTY_PREFIX + "worker.queue.size";
	// Servidor d'autenticació (Keycloak) i realm amb què l'adaptador de JBoss autentica comanda-back: fallback del
	// logout SSO quan no hi ha id_token (vegeu JbossKeycloakLogoutSuccessHandler)
	public static final String PROP_AUTH_URL = PROPERTY_PREFIX + "auth.url";
	public static final String PROP_AUTH_REALM = PROPERTY_PREFIX + "auth.realm";
	public static final String PROP_HTTPAUTH_PROVIDER_BASE_URL = PROPERTY_PREFIX + "httpauth.provider.base.url";
	public static final String PROP_HTTPAUTH_PROVIDER_REALM = PROPERTY_PREFIX + "httpauth.provider.realm";
	public static final String PROP_HTTPAUTH_PROVIDER_CLIENT_ID = PROPERTY_PREFIX + "httpauth.provider.client.id";
	public static final String PROP_HTTPAUTH_USERNAME = PROPERTY_PREFIX + "httpauth.username";
	public static final String PROP_HTTPAUTH_PASSWORD = PROPERTY_PREFIX + "httpauth.password";
	public static final String PROP_SECURITY_MAPPABLE_ROLES = PROPERTY_PREFIX + "security.mappableRoles";
	public static final String PROP_SECURITY_ROLE_HTTP_HEADER = PROPERTY_PREFIX + "security.selected.role.http.header";
	public static final String PROP_SECURITY_NAME_ATTRIBUTE_KEY = PROPERTY_PREFIX + "security.nameAttributeKey";
	public static final String PROP_ALARMA_MAIL_FROM_ADDRESS = PROPERTY_PREFIX + "alarma.mail.from.address";
	public static final String PROP_ALARMA_MAIL_FROM_NAME = PROPERTY_PREFIX + "alarma.mail.from.name";
	public static final String PROP_ALARMA_MAIL_DEFAULT_DOMAIN = PROPERTY_PREFIX + "alarma.mail.default.domain";
	public static final String PROP_ALARMA_LOG_ACTIVACIO = PROPERTY_PREFIX + "alarma.log.activacio";

	// Propietats de LDAP
	public static final String[] PROPS_LDAP = new String[]{
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.security_authentication",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.prefix_role_match_memberof",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.memberof",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.department",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.telephone",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.surname2",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.surname1",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.surname",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.name",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.administration_id",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.mail",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.attribute.username",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.host_url",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.security_principal",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.security_credentials",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.suffix_role_match_memberof",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.users_context_dn",
			PROPERTY_PREFIX + "pluginsib.userinformation.ldap.search_scope",
	};

	// Propietats de BROKER
	public static final String PROP_BROKER_PORT = PROPERTY_PREFIX + "broker.port";
	public static final String PROP_BROKER_USERNAME = PROPERTY_PREFIX + "broker.username";
	public static final String PROP_BROKER_PASSWORD = PROPERTY_PREFIX + "broker.password";

	public static final String PROP_LOG_DIR = PROPERTY_PREFIX + "log.dir";

    // Propietats de CONFIGURACIO
    public static final String PROP_CONFIG_PREFIX = PROPERTY_PREFIX + "config.";
    public static final String PROP_CONFIG_ENTORN_APP_HIST_RETENCIO_DIES = PROP_CONFIG_PREFIX + "entorn.app.hist.retencio.dies";

    // Propietats de SALUT
    public static final String PROP_SALUT_PREFIX = PROPERTY_PREFIX + "salut.";
	public static final String PROP_SALUT_LOG_REPORT = PROP_SALUT_PREFIX + "log.report";
    public static final String PROP_SALUT_HIST_RETENCIO_DIES = PROP_SALUT_PREFIX + "hist.retencio.dies";

    // Propietats de tasques
    public static final String PROP_TASCA_PREFIX = PROPERTY_PREFIX + "tasca.";
    public static final String PROP_TASCA_BORRAT_DIES = PROP_TASCA_PREFIX + "borrat.dies";
    public static final String PROP_TASCA_PEND_BORRAT_DIES = PROP_TASCA_PREFIX + "pendent.borrat.dies";

    // Propietats de avisos
    public static final String PROP_AVIS_PREFIX = PROPERTY_PREFIX + "avis.";
    public static final String PROP_AVIS_BORRAT_DIES = PROP_AVIS_PREFIX + "borrat.dies";

    // Propietats de ESTADISTIQUES
    public static final String PROP_STATS_PREFIX = PROPERTY_PREFIX + "stats.";
    public static final String PROP_STATS_ENABLED = PROP_STATS_PREFIX + "enabled";
    public static final String PROP_STATS_COMPACTAR_ACTIU = PROP_STATS_PREFIX + "compactar.actiu";
    public static final String PROP_STATS_COMPACTAR_CRON = PROP_STATS_PREFIX + "compactar.cron";
    public static final String PROP_STATS_AUTH_USER = PROP_STATS_PREFIX + "auth.usuari";
    public static final String PROP_STATS_AUTH_PASSWORD = PROP_STATS_PREFIX + "auth.password";

    // Propietats de MONITOR
    public static final String PROP_MONITOR_PREFIX = PROPERTY_PREFIX + "monitor.";
    public static final String PROP_MONITOR_BUIDAT_ACTIU = PROP_MONITOR_PREFIX + "buidat.actiu";
    public static final String PROP_MONITOR_BUIDAT_RETENCIO_DIES = PROP_MONITOR_PREFIX + "buidat.retencio.dies";
    public static final String PROP_MONITOR_BUIDAT_PERIODE_MINUTS = PROP_MONITOR_PREFIX + "buidat.periode.minuts";
    public static final String PROP_MONITOR_RENDIMENT_ACTIU = PROP_MONITOR_PREFIX + "rendiment.actiu";

    // Propietats de DIR3
    public static final String PROP_DIR3_PREFIX = PROPERTY_PREFIX + "plugin.unitats.organitzatives.dir3.";
    public static final String PROP_DIR3_SERVICE_URL = PROP_DIR3_PREFIX + "service.url";
    public static final String PROP_DIR3_SERVICE_USERNAME = PROP_DIR3_PREFIX + "service.username";
    public static final String PROP_DIR3_SERVICE_PASSWORD = PROP_DIR3_PREFIX + "service.password";
    public static final String PROP_DIR3_GOVERN_CODI_ARREL = PROP_DIR3_PREFIX + "govern.codi.arrel";

    // Propietats de FRONT
	public static final String PROP_FRONT_API_URL = PROPERTY_PREFIX_FRONT + "api.url";
	public static final String PROP_FRONT_AUTH_PROVIDER_URL = PROPERTY_PREFIX_FRONT + "auth.provider.url";
	public static final String PROP_FRONT_AUTH_PROVIDER_REALM = PROPERTY_PREFIX_FRONT + "auth.provider.realm";
	public static final String PROP_FRONT_AUTH_PROVIDER_CLIENTID = PROPERTY_PREFIX_FRONT + "auth.provider.clientid";

	public static final Map<String, String> REACT_APP_PROPS_MAP = Map.ofEntries(
			new AbstractMap.SimpleEntry<>(PROP_FRONT_API_URL, "REACT_APP_API_URL"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_URL, "REACT_APP_AUTH_PROVIDER_URL"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_REALM, "REACT_APP_AUTH_PROVIDER_REALM"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_CLIENTID, "REACT_APP_AUTH_PROVIDER_CLIENTID"));

	public static final Map<String, String> VITE_PROPS_MAP = Map.ofEntries(
			new AbstractMap.SimpleEntry<>(PROP_FRONT_API_URL, "VITE_API_URL"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_URL, "VITE_AUTH_PROVIDER_URL"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_REALM, "VITE_AUTH_PROVIDER_REALM"),
			new AbstractMap.SimpleEntry<>(PROP_FRONT_AUTH_PROVIDER_CLIENTID, "VITE_AUTH_PROVIDER_CLIENTID"));

}
