package org.folio.rest.camunda.initializer;

import java.sql.SQLException;
import javax.sql.DataSource;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

/**
 * Initializer to avoid circular dependencies during provisioning that works with openapi.
 */
@Component
public class TenantProvisioningInitializer implements SmartInitializingSingleton {

  private final OperatonTenantProvisioner provisioner;

  private final DataSource dataSource;

  public TenantProvisioningInitializer(OperatonTenantProvisioner provisioner, DataSource dataSource) {

    this.provisioner = provisioner;
    this.dataSource = dataSource;
  }

  @Override
  public void afterSingletonsInstantiated() {

    try {
      provisioner.provision(dataSource);
    } catch (SQLException e) {
      throw new RuntimeException(e);
    }
  }

}
