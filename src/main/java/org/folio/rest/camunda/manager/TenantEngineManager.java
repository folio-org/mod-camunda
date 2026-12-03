package org.folio.rest.camunda.manager;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.sql.SQLException;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.folio.rest.camunda.config.OperatonBpmAdminUserConfig;
import org.folio.rest.camunda.listener.ScriptListener;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.SpringDataSourceConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.exception.InvalidTenantException;
import org.folio.spring.tenant.exception.NoTenantException;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.container.RuntimeContainerDelegate;
import org.operaton.bpm.engine.AuthorizationService;
import org.operaton.bpm.engine.IdentityService;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngineConfiguration;
import org.operaton.bpm.engine.authorization.Authorization;
import org.operaton.bpm.engine.authorization.Permissions;
import org.operaton.bpm.engine.authorization.Resource;
import org.operaton.bpm.engine.authorization.Resources;
import org.operaton.bpm.engine.identity.Group;
import org.operaton.bpm.engine.identity.User;
import org.operaton.bpm.engine.spring.SpringExpressionManager;
import org.operaton.bpm.engine.spring.SpringProcessEngineConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Provide dynamic tenant management.
 *
 * TODO: RuntimeContainerDelegate.INSTANCE.get().unregisterProcessEngine(engine.getName());
 * The engine should be unregistered on tenant delete.
 */
@Component
public class TenantEngineManager {

  private static final Logger LOG = LoggerFactory.getLogger(TenantEngineManager.class);

  private static final String OPERATON_GROUP = "operaton-admin";

  private final ApplicationContext applicationContext;

  private final ConcurrentHashMap<String, ProcessEngine> engines;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final OperatonBpmAdminUserConfig operatonBpmAdminUserConfig;

  private final SchemaService schemaService;

  private final SpringDataSourceConfig springDataSourceConfig;

  private final TenantConfig tenantConfig;

  private final PlatformTransactionManager transactionManager;

  /**
   * Initializer.
   *
   * @param applicationContext           The application context.
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param operatonBpmAdminUserConfig   The Operaton BPM admin user config.
   * @param schemaService                The schema service.
   * @param springDataSourceConfig       The Spring data source config.
   * @param tenantConfig                 The tenant config.
   * @param transactionManager           The transaction manager.
   */
  public TenantEngineManager(
    ApplicationContext applicationContext, JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig,
    OperatonBpmAdminUserConfig operatonBpmAdminUserConfig, SchemaService schemaService, SpringDataSourceConfig springDataSourceConfig,
    TenantConfig tenantConfig, PlatformTransactionManager transactionManager
  ) {

    this.applicationContext = applicationContext;
    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.operatonBpmAdminUserConfig = operatonBpmAdminUserConfig;
    this.schemaService = schemaService;
    this.springDataSourceConfig = springDataSourceConfig;
    this.tenantConfig = tenantConfig;
    this.transactionManager = transactionManager;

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

    return engines.computeIfAbsent(
      "default".equals(tenant)
        ? tenantConfig.getDefaultTenant()
        : tenant,
      this::createEngine
    );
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

    final SpringProcessEngineConfiguration config = new SpringProcessEngineConfiguration();
    config.setApplicationContext(applicationContext);
    config.setClassLoader(ScriptListener.class.getClassLoader());
    config.setDataSource(tenantDataSource);
    config.setDatabaseSchema(schema);
    config.setDatabaseTablePrefix(String.format("%s.", schema));
    config.setDatabaseSchemaUpdate(ProcessEngineConfiguration.DB_SCHEMA_UPDATE_TRUE);
    config.setExpressionManager(new SpringExpressionManager(applicationContext, config.getBeans()));
    config.setJobExecutorActivate(true); // Required to ensure cron jobs works.
    config.setJobExecutorDeploymentAware(false); // Require to be false to ensure jobs get picked up between restarts.
    config.setProcessEngineName(tenant);
    config.setTransactionManager(transactionManager);

    final ProcessEngine engine = config.buildProcessEngine();

    RuntimeContainerDelegate.INSTANCE.get().registerProcessEngine(engine);

    processAdminAccount(engine);

    return engine;
  }

  /**
   * Process the admin account for the engine, adding it if necessary.
   *
   * This prevents the UI from prompting for admin for each tenant.
   * Each tenant engine should now have the same admin account.
   *
   * @param engine The built process engine.
   */
  private void processAdminAccount(ProcessEngine engine) {

    final IdentityService identityService = engine.getIdentityService();

    final String id = operatonBpmAdminUserConfig.getId();
    final boolean missingGroup = identityService.createGroupQuery().groupId(OPERATON_GROUP).count() == 0;
    final boolean missingUser = identityService.createUserQuery().userId(id).count() == 0;

    if (missingGroup) {
      final Group adminGroup = identityService.newGroup(OPERATON_GROUP);
      adminGroup.setName("Administrators");
      adminGroup.setType("security-role");

      identityService.saveGroup(adminGroup);
    }

    if (missingUser) {
      final User admin = identityService.newUser(id);
      admin.setPassword(operatonBpmAdminUserConfig.getPassword());
      admin.setFirstName(operatonBpmAdminUserConfig.getFirstName());
      admin.setLastName(operatonBpmAdminUserConfig.getLastName());
      admin.setEmail(operatonBpmAdminUserConfig.getEmail());

      identityService.saveUser(admin);
    }

    if (missingGroup || missingUser) {
      identityService.createMembership(id, OPERATON_GROUP);

      final AuthorizationService authorizationService = engine.getAuthorizationService();
      for (final Resource resource : Resources.values()) {
        final Authorization auth = authorizationService.createNewAuthorization(Authorization.AUTH_TYPE_GRANT);
        auth.setGroupId(OPERATON_GROUP);
        auth.setResource(resource);
        auth.setResourceId(Authorization.ANY);
        auth.addPermission(Permissions.ALL);

        authorizationService.saveAuthorization(auth);
      }
    }
  }

  @PreDestroy
  public void shutdown() {
    engines.values().forEach(ProcessEngine::close);
  }

}
