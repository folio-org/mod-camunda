package org.folio.rest.camunda.manager;

import static org.folio.spring.tenant.provider.MultiTenantSchemaConnectionProvider.H2;
import static org.folio.spring.tenant.provider.MultiTenantSchemaConnectionProvider.POSTGRESQL;
import static org.operaton.bpm.engine.impl.history.HistoryLevel.HISTORY_LEVEL_AUDIT;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.SpringDataSourceConfig;
import org.folio.spring.tenant.config.SpringSqlInitConfig;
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
import org.operaton.bpm.engine.ProcessEngines;
import org.operaton.bpm.engine.authorization.Authorization;
import org.operaton.bpm.engine.authorization.Permissions;
import org.operaton.bpm.engine.authorization.Resource;
import org.operaton.bpm.engine.authorization.Resources;
import org.operaton.bpm.engine.identity.Group;
import org.operaton.bpm.engine.identity.User;
import org.operaton.bpm.engine.impl.cfg.ProcessEnginePlugin;
import org.operaton.bpm.engine.impl.jobexecutor.CallerRunsRejectedJobsHandler;
import org.operaton.bpm.engine.impl.persistence.StrongUuidGenerator;
import org.operaton.bpm.engine.spring.SpringExpressionManager;
import org.operaton.bpm.engine.spring.SpringProcessEngineConfiguration;
import org.operaton.bpm.engine.spring.components.jobexecutor.SpringJobExecutor;
import org.operaton.bpm.spring.boot.starter.property.OperatonBpmProperties;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorJSR310;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorJdk8;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorParameterNames;
import org.operaton.bpm.spring.boot.starter.spin.SpringBootSpinProcessEnginePlugin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Provide dynamic tenant management.
 */
@Service
public class TenantEngineManager {

  private static final Logger LOG = LoggerFactory.getLogger(TenantEngineManager.class);

  private static final String OPERATON_GROUP = "operaton-admin";

  private final ApplicationContext applicationContext;

  private final DataSource dataSource;

  private final ConcurrentHashMap<String, ProcessEngine> engines;

  private final OperatonJacksonFormatConfiguratorJdk8 jdk8Configurator;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final OperatonJacksonFormatConfiguratorJSR310 jsr310Configurator;

  private final OperatonBpmProperties operatonBpmProperties;

  private final OperatonJacksonFormatConfiguratorParameterNames parameterNamesConfigurator;

  private final SchemaService schemaService;

  private final SpringDataSourceConfig springDataSourceConfig;

  private final SpringSqlInitConfig springSqlInitConfig;

  private final TenantConfig tenantConfig;

  private final PlatformTransactionManager transactionManager;

  /**
   * Initializer.
   *
   * @param applicationContext           The application context.
   * @param dataSource                   The data source.
   * @param jdk8Configurator             The JDK8 configurer.
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param jsr310Configurator           The JSR 310 configurer.
   * @param operatonBpmProperties        The Operaton BPM properties.
   * @param schemaService                The schema service.
   * @param springDataSourceConfig       The Spring data source config.
   * @param springSqlInitConfig          The Spring SQL init config.
   * @param tenantConfig                 The tenant config.
   * @param transactionManager           The transaction manager.
   */
  public TenantEngineManager(
    ApplicationContext applicationContext, DataSource dataSource, OperatonJacksonFormatConfiguratorJdk8 jdk8Configurator,
    JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig, OperatonJacksonFormatConfiguratorJSR310 jsr310Configurator,
    OperatonBpmProperties operatonBpmProperties, OperatonJacksonFormatConfiguratorParameterNames parameterNamesConfigurator,
    SchemaService schemaService, SpringDataSourceConfig springDataSourceConfig, SpringSqlInitConfig springSqlInitConfig,
    TenantConfig tenantConfig, PlatformTransactionManager transactionManager
  ) {

    this.applicationContext = applicationContext;
    this.dataSource = dataSource;
    this.jdk8Configurator = jdk8Configurator;
    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.jsr310Configurator = jsr310Configurator;
    this.operatonBpmProperties = operatonBpmProperties;
    this.parameterNamesConfigurator = parameterNamesConfigurator;
    this.schemaService = schemaService;
    this.springDataSourceConfig = springDataSourceConfig;
    this.springSqlInitConfig = springSqlInitConfig;
    this.tenantConfig = tenantConfig;
    this.transactionManager = transactionManager;

    engines = new ConcurrentHashMap<>();
  }

