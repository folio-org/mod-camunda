package org.folio.rest.camunda.controller;

import java.util.List;
import java.util.Map;
import org.folio.rest.camunda.service.ProcessDefinitionService;
import org.operaton.bpm.engine.rest.dto.repository.ProcessDefinitionDto;
import org.operaton.bpm.engine.rest.dto.runtime.ProcessInstanceDto;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/camunda/process-definition")
public class ProcessDefinitionController {

  private final ProcessDefinitionService processDefinitionService;

  /**
   * Initializer.
   *
   * @param processDefinitionService The process definition service.
   */
  public ProcessDefinitionController(ProcessDefinitionService processDefinitionService) {
    this.processDefinitionService = processDefinitionService;
  }

  @GetMapping(produces = { MediaType.APPLICATION_JSON_VALUE })
  public List<ProcessDefinitionDto> getHistory(
    @RequestParam String deploymentId,
    @RequestParam(required = false) String versionTag,
    @RequestParam(defaultValue = "1") int maxResults
  ) {
    return processDefinitionService.getProcessDefinition(deploymentId, versionTag, maxResults);
  }

  @PostMapping("/{id}/start")
  public ProcessInstanceDto startProcess(
    @PathVariable String id,
    @RequestBody(required = false) Map<String, Object> variables
  ) {
    return processDefinitionService.startProcess(id, variables);
  }

}
