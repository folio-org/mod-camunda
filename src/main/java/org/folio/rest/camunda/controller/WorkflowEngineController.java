package org.folio.rest.camunda.controller;

import org.folio.rest.camunda.exception.ScriptTaskDeserializeCodeFailure;
import org.folio.rest.camunda.exception.WorkflowAlreadyActiveException;
import org.folio.rest.camunda.service.WorkflowEngineService;
import org.folio.rest.workflow.model.Workflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/camunda/workflow-engine/workflows")
public class WorkflowEngineController {

  private static final Logger LOG = LoggerFactory.getLogger(WorkflowEngineController.class);

  private final WorkflowEngineService workflowEngineService;

  /**
   * Initializer.
   *
   * @param workflowEngineService The workflow engine service.
   */
  public WorkflowEngineController(WorkflowEngineService workflowEngineService) {

    this.workflowEngineService = workflowEngineService;
  }

  @PostMapping(value = "/activate", produces = { MediaType.APPLICATION_JSON_VALUE })
  public Workflow activateWorkflow(@RequestBody Workflow workflow) throws WorkflowAlreadyActiveException, ScriptTaskDeserializeCodeFailure {

    LOG.debug("Activating Workflow: {}", workflow == null ? null : workflow.getId());

    return workflowEngineService.deployWorkflow(workflow);
  }

  @PostMapping(value = "/deactivate", produces = { MediaType.APPLICATION_JSON_VALUE })
  public Workflow deactivateWorkflow(@RequestBody Workflow workflow) {

    LOG.debug("Deactivating Workflow: {}", workflow == null ? null : workflow.getId());

    return workflowEngineService.undeployWorkflow(workflow);
  }
}
