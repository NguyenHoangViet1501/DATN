package com.leadsgen.accounting.reconciliation;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Giống TestcontainersConfiguration nhưng nâng max_allowed_packet của MySQL để seed lớn
 * (V7__seed_product_variants.sql ~5.4MB 1 INSERT) không vượt giới hạn mặc định 1MB. Chỉ dùng cho
 * benchmark. Cần Docker.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PerfTestcontainersConfiguration {

  @Bean
  @ServiceConnection
  MySQLContainer<?> mysqlContainer() {
    return new MySQLContainer<>(DockerImageName.parse("mysql:8.0"))
        .withCommand("--max-allowed-packet=134217728");
  }

  @Bean
  @ServiceConnection(name = "redis")
  GenericContainer<?> redisContainer() {
    return new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
  }
}
