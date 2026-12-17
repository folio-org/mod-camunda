package org.folio.rest.camunda.resolver;

import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskService;

/**
 * Resolve process engine that is tenant specific.
 */
public class TenantProcessEngineResolver {

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param tenantEngineManager The tenant engine manager.
   */
  TenantProcessEngineResolver(TenantEngineManager tenantEngineManager) {

    this.tenantEngineManager = tenantEngineManager;
  }

  /**
   * Get the engine.
   *
   * @return The engine.
   */
  public ProcessEngine engine() {
    return tenantEngineManager.getEngine(ThreadLocalStorage.getTenant());
  }

  /**
   * Get the runtime service.
   *
   * @return The service.
   */
  public RuntimeService runtimeService() {
    return engine().getRuntimeService();
  }

  /**
   * Get the task service.
   *
   * @return The service.
   */
  public TaskService taskService() {
    return engine().getTaskService();
  }

  /**
   * Get the repository service.
   *
   * @return The service.
   */
  public RepositoryService repositoryService() {
    return engine().getRepositoryService();
  }

}
