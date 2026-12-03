package org.folio.rest.camunda.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.util.ReflectionTestUtils.getField;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import org.folio.rest.camunda.resolver.ScriptEngineResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;

@ExtendWith(MockitoExtension.class)
class CamundaEngineConfigTest {

  @Spy
  ProcessEngineConfigurationImpl processEngineConfiguration;

  CamundaProcessEngineConfig camundaProcessEngineConfig;

  @BeforeEach
  void beforeEach() {
    camundaProcessEngineConfig = new CamundaProcessEngineConfig();
  }

  @Test
  void preInitSetsScriptEngineTest() {
    setField(processEngineConfiguration, "scriptEngineResolver", null);

    camundaProcessEngineConfig.preInit(processEngineConfiguration);

    verify(processEngineConfiguration, times(1)).setScriptEngineResolver(any(ScriptEngineResolver.class));

    assertNotNull(getField(processEngineConfiguration, "scriptEngineResolver"));
  }

}
