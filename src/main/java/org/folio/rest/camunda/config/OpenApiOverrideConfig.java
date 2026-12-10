package org.folio.rest.camunda.config;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.RuntimeService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

/**
 * OpenAPI causes problems, this attempts to work around them.
 */
@Configuration
@Profile("openapi")
public class OpenApiOverrideConfig {

  private static final InvocationHandler INVOCATION_HANDLER = (proxy, method, args) -> {
    // 1. Object methods must return non-null primitives.
    if (method.getDeclaringClass() == Object.class) {
      return switch (method.getName()) {
        case "hashCode" -> System.identityHashCode(proxy);
        case "equals"   -> proxy == args[0];
        case "toString" -> proxy.getClass().getSimpleName() + "Stub";
        default -> null;
      };
    }

    // 2. Operaton/ProcessEngine methods return safe defaults.
    final Class<?> rt = method.getReturnType();

    if (rt == boolean.class)  return false;
    if (rt == int.class)      return 0;
    if (rt == long.class)     return 0L;
    if (rt == double.class)   return 0.0d;
    if (rt == float.class)    return 0.0f;
    if (rt == short.class)    return (short) 0;
    if (rt == byte.class)     return (byte) 0;
    if (rt == char.class)     return '\0';
    if (rt == String.class)   return "";
    if (rt == List.class)     return List.of();
    if (rt == Set.class)      return Set.of();
    if (rt == Map.class)      return Map.of();
    if (rt.isPrimitive())     return 0;

    // 3. Everything else (service objects, collections, etc.) can return null.
    return null;
  };

  @Bean
  @Primary
  ProcessEngine processEngine() {

    return (ProcessEngine) Proxy.newProxyInstance(
      ProcessEngine.class.getClassLoader(),
      new Class<?>[]{ProcessEngine.class},
      INVOCATION_HANDLER
    );
  }

  @Bean
  @Primary
  RuntimeService runtimeService() {
    return (RuntimeService) Proxy.newProxyInstance(
      RuntimeService.class.getClassLoader(),
      new Class<?>[]{RuntimeService.class},
      INVOCATION_HANDLER
    );
  }

  @Bean
  @Primary
  RepositoryService repositoryService() {

    return (RepositoryService) Proxy.newProxyInstance(
      RepositoryService.class.getClassLoader(),
      new Class<?>[]{RepositoryService.class},
      INVOCATION_HANDLER
    );
  }

}
