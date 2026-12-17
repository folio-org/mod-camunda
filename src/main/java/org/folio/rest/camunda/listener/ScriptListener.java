package org.folio.rest.camunda.listener;

import org.folio.rest.camunda.config.FolioEnvConfig;
import org.folio.rest.camunda.model.FolioEnvDefaultsItem;
import org.folio.rest.camunda.registry.TenantFolioEnvConfigRegistry;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.ExecutionListener;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Service;

@Service
@Scope("prototype")
public class ScriptListener implements ExecutionListener {

  private final TenantFolioEnvConfigRegistry tenantFolioEnvConfigRegistry;

  /**
   * Initializer.
   *
   * @param tenantFolioEnvConfigRegistry The FolioEnvConfig registry.
   */
  public ScriptListener(TenantFolioEnvConfigRegistry tenantFolioEnvConfigRegistry) {

    this.tenantFolioEnvConfigRegistry = tenantFolioEnvConfigRegistry;
  }

  @Override
  public void notify(DelegateExecution execution) throws Exception {

    final String tenant = execution.getTenantId();
    final FolioEnvConfig tenantEnvConfig = tenantFolioEnvConfigRegistry.getConfig(tenant);

    if (tenantEnvConfig.hasDefaults()) {
      tenantEnvConfig.getDefaults().forEach((key, existing) -> processEnvConfig(execution, existing));
    }
  }

  /**
   * Process the environment variable configuration.
   *
   * This will remove any variable with expose set to false.
   *
   * @param execution The delegate execution data.
   */
  void processEnvConfig(final DelegateExecution execution, final FolioEnvDefaultsItem item) {

    if (Boolean.FALSE.equals(item.getExpose())) {
      final String name = item.getName();

      if (execution.hasVariable(name)) {
        execution.removeVariable(name);
      }

      if (execution.hasVariableLocal(name)) {
        execution.removeVariableLocal(name);
      }
    }
  }

}
