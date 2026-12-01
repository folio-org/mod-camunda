package org.folio.rest.camunda.manager;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.SpringDataSourceConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.exception.InvalidTenantException;
import org.folio.spring.tenant.exception.NoTenantException;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.container.RuntimeContainerDelegate;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngineConfiguration;
import org.operaton.bpm.engine.ProcessEngines;
import org.operaton.bpm.engine.impl.cfg.StandaloneProcessEngineConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Provide dynamic tenant management.
 */
@Component
public class TenantEngineManager {

  private static final Logger LOG = LoggerFactory.getLogger(TenantEngineManager.class);

  private final ConcurrentHashMap<String, ProcessEngine> engines;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final SchemaService schemaService;

  private final SpringDataSourceConfig springDataSourceConfig;

  private final TenantConfig tenantConfig;

  /**
   * Initializer.
   *
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param schemaService                The schema service.
   * @param springDataSourceConfig       The Spring data source config.
   * @param tenantConfig                 The tenant config.
   */
  public TenantEngineManager(JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig, SchemaService schemaService, SpringDataSourceConfig springDataSourceConfig, TenantConfig tenantConfig) {

    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.schemaService = schemaService;
    this.springDataSourceConfig = springDataSourceConfig;
    this.tenantConfig = tenantConfig;

    engines = new ConcurrentHashMap<>();
  }

  /**
   * Get the engine.
   * 
   * @param tenant The tenant name.
   *
   * @return The engine.
   */
  public ProcessEngine getEngine(String tenant) {

    if ("default".equals(tenant)) {
      return ProcessEngines.getDefaultProcessEngine();
    }

    return engines.computeIfAbsent(tenant, this::createEngine);
  }

  /**
   * Create the engine and relevant database data.
   *
   * @param tenant The tenant name.
   *
   * @return The engine.
   */
  private ProcessEngine createEngine(String tenant) {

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

    LOG.debug("Creating engine with tenant '{}' and schema '{}' for thread '{}'.", tenant, schema, Thread.currentThread().threadId());

    ThreadLocalStorage.setSchema(schema);
    ThreadLocalStorage.setTenant(tenant);

    try {
      schemaService.ensureSchemaExists(schema);
    } catch (SQLException | IOException e) {
      LOG.error("Failed to ensure schema '{}' exists for tenant '{}' and thread '{}'.", schema, tenant, Thread.currentThread().threadId());

      throw new RuntimeException(e);
    }

    // Per-tenant DataSource with search_path set on every connection
    final HikariConfig hikariConfig = new HikariConfig();
    hikariConfig.setJdbcUrl(springDataSourceConfig.getUrl());
    hikariConfig.setUsername(springDataSourceConfig.getUsername());
    hikariConfig.setPassword(springDataSourceConfig.getPassword());
    hikariConfig.setConnectionInitSql("SET search_path TO " + schema + ", public");

    final DataSource tenantDataSource = new HikariDataSource(hikariConfig);

    final StandaloneProcessEngineConfiguration config = new StandaloneProcessEngineConfiguration();
    config.setProcessEngineName(tenant);
    config.setDataSource(tenantDataSource);
    config.setDatabaseSchema(schema);
    config.setDatabaseTablePrefix(String.format("%s.", schema));
    config.setDatabaseSchemaUpdate(ProcessEngineConfiguration.DB_SCHEMA_UPDATE_TRUE);

    final ProcessEngine engine = config.buildProcessEngine();

    RuntimeContainerDelegate.INSTANCE.get().registerProcessEngine(engine);

    return engine;
  }

  @PreDestroy
  public void shutdown() {
    engines.values().forEach(ProcessEngine::close);
  }

}
