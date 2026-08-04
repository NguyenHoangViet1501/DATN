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
    return importExecutor("price-import-");
  }

  @Bean(name = "saleReportImportExecutor")
  public Executor saleReportImportExecutor() {
    return importExecutor("sale-report-import-");
  }

  @Bean(name = "productUpdateExecutor")
  public Executor productUpdateExecutor() {
    return importExecutor("product-update-");
  }

  @Bean(name = "costReportImportExecutor")
  public Executor costReportImportExecutor() {
    return importExecutor("cost-report-import-");
  }

  /**
   * Pool nền cho query Sale report từ Oracle. Cố ý dùng PLATFORM thread (ThreadPoolTaskExecutor)
   * chứ KHÔNG virtual thread: query Oracle nặng + ojdbc giữ synchronized (§1.13 tránh pinning) và
   * để interrupt của request không đụng tới socket JDBC.
   */
  @Bean(name = "saleReportOracleExecutor")
  public Executor saleReportOracleExecutor() {
    return importExecutor("sale-report-oracle-");
  }

  /**
   * Pool chạy song song TỪNG NGÀY của 1 query Sale report. Tách riêng khỏi worker executor để worker
   * (đang block chờ các ngày) không giành thread với chính các task ngày. Số luồng ≤ pool Oracle (4).
   */
  @Bean(name = "saleReportDayExecutor")
  public Executor saleReportDayExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    // ≤ 3 để chừa 1 connection Oracle (pool 4) cho job single-day / cancel chạy đồng thời.
    executor.setCorePoolSize(3);
    executor.setMaxPoolSize(3);
    executor.setQueueCapacity(64);
    executor.setThreadNamePrefix("sale-report-day-");
    executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(120);
    executor.initialize();
    return executor;
  }

  /** Pool nhỏ cho tác vụ import I/O-bound (DB); cấu hình rõ core/max/queue/rejection (§1.13). */
  private Executor importExecutor(String threadPrefix) {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(50);
    executor.setThreadNamePrefix(threadPrefix);
    // Hàng đợi đầy → chạy ngay trên thread gọi (không nuốt job âm thầm).
    executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(120);
    executor.initialize();
    return executor;
  }
}
