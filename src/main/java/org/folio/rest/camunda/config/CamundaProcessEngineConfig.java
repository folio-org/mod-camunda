package org.folio.rest.camunda.config;

import static org.operaton.bpm.engine.impl.history.HistoryLevel.HISTORY_LEVEL_AUDIT;

import javax.script.ScriptEngineManager;
import javax.sql.DataSource;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.resolver.ScriptEngineResolver;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.enums.SchemaState;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.operaton.bpm.spring.boot.starter.configuration.OperatonProcessEngineConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Provide custom configuration for Operaton process engines for the default engine.
 *
 * This is necessary for the default Operaton engine to not cause problems.
 */
public class CamundaProcessEngineConfig implements OperatonProcessEngineConfiguration  {

  private static final Logger LOG = LoggerFactory.getLogger(CamundaProcessEngineConfig.class);

  private final DataSource dataSource;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final SchemaService schemaService;

  private final TenantConfig tenantConfig;

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param dataSource                   The data source.
   * @param jpaPropertiesHibernateConfig The JPA hibernate properties.
   * @param schemaService                The schema service.
   * @param tenantConfig                 The tenant configuration.
   * @param tenantEngineManager          The tenant engine manager.
   */
  public CamundaProcessEngineConfig(
    DataSource dataSource, JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig,
    SchemaService schemaService, TenantConfig tenantConfig, TenantEngineManager tenantEngineManager
  ) {

    super();

    this.dataSource = dataSource;
    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.schemaService = schemaService;
    this.tenantConfig = tenantConfig;
    this.tenantEngineManager = tenantEngineManager;
  }

  @Override
  public void preInit(ProcessEngineConfigurationImpl config) {

    String tenant = ThreadLocalStorage.getTenant();

    if (tenant == null) {
      tenant = tenantConfig.getDefaultTenant();

      ThreadLocalStorage.setTenant(tenant);
    }

    String schema = ThreadLocalStorage.getSchema();

    if (ThreadLocalStorage.getSchema() == null) {
      final String baseSchema = jpaPropertiesHibernateConfig.getDefaultSchema();

      if (baseSchema == null || baseSchema.trim().isEmpty()) {
        throw new IllegalArgumentException("The base schema is not and must be defined, such as via DB_SCHEMA.");
      }

      schema = SchemaUtility.buildSchema(tenant, baseSchema);

      ThreadLocalStorage.setSchema(schema);
    }

    LOG.debug(
      "Initializing engine with database schema config '{}' and database schema update config '{}'; thread local has tenant of '{}' and schema of '{}' and process engine name of '{}'.",
      config.getDatabaseSchema(),
      config.getDatabaseSchemaUpdate(),
      tenant,
      schema,
      config.getProcessEngineName()
    );

    config.setScriptEngineResolver(new ScriptEngineResolver(new ScriptEngineManager()));

    // The multi-tenancy approach design requires the history level audit.
    // Also disable the shared session factory.
    config.setUseSharedSqlSessionFactory(false);
    config.setHistoryLevel(HISTORY_LEVEL_AUDIT);

    final String foundSchema = schema;

    // Ensure the engine gets built.
    schemaService.mapTenantSchemaState(tenant, (key, value) -> {
      if (tenantConfig.getInitializeTenants()) {
        schemaService.initializeTenantSchema(dataSource, key, foundSchema);
      }

      tenantEngineManager.getEngine(key);

      return SchemaState.PROVISIONED;
    });
  }

}
