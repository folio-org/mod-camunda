package org.folio.rest.camunda.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.repository.ProcessDefinitionQuery;
import org.operaton.bpm.engine.rest.dto.repository.ProcessDefinitionDto;
import org.operaton.bpm.engine.rest.dto.runtime.ProcessInstanceDto;
import org.operaton.bpm.engine.runtime.ProcessInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Provide the process definition functionality.
 */
@Service
public class ProcessDefinitionService {

  private static final Logger LOG = LoggerFactory.getLogger(ProcessDefinitionService.class);

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param tenantEngineManager The tenant engine manager.
   */
  public ProcessDefinitionService(TenantEngineManager tenantEngineManager) {

    this.tenantEngineManager = tenantEngineManager;
  }

  /**
   * Get the process definition for some deployment.
   *
   * @param deploymentId The process deployment ID.
   * @param versionTag   The version tag.
   * @param maxResults   The maximum results.
   *
   * @return The resulting list of DTOs.
   */
  public List<ProcessDefinitionDto> getProcessDefinition(String deploymentId, String versionTag, int maxResults) {

    final String tenant = ThreadLocalStorage.getTenant();
    final ProcessEngine engine = tenantEngineManager.getEngine(tenant);

    LOG.debug("Fetching process definition for tenant '{}', deployment ID '{}', versionTag '{}', and max results of {}.", tenant, deploymentId, versionTag, maxResults);

    ProcessDefinitionQuery query = engine.getRepositoryService()
      .createProcessDefinitionQuery()
      .deploymentId(deploymentId);

    if (versionTag != null && !versionTag.isBlank()) {
      query = query.versionTag(versionTag);
    }

    return query
      .listPage(0, maxResults)
      .stream()
      .map(ProcessDefinitionDto::fromProcessDefinition)
      .toList();
  }

  /**
   * Initiate the start job for some process.
   *
   * @param processInstanceId The process instance ID to start.
   * @param variables         Any variables to pass when starting the process instance.
   *
   * @return The started process instance.
   */
  public ProcessInstanceDto startProcess(String processInstanceId, Map<String, Object> variables) {

    final String tenant = ThreadLocalStorage.getTenant();
    final ProcessEngine engine = tenantEngineManager.getEngine(tenant);

    final Map<String, Object> vars = variables == null
      ? new HashMap<>()
      : variables;

    LOG.debug("Starting process for tenant '{}', process definition ID '{}', and a total of {} variables.", tenant, processInstanceId, vars.size());

    final ProcessInstance processInstance = engine
      .getRuntimeService()
      .startProcessInstanceById(processInstanceId, vars);

    return ProcessInstanceDto.fromProcessInstance(processInstance);
  }

}
