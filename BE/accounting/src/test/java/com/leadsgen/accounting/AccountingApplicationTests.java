package com.leadsgen.accounting;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Smoke test: context khởi động được với MySQL + Redis (Testcontainers). Cần Docker chạy — xem
 * {@link TestcontainersConfiguration}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AccountingApplicationTests {

  @Test
  void contextLoads() {}
}
