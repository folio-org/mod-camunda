package org.folio.rest.camunda.aspect;

import java.io.IOException;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.exception.InvalidTenantException;
import org.folio.spring.tenant.exception.NoTenantException;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.DelegateTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class TenantInjectionDelegateAspect {

  private static final Logger LOG = LoggerFactory.getLogger(TenantInjectionDelegateAspect.class);

  private final DataSource dataSource;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final OperatonTenantProvisioner operatonTenantProvisioner;

  private final SchemaService schemaService;

  /**
   * Initializer.
   *
   * @param dataSource                   The data source.
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param operatonTenantProvisioner    The tenant provisioner.
   * @param schemaService                The schema service.
   */
  public TenantInjectionDelegateAspect(
    DataSource dataSource, JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig,
    OperatonTenantProvisioner operatonTenantProvisioner, @Lazy SchemaService schemaService
  ) {

    this.dataSource = dataSource;
    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.operatonTenantProvisioner = operatonTenantProvisioner;
    this.schemaService = schemaService;
  }

  @Before("execution(* org.operaton.bpm.engine.delegate.JavaDelegate.execute (org.operaton.bpm.engine.delegate.DelegateExecution)) && args(execution)")
  public void beforeDelegateExecution(DelegateExecution execution) throws IOException, SQLException {
    setTenant(execution.getTenantId());
  }

  @Before("execution(* org.operaton.bpm.engine.delegate.ExecutionListener.notify (org.operaton.bpm.engine.delegate.DelegateExecution)) && args(execution)")
  public void beforeExecutionListenerNotify(DelegateExecution execution) throws IOException, SQLException {
    setTenant(execution.getTenantId());
  }

  @Before("execution(* org.operaton.bpm.engine.delegate.TaskListener.notify (org.operaton.bpm.engine.delegate.DelegateTask)) && args(task)")
  public void beforeTaskListenerNotify(DelegateTask task) throws IOException, SQLException {
    setTenant(task.getTenantId());
  }

  private void setTenant(String tenant) throws IOException, SQLException {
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

    LOG.debug("Injecting tenant '{}' and schema '{}' into thread local storage for thread '{}'.", tenant, schema, Thread.currentThread().threadId());

    ThreadLocalStorage.setSchema(schema);
    ThreadLocalStorage.setTenant(tenant);

    try {
      if (schemaService.ensureSchemaExists(dataSource, schema, tenant)) {
        operatonTenantProvisioner.provision(dataSource);
      }
    } catch (SQLException e) {
      LOG.error("Failed to ensure schema '{}' exists for tenant '{}' and thread '{}'.", schema, tenant, Thread.currentThread().threadId());

      throw e;
    }
  }

}
