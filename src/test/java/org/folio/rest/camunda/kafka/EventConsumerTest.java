package org.folio.rest.camunda.kafka;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.folio.spring.messaging.model.Event;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.service.SchemaService;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.folio.spring.test.helper.MapperHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.runtime.MessageCorrelationBuilder;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(SpringExtension.class)
@ExtendWith(MockitoExtension.class)
class EventConsumerTest {

  @Mock
  private DataSource dataSource;

  @Mock
  private JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  private JsonMapper mapper;

  @Mock
  private MessageCorrelationBuilder messageCorrelationBuilder;

  @Mock
  private OperatonTenantProvisioner operatonTenantProvisioner;

  @Mock
  private ProcessInstance processInstance;

  @Mock
  private RuntimeService runtimeService;

  @Mock
  private SchemaService schemaService;

  @Mock
  private TenantEngineManager tenantEngineManager;

  private EventConsumer eventConsumer;

  @BeforeEach
  void beforeEach() {
    mapper = spy(MapperHelper.build());
    eventConsumer = spy(new EventConsumer(dataSource, jpaPropertiesHibernateConfig, mapper, operatonTenantProvisioner, schemaService, tenantEngineManager));
  }

  @ParameterizedTest
  @MethodSource("provideEventStream")
  @SuppressWarnings("unchecked")
  void testReceive(Event event) throws IOException, SQLException {
    try (MockedStatic<ThreadLocalStorage> utility = mockStatic(ThreadLocalStorage.class)) {
      doReturn(processInstance).when(messageCorrelationBuilder).correlateStartMessage();
      doReturn(messageCorrelationBuilder).when(messageCorrelationBuilder).setVariables(anyMap());
      doReturn(messageCorrelationBuilder).when(messageCorrelationBuilder).tenantId(anyString());
      doReturn(messageCorrelationBuilder).when(tenantEngineManager).getEngine(anyString());
      doReturn(messageCorrelationBuilder).when(runtimeService).createMessageCorrelation(anyString());

      doReturn(new HashMap<String, Object>()).when(mapper).convertValue(any(JsonNode.class), any(TypeReference.class));

      eventConsumer.receive(event);

      utility.verify(() -> {
        ThreadLocalStorage.setTenant(event.getTenant());
      });

      verify(messageCorrelationBuilder).correlateStartMessage();
    }
  }

  static Stream<Event> provideEventStream() {
    return Stream.of(new Event[] {
        new Event(
          "triggerId",
          "pathPattern",
          "method",
          "tenant",
          "path"
        ),
        new Event(
          "triggerId",
          "pathPattern",
          "method",
          "tenant",
          "path",
          new HashMap<String, String>()
        )
    });
  }

}
