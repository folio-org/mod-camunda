package org.folio.rest.camunda.service;

import java.util.List;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.spring.tenant.storage.ThreadLocalStorage;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.history.HistoricProcessInstanceQuery;
import org.operaton.bpm.engine.rest.dto.history.HistoricProcessInstanceDto;
import org.operaton.bpm.engine.rest.dto.runtime.IncidentDto;
import org.operaton.bpm.engine.runtime.IncidentQuery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Provide the history functionality.
 *
 * This is named "WorkflowHistoryService" due to a conflict with "HistoryService" bean provided by Operaton.
 */
@Service
public class WorkflowHistoryService {

  private static final Logger LOG = LoggerFactory.getLogger(WorkflowHistoryService.class);

  /**
   * Sort by activity ID.
   */
  public static final String SORT_BY_ACTIVITY_ID = "ActivityId";

  /**
   * Sort by business key.
   */
  public static final String SORT_BY_BUSINESS_KEY = "businessKey";

  /**
   * Sort by cause incident ID.
   */
  public static final String SORT_BY_CAUSE_INCIDENT_ID = "causeIncidentId";

  /**
   * Sort by configuration.
   */
  public static final String SORT_BY_CONFIGURATION = "configuration";

  /**
   * Sort by create time.
   */
  public static final String SORT_BY_CREATE_TIME = "createTime";

  /**
   * Sort by duration.
   */
  public static final String SORT_BY_DURATION = "duration";

  /**
   * Sort by end time.
   */
  public static final String SORT_BY_END_TIME = "endTime";

  /**
   * Sort by execution ID.
   */
  public static final String SORT_BY_EXECUTION_ID = "executionId";

  /**
   * Sort by history configuration.
   */
  public static final String SORT_BY_HISTORY_CONFIGURATION = "historyConfiguration";

  /**
   * Sort by incident ID.
   */
  public static final String SORT_BY_INCIDENT_ID = "incidentId";

  /**
   * Sort by incident message.
   */
  public static final String SORT_BY_INCIDENT_MESSAGE = "incidentMessage";

  /**
   * Sort by incident state.
   */
  public static final String SORT_BY_INCIDENT_STATE = "incidentState";

  /**
   * Sort by incident time stamp.
   */
  public static final String SORT_BY_INCIDENT_TIME_STAMP = "incidentTimestamp";

  /**
   * Sort by incident type.
   */
  public static final String SORT_BY_INCIDENT_TYPE = "incidentType";

  /**
   * Sort by process definition ID.
   */
  public static final String SORT_BY_PROCESS_DEFINITION_ID = "processDefinitionId";

  /**
   * Sort by process definition name.
   */
  public static final String SORT_BY_PROCESS_DEFINITION_NAME = "processDefinitionName";

  /**
   * Sort by process definition key.
   */
  public static final String SORT_BY_PROCESS_DEFINITION_KEY = "processDefinitionKey";

  /**
   * Sort by process definition version.
   */
  public static final String SORT_BY_PROCESS_DEFINITION_VERSION = "processDefinitionVersion";

  /**
   * Sort by process instance ID.
   */
  public static final String SORT_BY_PROCESS_INSTANCE_ID = "processInstanceId";

  /**
   * Sort by root cause incident ID.
   */
  public static final String SORT_BY_ROOT_CAUSE_INCIDENT_ID = "rootCauseIncidentId";

  /**
   * Sort by start time.
   */
  public static final String SORT_BY_START_TIME = "startTime";

  /**
   * Sort by tenant ID.
   */
  public static final String SORT_BY_TENANT_ID = "tenantId";

  /*
   * Sort order ascend.
   */
  public static final String SORT_ORDER_ASC = "asc";

  /*
   * Sort order descend.
   */
  public static final String SORT_ORDER_DESC = "desc";


  private final TenantEngineManager tenantEngineManager;

  /**
   * Initializer.
   *
   * @param tenantEngineManager The tenant engine manager.
   */
  public WorkflowHistoryService(TenantEngineManager tenantEngineManager) {

    this.tenantEngineManager = tenantEngineManager;
  }

