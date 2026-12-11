package org.folio.rest.camunda.controller;

import static org.folio.rest.camunda.service.WorkflowHistoryService.SORT_BY_INCIDENT_TIME_STAMP;
import static org.folio.rest.camunda.service.WorkflowHistoryService.SORT_BY_START_TIME;
import static org.folio.rest.camunda.service.WorkflowHistoryService.SORT_ORDER_ASC;

import java.util.List;
import org.folio.rest.camunda.service.WorkflowHistoryService;
import org.operaton.bpm.engine.rest.dto.history.HistoricProcessInstanceDto;
import org.operaton.bpm.engine.rest.dto.runtime.IncidentDto;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/camunda/history")
public class HistoryController {

  private final WorkflowHistoryService historyService;

  /**
   * Initializer.
   *
   * @param historyService The history service.
   */
  public HistoryController(WorkflowHistoryService historyService) {
    this.historyService = historyService;
  }

  @GetMapping(value = "/process-instance", produces = { MediaType.APPLICATION_JSON_VALUE })
  public List<HistoricProcessInstanceDto> getHistoryByProcessDefinition(
    @RequestParam String processDefinitionId,
    @RequestParam(defaultValue = SORT_BY_START_TIME) String sortBy,
    @RequestParam(defaultValue = SORT_ORDER_ASC) String sortOrder
  ) {
    return historyService.getHistoryByProcessDefinition(processDefinitionId, sortBy, sortOrder);
  }

  @GetMapping(value = "/incident", produces = { MediaType.APPLICATION_JSON_VALUE })
  public List<IncidentDto> getIncidentsByProcessInstance(
    @RequestParam String processInstanceId,
    @RequestParam(defaultValue = SORT_BY_INCIDENT_TIME_STAMP) String sortBy,
    @RequestParam(defaultValue = SORT_ORDER_ASC) String sortOrder
  ) {
    return historyService.getIncidentsByProcessInstance(processInstanceId, sortBy, sortOrder);
  }

}
