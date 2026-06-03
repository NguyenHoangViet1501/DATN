package com.leadsgen.accounting.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Thread pool cho tác vụ nền (import giá bán). §1.13: KHÔNG dùng Executors mặc định — cấu hình rõ
 * core/max/queue/rejection. Import là I/O-bound (DB) nhưng số job ít nên pool nhỏ là đủ.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

  @Bean(name = "priceImportExecutor")
  public Executor priceImportExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(50);
    executor.setThreadNamePrefix("price-import-");
    // Hàng đợi đầy → chạy ngay trên thread gọi (không nuốt job âm thầm).
    executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(120);
    executor.initialize();
    return executor;
  }
}
