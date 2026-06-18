package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền: lắng nghe {@link ProductUpdateSubmittedEvent}, gọi import (transaction riêng) và cập
 * nhật trạng thái job. Lỗi async ghi vào job (markFailed) — không nuốt âm thầm (§1.21 #6).
 */
@Component
@RequiredArgsConstructor
public class ProductUpdateWorker {

  private static final Logger log = LoggerFactory.getLogger(ProductUpdateWorker.class);

  private final ProductUpdateService updateService;
  private final ProductUpdateJobService jobService;

  @Async("productUpdateExecutor")
  @EventListener
  public void onSubmitted(ProductUpdateSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      ProductUpdateSummary summary =
          updateService.importProductUpdate(event.content(), event.sourceFile(), event.jobId());
      jobService.markSucceeded(event.jobId(), summary);
    } catch (RuntimeException e) {
      log.error("Cập nhật sản phẩm thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), e.getMessage());
    }
  }
}