  /**
   * Get the history for the given process definition.
   *
   * @param processDefinitionId The process definition ID.
   * @param sortBy              The sort by.
   * @param sortOrder           The sort order.
   *
   * @return The resulting list of DTOs.
   */
  public List<HistoricProcessInstanceDto> getHistoryByProcessDefinition(String processDefinitionId, String sortBy, String sortOrder) {

    final String tenant = ThreadLocalStorage.getTenant();
    final ProcessEngine engine = tenantEngineManager.getEngine(tenant);

    LOG.debug("Fetching history for tenant '{}', process definition '{}', sortBy '{}', and sortOrder '{}'.", tenant, processDefinitionId, sortBy, sortOrder);

    HistoricProcessInstanceQuery query = engine.getHistoryService()
      .createHistoricProcessInstanceQuery()
      .processDefinitionId(processDefinitionId);

    if (SORT_BY_BUSINESS_KEY.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceBusinessKey();
    } else if (SORT_BY_DURATION.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceDuration();
    } else if (SORT_BY_END_TIME.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceEndTime();
    } else if (SORT_BY_PROCESS_DEFINITION_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessDefinitionId();
    } else if (SORT_BY_PROCESS_DEFINITION_NAME.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessDefinitionName();
    } else if (SORT_BY_PROCESS_DEFINITION_KEY.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessDefinitionKey();
    } else if (SORT_BY_PROCESS_DEFINITION_VERSION.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessDefinitionVersion();
    } else if (SORT_BY_PROCESS_INSTANCE_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceId();
    } else if (SORT_BY_START_TIME.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceStartTime();
    } else if (SORT_BY_TENANT_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByTenantId();
    }

    if (SORT_ORDER_ASC.equalsIgnoreCase(sortOrder)) {
      query = query.asc();
    } else if (SORT_ORDER_DESC.equalsIgnoreCase(sortOrder)) {
      query = query.desc();
    }

    return query
      .list()
      .stream()
      .map(HistoricProcessInstanceDto::fromHistoricProcessInstance)
      .toList();
  }

  /**
   * Get the incident history for the given process instance.
   *
   * @param processInstanceId The process instance ID.
   * @param sortBy            The sort by.
   * @param sortOrder         The sort order.
   * @return
   */
  public List<IncidentDto> getIncidentsByProcessInstance(String processInstanceId, String sortBy, String sortOrder) {

    final String tenant = ThreadLocalStorage.getTenant();
    final ProcessEngine engine = tenantEngineManager.getEngine(tenant);

    LOG.debug("Fetching run time incidents for tenant '{}', process instance '{}', sortBy '{}', and sortOrder '{}'.", tenant, processInstanceId, sortBy, sortOrder);

    IncidentQuery query = engine.getRuntimeService()
      .createIncidentQuery()
      .processInstanceId(processInstanceId);

    query = configureIncidentQuery(processInstanceId, sortBy, sortOrder, query);

    return query
      .list()
      .stream()
      .map(IncidentDto::fromIncident)
      .toList();
  }

  /**
   * Configure the runtime incidents query for the given process instance.
   *
   * @param processInstanceId The process instance ID.
   * @param sortBy            The sort by.
   * @param sortOrder         The sort order.
   * @param query             The incident query.
   *
   * @return The configured query.
   */
  public IncidentQuery configureIncidentQuery(String processInstanceId, String sortBy, String sortOrder, IncidentQuery query) {

    if (SORT_BY_ACTIVITY_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByActivityId();
    } else if (SORT_BY_CAUSE_INCIDENT_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByCauseIncidentId();
    } else if (SORT_BY_CONFIGURATION.equalsIgnoreCase(sortBy)) {
      query = query.orderByConfiguration();
    } else if (SORT_BY_EXECUTION_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByExecutionId();
    } else if (SORT_BY_INCIDENT_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByIncidentId();
    } else if (SORT_BY_INCIDENT_MESSAGE.equalsIgnoreCase(sortBy)) {
      query = query.orderByIncidentMessage();
    } else if (SORT_BY_INCIDENT_TIME_STAMP.equalsIgnoreCase(sortBy)) {
      query = query.orderByIncidentTimestamp();
    } else if (SORT_BY_INCIDENT_TYPE.equalsIgnoreCase(sortBy)) {
      query = query.orderByIncidentType();
    } else if (SORT_BY_PROCESS_DEFINITION_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessDefinitionId();
    } else if (SORT_BY_PROCESS_INSTANCE_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByProcessInstanceId();
    } else if (SORT_BY_ROOT_CAUSE_INCIDENT_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByRootCauseIncidentId();
    } else if (SORT_BY_TENANT_ID.equalsIgnoreCase(sortBy)) {
      query = query.orderByTenantId();
    }

    if (SORT_ORDER_ASC.equalsIgnoreCase(sortOrder)) {
      query = query.asc();
    } else if (SORT_ORDER_DESC.equalsIgnoreCase(sortOrder)) {
      query = query.desc();
    }

    return query;
  }

}
