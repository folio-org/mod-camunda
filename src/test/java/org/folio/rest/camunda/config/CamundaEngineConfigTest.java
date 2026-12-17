package org.folio.rest.camunda.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.util.ReflectionTestUtils.getField;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import javax.sql.DataSource;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.resolver.ScriptEngineResolver;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.service.SchemaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;

@ExtendWith(MockitoExtension.class)
class CamundaEngineConfigTest {

  @Mock
  private DataSource dataSource;

  @Spy
  private ProcessEngineConfigurationImpl processEngineConfiguration;

  @Mock
  private JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig;

  @Mock
  private SchemaService schemaService;

  @Mock
  private TenantConfig tenantConfig;

  @Mock
  private TenantEngineManager tenantEngineManager;

  private CamundaProcessEngineConfig camundaProcessEngineConfig;

  @BeforeEach
  void beforeEach() {
    camundaProcessEngineConfig = new CamundaProcessEngineConfig(dataSource, jpaPropertiesHibernateConfig, schemaService, tenantConfig, tenantEngineManager);
  }

  @Test
  void preInitSetsScriptEngineTest() {
    setField(processEngineConfiguration, "scriptEngineResolver", null);

    camundaProcessEngineConfig.preInit(processEngineConfiguration);

    verify(processEngineConfiguration, times(1)).setScriptEngineResolver(any(ScriptEngineResolver.class));

    assertNotNull(getField(processEngineConfiguration, "scriptEngineResolver"));
  }

}
