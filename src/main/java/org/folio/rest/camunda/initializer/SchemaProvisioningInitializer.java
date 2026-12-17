package org.folio.rest.camunda.initializer;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.folio.spring.tenant.service.SchemaService;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

/**
 * Trigger initialization on start.
 */
@Component
public class SchemaProvisioningInitializer implements SmartInitializingSingleton {

  private final DataSource dataSource;

  private final SchemaService schemaService;

  private final OperatonTenantProvisioner operatonTenantProvisioner;

  /**
   * Initializer.
   *
   * @param dataSource                The data source.
   * @param schemaService             The schema service.
   * @param operatonTenantProvisioner The tenant provisioner.
   */
  public SchemaProvisioningInitializer(DataSource dataSource, SchemaService schemaService, OperatonTenantProvisioner operatonTenantProvisioner) {

    this.dataSource = dataSource;
    this.schemaService = schemaService;
    this.operatonTenantProvisioner = operatonTenantProvisioner;
  }

  @Override
  public void afterSingletonsInstantiated() {
    try {
      schemaService.triggerProvisioning(dataSource, operatonTenantProvisioner);
    } catch (SQLException e) {
      throw new RuntimeException(e);
    }
  }

}
