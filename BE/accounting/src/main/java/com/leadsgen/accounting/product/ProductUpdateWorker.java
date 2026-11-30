package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.UUID;
import java.util.function.Supplier;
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
    runJob(
        event.jobId(),
        () ->
            updateService.importProductUpdate(event.content(), event.sourceFile(), event.jobId()));
  }

  /** Khung chạy job chung: markRunning → việc chính → markSucceeded/markFailed (§1.21 #6). */
  private void runJob(UUID jobId, Supplier<ProductUpdateSummary> work) {
    jobService.markRunning(jobId);
    try {
      jobService.markSucceeded(jobId, work.get());
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ (file sai định dạng...) → message thân thiện cho user.
      log.warn("Cập nhật sản phẩm lỗi nghiệp vụ cho job {}: {}", jobId, e.getMessage());
      jobService.markFailed(jobId, e.getMessage());
    } catch (RuntimeException e) {
      // Lỗi không lường trước: KHÔNG lộ message trần ra FE (§1.17) → message generic, log đầy đủ.
      log.error("Cập nhật sản phẩm thất bại cho job {}", jobId, e);
      jobService.markFailed(jobId, ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
