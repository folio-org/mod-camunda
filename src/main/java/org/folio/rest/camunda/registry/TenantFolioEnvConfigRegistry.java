package org.folio.rest.camunda.registry;

import java.util.concurrent.ConcurrentHashMap;
import org.folio.rest.camunda.config.FolioEnvConfig;
import org.springframework.stereotype.Component;

/**
 * A registry of FolioEnvConfig maps in a per-tenant basis.
 */
@Component
public class TenantFolioEnvConfigRegistry {

    private final ConcurrentHashMap<String, FolioEnvConfig> registry;

    private final FolioEnvConfig template;

    /**
     * Initializer.
     *
     * @param template The FolioEnvConfig as defined in application.yaml or environment variables.
     */
    public TenantFolioEnvConfigRegistry(FolioEnvConfig template) {

      this.template = template;

      registry = new ConcurrentHashMap<>();
    }

    /**
     * Unprovision the FolioEnvConfig, deleting it from registry for the given tenant.
     *
     * @param tenant The tenant name.
     */
    public void unprovision(String tenant) {

      registry.remove(tenant);
    }

    /**
     * Provision the FolioEnvConfig, adding a copy to the registry for the tenant.
     *
     * @param tenant The tenant name.
     */
    public void provision(String tenant) {

      registry.put(tenant, template.copy());
    }

    /**
     * Get the FolioEnvConfig for the tenant.
     *
     * @param tenant The tenant name.
     *
     * @return The tenant config.
     */
    public FolioEnvConfig getConfig(String tenant) {

      // Guarantee that the configuration exists for the tenant.
      registry.computeIfAbsent(tenant, key -> {
        return template.copy();
      });

      return registry.get(tenant);
    }
}
