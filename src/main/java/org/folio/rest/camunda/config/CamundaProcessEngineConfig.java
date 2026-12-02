package org.folio.rest.camunda.config;

import static org.operaton.bpm.engine.impl.history.HistoryLevel.HISTORY_LEVEL_AUDIT;

import java.io.IOException;
import java.sql.SQLException;
import javax.script.ScriptEngineManager;
import org.folio.rest.camunda.resolver.ScriptEngineResolver;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.exception.InvalidTenantException;
import org.folio.spring.tenant.exception.NoTenantException;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.operaton.bpm.spring.boot.starter.configuration.OperatonProcessEngineConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Provide custom configuration for Operaton process engines.
 */
public class CamundaProcessEngineConfig implements OperatonProcessEngineConfiguration  {

  private static final Logger LOG = LoggerFactory.getLogger(CamundaProcessEngineConfig.class);

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final SchemaService schemaService;

  private final TenantConfig tenantConfig;

  /**
   * Initializer.
   *
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param schemaService                The schema service.
   * @parm  tenantConfig                 The tenant config.
   */
  public CamundaProcessEngineConfig(JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig, SchemaService schemaService, TenantConfig tenantConfig) {
    super();

    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.schemaService = schemaService;
    this.tenantConfig = tenantConfig;
  }

  @Override
  public void preInit(ProcessEngineConfigurationImpl config) {

    LOG.debug(
      "Initializing engine with schema '{}' and schema update '{}'; thread local has tenant of '{}' and schema of '{}' and process engine name of '{}'.",
      config.getDatabaseSchema(),
      config.getDatabaseSchemaUpdate(),
      ThreadLocalStorage.getTenant(),
      ThreadLocalStorage.getSchema(),
      config.getProcessEngineName()
    );

    config.setScriptEngineResolver(new ScriptEngineResolver(new ScriptEngineManager()));

    // The multi-tenancy approach design requires this.
    config.setUseSharedSqlSessionFactory(true);
    config.setHistoryLevel(HISTORY_LEVEL_AUDIT);
  }

  @Override
  public void postProcessEngineBuild(ProcessEngine engine) {

    String tenant = ThreadLocalStorage.getTenant();

    if (tenant == null) {
      tenant = tenantConfig.getDefaultTenant();
    }

    if (tenant == null) {
      throw new NoTenantException("No tenant found in delegate execution!");
    }

    if (tenant.isBlank()) {
      throw new InvalidTenantException("Tenant found in delegate execution is invalid, must contain more than just white space.");
    }

    final String baseSchema = jpaPropertiesHibernateConfig.getDefaultSchema();

    if (baseSchema == null || baseSchema.trim().isEmpty()) {
      throw new IllegalArgumentException("The base schema is not and must be defined, such as via DB_SCHEMA.");
    }

    final String schema = SchemaUtility.buildSchema(tenant, baseSchema);

    LOG.debug("Post-process engine, tenant '{}' and schema '{}' for thread '{}'.", tenant, schema, Thread.currentThread().threadId());

    ThreadLocalStorage.setSchema(schema);
    ThreadLocalStorage.setTenant(tenant);

    try {
      schemaService.ensureSchemaExists(schema);
    } catch (IOException|SQLException e) {
      LOG.error("Failed to ensure schema '{}' exists for tenant '{}' and thread '{}'.", schema, tenant, Thread.currentThread().threadId());

      throw new RuntimeException(e);
    }
  }

}
