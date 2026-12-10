package org.folio.rest.camunda.kafka;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import javax.sql.DataSource;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.folio.spring.messaging.model.Event;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.exception.InvalidTenantException;
import org.folio.spring.tenant.exception.NoTenantException;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.tenant.utility.SchemaUtility;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.RuntimeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kafka event consumer.
 */
@Component
public class EventConsumer {

  private static final Logger LOG = LoggerFactory.getLogger(EventConsumer.class);

  private final DataSource dataSource;

  private final JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private final JsonMapper mapper;

  private final OperatonTenantProvisioner operatonTenantProvisioner;

  private final SchemaService schemaService;

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param dataSource                   The data source.
   * @param jpaPropertiesHibernateConfig The JPA hibernate config.
   * @param mapper                       The JSON mapper.
   * @param operatonTenantProvisioner    The tenant provisioner.
   * @param schemaService                The schema service.
   * @param tenantEngineManager          The tenant engine manager.
   */
  public EventConsumer(
    DataSource dataSource, JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig,
    JsonMapper mapper, OperatonTenantProvisioner operatonTenantProvisioner,
    SchemaService schemaService, TenantEngineManager tenantEngineManager
  ) {

    this.dataSource = dataSource;
    this.jpaPropertiesHibernateConfig = jpaPropertiesHibernateConfig;
    this.mapper = mapper;
    this.operatonTenantProvisioner = operatonTenantProvisioner;
    this.schemaService = schemaService;
    this.tenantEngineManager = tenantEngineManager;
  }

  @KafkaListener(
    id = "mod-workflow-engine-events-listener",
    containerFactory = "kafkaListenerContainerFactory",
    topicPattern = "${application.kafka.listener.events.topic-pattern}",
    groupId = "${application.kafka.listener.events.group-id}",
    concurrency = "${application.kafka.listener.events.concurrency}"
  )
  public void receive(Event event) throws IOException, SQLException {

    final String tenant = event.getTenant();
    final String baseSchema = jpaPropertiesHibernateConfig.getDefaultSchema();
    final String schema = SchemaUtility.buildSchema(tenant, baseSchema);

    LOG.debug("Receive: {}, {}, {}", event.getMethod(), event.getPath(), event.getPayload());
    LOG.debug("Event: {}, {}, tenant '{}' and schema '{}' into thread local storage for thread '{}'.", event.getPathPattern(), event.getTriggerId(), tenant, schema, Thread.currentThread().threadId());

    if (tenant == null) {
      throw new NoTenantException("No tenant found in kafka event!");
    }

    if (tenant.isBlank()) {
      throw new InvalidTenantException("Tenant in the kafka event is invalid, must contain more than just white space.");
    }

    ThreadLocalStorage.setTenant(tenant);
    ThreadLocalStorage.setSchema(tenant);

    try {
      try {
        if (schemaService.ensureSchemaExists(dataSource, schema, tenant)) {
          operatonTenantProvisioner.provision(dataSource);
        }
      } catch (SQLException e) {
        LOG.error("Failed to ensure schema '{}' exists for tenant '{}' and thread '{}'.", schema, tenant, Thread.currentThread().threadId());

        throw e;
      }

      LOG.debug("Correlating message {}", event.getPathPattern());

      final Map<String, Object> variables = mapper.convertValue(event.getPayload(),
          new TypeReference<Map<String, Object>>() {});

      // The run time service must be created from the correct engine, based on the tenant.
      final ProcessEngine tenantEngine = tenantEngineManager.getEngine(tenant);
      final RuntimeService runtimeService = tenantEngine.getRuntimeService();

      runtimeService.createMessageCorrelation(event.getPathPattern())
        .tenantId(tenant)
        .setVariables(variables)
        .correlateStartMessage();
    } finally {
      ThreadLocalStorage.removeTenant();
      ThreadLocalStorage.removeSchema();
    }
  }

}
