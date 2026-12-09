package org.folio.rest.camunda.config;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import org.folio.rest.camunda.provider.LoggerProvider;
import org.folio.rest.camunda.provisioner.OperatonTenantProvisioner;
import org.folio.spring.tenant.config.JpaPropertiesHibernateConfig;
import org.folio.spring.tenant.config.TenantConfig;
import org.folio.spring.tenant.datasource.LazyInitDataSource;
import org.operaton.bpm.engine.impl.cfg.ProcessEnginePlugin;
import org.operaton.bpm.spring.boot.starter.configuration.Ordering;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;

@Configuration
public class CamundaConfig {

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
  DataSource dataSource(DataSourceProperties props, @Lazy OperatonTenantProvisioner provisioner) throws SQLException {

    final HikariDataSource dataSource = props
      .initializeDataSourceBuilder()
      .type(HikariDataSource.class)
      .build();

    return new LazyInitDataSource(dataSource, provisioner);
  }

  @Bean
  @Order(Ordering.DEFAULT_ORDER + 1)
  static ProcessEnginePlugin processEnginePlugin(JpaPropertiesHibernateConfig jpaPropertiesHibernateConfig, TenantConfig tenantConfig) {

    return new CamundaProcessEngineConfig(jpaPropertiesHibernateConfig, tenantConfig);
  }

}
