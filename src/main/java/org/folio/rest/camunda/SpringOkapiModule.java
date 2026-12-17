package org.folio.rest.camunda;

import org.operaton.bpm.spring.boot.starter.OperatonBpmAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

@SpringBootApplication(
  exclude = {
    OperatonBpmAutoConfiguration.class
  },
  scanBasePackages = {
    "org.folio.rest", "org.folio.spring"
  }
)
@ConfigurationPropertiesScan
public class SpringOkapiModule extends SpringBootServletInitializer {

  @Override
  protected SpringApplicationBuilder configure(SpringApplicationBuilder application) {
    return application.sources(SpringOkapiModule.class);
  }

  public static void main(String[] args) {
    SpringApplication.run(SpringOkapiModule.class, args);
  }

}
