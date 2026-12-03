package org.folio.rest.camunda.config;

import static org.operaton.bpm.engine.impl.history.HistoryLevel.HISTORY_LEVEL_AUDIT;

import javax.script.ScriptEngineManager;
import org.folio.rest.camunda.resolver.ScriptEngineResolver;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.operaton.bpm.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.operaton.bpm.spring.boot.starter.configuration.OperatonProcessEngineConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Provide custom configuration for Operaton process engines.
 */
public class CamundaProcessEngineConfig implements OperatonProcessEngineConfiguration  {

  private static final Logger LOG = LoggerFactory.getLogger(CamundaProcessEngineConfig.class);

  /**
   * Initializer.
   */
  public CamundaProcessEngineConfig() {
    super();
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

}
