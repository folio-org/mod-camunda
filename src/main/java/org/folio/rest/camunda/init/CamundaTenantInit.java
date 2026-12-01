package org.folio.rest.camunda.init;

import jakarta.annotation.PostConstruct;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.hibernate.HibernateTenantInit;
import org.folio.spring.tenant.service.SqlTemplateService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Initiailize camunda tenant.
 */
@Component
public class CamundaTenantInit implements HibernateTenantInit {

  private static final Logger LOG = LoggerFactory.getLogger(CamundaTenantInit.class);

  private static final String SCHEMA_IMPORT_TENANT = "import/tenant";

  private static final String TENANT_TEMPLATE_KEY = "tenant";

  private static String tenantHeaderName;

  private final SqlTemplateService sqlTemplateService;

  private final TenantConfig tenantConfig;

  /**
   * Initializer.
   *
   * @param sqlTemplateService The SQL template service.
   * @param tenantConfig       The tenant config.
   */
  public CamundaTenantInit(SqlTemplateService sqlTemplateService, TenantConfig tenantConfig) {
    this.sqlTemplateService = sqlTemplateService;
    this.tenantConfig = tenantConfig;
  }

  /**
   * Initialize the tenant header name using the configuration for static functions.
   *
   * The variable can only be initialized in a non static post-construct but the class variable must still be static.
   */
  @SuppressWarnings("java:S2696") // SonarQube static assignment from non-static method.
  @PostConstruct
  public void postConstruct() {
    tenantHeaderName = tenantConfig.getHeaderName();
  }

  @Override
  public void initialize(Connection connection, String tenant) throws SQLException {
    final UUID uuid = UUID.randomUUID();
    final String id = uuid.toString();
    final CamundaTenant camundaTenant = new CamundaTenant(id, 1, tenant);

    LOG.debug("Initializing SQL using tenant '{}' and schema '{}' for thread '{}'.", tenant, ThreadLocalStorage.getSchema(), Thread.currentThread().threadId());

    try (final Statement statement = connection.createStatement()) {
      statement.execute(sqlTemplateService.templateInitSql(SCHEMA_IMPORT_TENANT, TENANT_TEMPLATE_KEY, camundaTenant));
    }
  }

  /**
   * Provide a static way get the tenant header name value.
   *
   * The yaml file names this `tenant.header-name`.
   * The environment variable for this is `TENANT_HEADERNAME`.
   *
   * The OkapiRestTemplate design prevents auto-injection because non-Java code will run the static methods via the MappingUtility.
   * Load the settings in such a way that a static method may access settings injected by Spring.
   *
   * These settings are normally defined in the Spring-Module-Core Spring-Tenant `TenantProperties` class.
   *
   * @return The tenant header.
   */
  public static String getHeaderName() {
    return tenantHeaderName;
  }

  /**
   * The cammunda tenant.
   */
  public class CamundaTenant {

    private final String id;

    private final int rev;

    private final String name;

    public CamundaTenant(String id, int rev, String name) {
      this.id = id;
      this.rev = rev;
      this.name = name;
    }

    public String getId() {
      return id;
    }

    public int getRev() {
      return rev;
    }

    public String getName() {
      return name;
    }

  }

}
