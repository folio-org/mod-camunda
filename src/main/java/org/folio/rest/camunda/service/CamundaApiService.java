package org.folio.rest.camunda.service;

import org.folio.rest.camunda.exception.RequestMissingWorkflowException;
import org.folio.rest.camunda.exception.ScriptTaskDeserializeCodeFailure;
import org.folio.rest.camunda.exception.WorkflowAlreadyActiveException;
import org.folio.rest.camunda.listener.ScriptListener;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.utility.LoggerStream;
import org.folio.rest.workflow.model.Workflow;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.operaton.bpm.engine.AuthorizationException;
import org.operaton.bpm.engine.ParseException;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngines;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.exception.NotFoundException;
import org.operaton.bpm.engine.exception.NotValidException;
import org.operaton.bpm.engine.repository.Deployment;
import org.operaton.bpm.model.bpmn.Bpmn;
import org.operaton.bpm.model.bpmn.BpmnModelInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.stereotype.Service;

@Service
public class CamundaApiService {

  private static final Logger LOG = LoggerFactory.getLogger(CamundaApiService.class);

  private static final LoggerStream LOG_STREAM = new LoggerStream(LOG, Level.DEBUG);

  private final BpmnModelFactory bpmnModelFactory;

  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param bpmnModelFactory    The model factory.
   * @param tenantEngineManager The tenant engine manager.
   */
  public CamundaApiService(BpmnModelFactory bpmnModelFactory, TenantEngineManager tenantEngineManager) {

    this.bpmnModelFactory = bpmnModelFactory;
    this.tenantEngineManager = tenantEngineManager;
  }

  public Workflow deployWorkflow(Workflow workflow)
      throws WorkflowAlreadyActiveException, ScriptTaskDeserializeCodeFailure {

    if (workflow == null) {
      throw new RequestMissingWorkflowException("deploy");
    }

    if (Boolean.TRUE.equals(workflow.getActive())) {
      throw new WorkflowAlreadyActiveException(workflow.getId());
    }

    final String tenant = ThreadLocalStorage.getTenant();
    final String schema = ThreadLocalStorage.getSchema();

    LOG.debug("Deploying BPMN Model for Workflow '{}' with ID '{}' for tenant '{}' and schema '{}'.", workflow.getName(), workflow.getId(), tenant, schema);

    BpmnModelInstance modelInstance = bpmnModelFactory.fromWorkflow(workflow);

    Bpmn.validateModel(modelInstance);

    final ProcessEngine processEngine = tenantEngineManager.getEngine(tenant);
    final RepositoryService repositoryService = processEngine.getRepositoryService();

    processEngine.getProcessEngineConfiguration()
      .setClassLoader(ScriptListener.class.getClassLoader())
      .setJobExecutorDeploymentAware(true)
      .setJobExecutorActivate(true);

    try {
      final Deployment deployment = repositoryService.createDeployment().name(workflow.getName())
        .addModelInstance(workflow.getName().replace(" ", "") + ".bpmn", modelInstance)
        .source("mod-workflow")
        .tenantId(tenant)
        .deploy();

      final String deploymentId = deployment.getId();

      workflow.setActive(true);
      workflow.setDeploymentId(deploymentId);
    } catch (NotFoundException | NotValidException | ParseException | AuthorizationException e) {
      Bpmn.writeModelToStream(LOG_STREAM, modelInstance);

      throw e;
    }

    return workflow;
  }

  public Workflow undeployWorkflow(Workflow workflow) {

    if (workflow == null) {
      throw new RequestMissingWorkflowException("undeploy");
    }

    final String tenant = ThreadLocalStorage.getTenant();
    final String schema = ThreadLocalStorage.getSchema();

    LOG.debug("Undeploying BPMN Model for Workflow '{}' with ID '{}' for tenant '{}' and schema '{}'.", workflow.getName(), workflow.getId(), tenant, schema);

    final ProcessEngine processEngine = ProcessEngines.getDefaultProcessEngine();
    final RepositoryService repositoryService = processEngine.getRepositoryService();

    repositoryService.getDeploymentResources(workflow.getDeploymentId()).forEach(deployment -> {
      repositoryService.deleteDeployment(workflow.getDeploymentId(), true);
    });

    workflow.setActive(false);
    workflow.setDeploymentId(null);

    return workflow;
  }

}
