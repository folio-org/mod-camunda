package org.folio.rest.camunda.config;

import java.lang.reflect.Proxy;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.folio.rest.camunda.manager.TenantEngineManager;
import org.folio.rest.camunda.provider.LoggerProvider;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.service.SchemaService;
import org.operaton.bpm.engine.FormService;
import org.operaton.bpm.engine.HistoryService;
import org.operaton.bpm.engine.IdentityService;
import org.operaton.bpm.engine.ManagementService;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.impl.cfg.ProcessEnginePlugin;
import org.operaton.bpm.spring.boot.starter.configuration.Ordering;
import org.operaton.bpm.spring.boot.starter.property.OperatonBpmProperties;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorJSR310;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorJdk8;
import org.operaton.bpm.spring.boot.starter.spin.OperatonJacksonFormatConfiguratorParameterNames;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;

@Configuration
public class CamundaConfig {

  private static final Class<?>[] OPERATON_SERVICES = {
    ProcessEngine.class,
    RuntimeService.class,
    RepositoryService.class,
    HistoryService.class,
    TaskService.class,
    IdentityService.class,
    ManagementService.class,
    FormService.class,
  };

  @Bean
  Clock clock() {

    return Clock.systemDefaultZone();
  }

  @Bean
  ConcurrentHashMap<String, String> concurrentFolioTokensRecordHashMap() {

    return new ConcurrentHashMap<>();
  }

  @Bean
  LoggerProvider loggerProvider() {

    return new LoggerProvider();
  }

  @Bean
  @Primary
  OperatonBpmProperties operatonBpmProperties() {

    return new OperatonBpmProperties();
  }

  @Bean
  @Primary
  OperatonJacksonFormatConfiguratorJdk8 operatonJacksonFormatConfiguratorJdk8() {

    return new OperatonJacksonFormatConfiguratorJdk8();
  }

  @Bean
  @Primary
  OperatonJacksonFormatConfiguratorJSR310 operatonJacksonFormatConfiguratorJSR310() {

    return new OperatonJacksonFormatConfiguratorJSR310();
  }

  @Bean
  @Primary
  OperatonJacksonFormatConfiguratorParameterNames operatonJacksonFormatConfiguratorParameterNames() {

    return new OperatonJacksonFormatConfiguratorParameterNames();
  }

  @Bean
  @Order(Ordering.DEFAULT_ORDER + 1)
  static ProcessEnginePlugin processEnginePlugin(
    DataSource dataSource, JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig,
    SchemaService schemaService, TenantConfig tenantConfig, TenantEngineManager tenantEngineManager
  ) {

    return new CamundaProcessEngineConfig(dataSource, jpaPropertiesHibernateConfig, schemaService, tenantConfig, tenantEngineManager);
  }

  @Bean
  static BeanFactoryPostProcessor operatonServiceStubs() {
    return beanFactory -> {
      for (Class<?> serviceInterface : OPERATON_SERVICES) {
        if (beanFactory.getBeanNamesForType(serviceInterface).length == 0) {
          beanFactory.registerSingleton(
            serviceInterface.getSimpleName().toLowerCase(),
            Proxy.newProxyInstance(
              serviceInterface.getClassLoader(),
              new Class<?>[]{serviceInterface},
              (proxy, method, args) -> {
                if (method.getName().equals("toString")) return "stub";
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                if (method.getName().equals("equals")) return proxy == args[0];
                Class<?> rt = method.getReturnType();
                if (rt == boolean.class) return false;
                if (rt == int.class) return 0;
                if (rt == long.class) return 0L;
                if (rt == String.class) return "";
                return null;
              }
            )
          );
        }
      }
    };
  }
}