  /**
   * Delete the engine, if it exists.
   *
   * @param tenant The tenant name.
   */
  public void deleteEngine(String tenant) {

    final RuntimeContainerDelegate rcd = RuntimeContainerDelegate.INSTANCE.get();

    engines.computeIfPresent(tenant, (key, engine)-> {
      LOG.debug("Deleting engine '{}' for tenant '{}'.", engine.getName(), key);

      rcd.unregisterProcessEngine(engine);
      ProcessEngines.unregister(engine);
      engine.close();

      return null;
    });
  }

  /**
   * Delete all engines that exist.
   */
  public void deleteEngines() {

    final RuntimeContainerDelegate rcd = RuntimeContainerDelegate.INSTANCE.get();

    LOG.debug("Deleting all engines.");

    engines.forEach((key, engine) -> {
      LOG.debug("Deleting engine '{}' for tenant '{}'.", engine.getName(), key);

      rcd.unregisterProcessEngine(engine);
      ProcessEngines.unregister(engine);
      engine.close();
    });

    engines.clear();
  }

  /**
   * Get the engine.
   *
   * This automatically builds the engine if it does not exist.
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

    final String platform = springSqlInitConfig.getPlatform();

    LOG.debug("Creating engine with tenant '{}', schema '{}', and platform '{}' for thread '{}'.", tenant, schema, platform, Thread.currentThread().threadId());

    ThreadLocalStorage.setSchema(schema);
    ThreadLocalStorage.setTenant(tenant);

    try {
      schemaService.ensureSchemaExists(dataSource, schema, tenant);
    } catch (SQLException | IOException e) {
      LOG.error("Failed to ensure schema '{}' exists for tenant '{}' and thread '{}'.", schema, tenant, Thread.currentThread().threadId());

      throw new RuntimeException(e);
    }

    // Per-tenant DataSource with search_path set on every connection
    final HikariConfig hikariConfig = new HikariConfig();
    hikariConfig.setJdbcUrl(springDataSourceConfig.getUrl());
    hikariConfig.setPassword(springDataSourceConfig.getPassword());
    hikariConfig.setSchema(schema);
    hikariConfig.setUsername(springDataSourceConfig.getUsername());

    if (H2.equalsIgnoreCase(platform)) {
      hikariConfig.setConnectionInitSql("SET SCHEMA_SEARCH_PATH " + schema + ", PUBLIC");
    } else if (POSTGRESQL.equalsIgnoreCase(platform)) {
      hikariConfig.setConnectionInitSql("SET search_path TO " + schema + ", public");
    }

    final DataSource tenantDataSource = new HikariDataSource(hikariConfig);

    // Dedicated thread pool for each tenant.
    final ThreadPoolTaskExecutor taskExecutor = new ThreadPoolTaskExecutor();
    taskExecutor.setCorePoolSize(operatonBpmProperties.getJobExecution().getCorePoolSize());
    taskExecutor.setMaxPoolSize(operatonBpmProperties.getJobExecution().getMaxPoolSize());
    taskExecutor.setQueueCapacity(operatonBpmProperties.getJobExecution().getQueueCapacity());
    taskExecutor.setThreadNamePrefix(String.format("%s_job_", tenant));
    taskExecutor.initialize();

    final SpringJobExecutor springJobExecutor = new SpringJobExecutor();
    springJobExecutor.setBackoffTimeInMillis(operatonBpmProperties.getJobExecution().getBackoffTimeInMillis());
    springJobExecutor.setBackoffDecreaseThreshold(operatonBpmProperties.getJobExecution().getBackoffDecreaseThreshold());
    springJobExecutor.setLockTimeInMillis(operatonBpmProperties.getJobExecution().getLockTimeInMillis());
    springJobExecutor.setMaxBackoff(operatonBpmProperties.getJobExecution().getMaxBackoff());
    springJobExecutor.setMaxJobsPerAcquisition(operatonBpmProperties.getJobExecution().getMaxJobsPerAcquisition());
    springJobExecutor.setMaxWait(operatonBpmProperties.getJobExecution().getMaxWait());
    springJobExecutor.setRejectedJobsHandler(new CallerRunsRejectedJobsHandler());
    springJobExecutor.setTaskExecutor(taskExecutor);
    springJobExecutor.setWaitIncreaseFactor(operatonBpmProperties.getJobExecution().getWaitIncreaseFactor());
    springJobExecutor.setWaitTimeInMillis(operatonBpmProperties.getJobExecution().getWaitTimeInMillis());

    final SpringProcessEngineConfiguration config = new SpringProcessEngineConfiguration();
    config.setApplicationContext(applicationContext);
    config.setClassLoader(TenantEngineManager.class.getClassLoader());
    config.setDataSource(tenantDataSource);
    config.setDatabaseSchema(schema);
    config.setDatabaseTablePrefix(String.format("%s.", schema));
    config.setDatabaseType(platform);
    config.setDatabaseSchemaUpdate(ProcessEngineConfiguration.DB_SCHEMA_UPDATE_FALSE);
    config.setExpressionManager(new SpringExpressionManager(applicationContext, config.getBeans()));
    config.setHistoryLevel(HISTORY_LEVEL_AUDIT);
    config.setIdGenerator(new StrongUuidGenerator());
    config.setJobExecutor(springJobExecutor);
    config.setJobExecutorActivate(true); // Required to ensure cron jobs works.
    config.setJobExecutorDeploymentAware(false); // Require to be false to ensure jobs get picked up between restarts.
    config.setProcessEngineName(tenant);
    config.setTransactionManager(transactionManager);
    config.setUseSharedSqlSessionFactory(false); // Disabling this helps prevent the wrong schemas from being used due to shared caching.

    // All plugins must be manually added here, see: https://docs.operaton.org/docs/documentation/user-guide/process-engine/process-engine-plugins/ .
    final List<ProcessEnginePlugin> plugins = new ArrayList<>();
    plugins.add(new SpringBootSpinProcessEnginePlugin(
      Optional.ofNullable(jsr310Configurator),
      Optional.ofNullable(parameterNamesConfigurator),
      Optional.ofNullable(jdk8Configurator)
    ));

    config.setProcessEnginePlugins(plugins);

    final ProcessEngine engine = config.buildProcessEngine();

    RuntimeContainerDelegate.INSTANCE.get().registerProcessEngine(engine);

    processAdminAccount(engine, tenant);

    return engine;
  }

  /**
   * Process the admin account for the engine, adding it if necessary.
   *
   * This prevents the UI from prompting for admin for each tenant.
   * Each tenant engine should now have the same admin account.
   *
   * @param engine The built process engine.
   * @param tenant The tenant name.
   */
  private void processAdminAccount(ProcessEngine engine, String tenant) {

    final IdentityService identityService = engine.getIdentityService();

    final String id = operatonBpmProperties.getAdminUser().getId();
    final boolean missingGroup = identityService.createGroupQuery().groupId(OPERATON_GROUP).count() == 0;
    final boolean missingUser = identityService.createUserQuery().userId(id).count() == 0;

    LOG.debug("Processing engine admin account for tenant '{}', admin user id '{}', missingGroup = {}, missingUser = {} for thread '{}'.", tenant, id, missingGroup, missingUser, Thread.currentThread().threadId());

    if (missingGroup) {
      final Group adminGroup = identityService.newGroup(OPERATON_GROUP);
      adminGroup.setName("Administrators");
      adminGroup.setType("security-role");

      identityService.saveGroup(adminGroup);
    }

    if (missingUser) {
      final User admin = identityService.newUser(id);
      admin.setPassword(operatonBpmProperties.getAdminUser().getPassword());
      admin.setFirstName(operatonBpmProperties.getAdminUser().getFirstName());
      admin.setLastName(operatonBpmProperties.getAdminUser().getLastName());
      admin.setEmail(operatonBpmProperties.getAdminUser().getEmail());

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
