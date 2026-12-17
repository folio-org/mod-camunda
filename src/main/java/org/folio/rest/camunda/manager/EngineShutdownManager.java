package org.folio.rest.camunda.manager;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/**
 * Manage shutting down of additional process threads used for running asynchronous cron jobs that Spring does not know about.
 */
@Component
public class EngineShutdownManager implements DisposableBean {

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param tenantEngineManager The tenant engine manager.
   */
  public EngineShutdownManager(TenantEngineManager tenantEngineManager) {

    this.tenantEngineManager = tenantEngineManager;
  }

  @Override
  public void destroy() throws Exception {

    tenantEngineManager.deleteEngines();
  }

}
