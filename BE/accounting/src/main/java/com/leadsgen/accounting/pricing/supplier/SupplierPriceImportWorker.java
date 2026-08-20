package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.io.ByteArrayInputStream;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker chạy nền: nghe {@link SupplierPriceImportSubmittedEvent}, gọi import (transaction riêng)
 * và cập nhật trạng thái job. Lỗi async ghi vào job (markFailed) — không nuốt âm thầm (§1.21 #6).
 */
@Component
@RequiredArgsConstructor
public class SupplierPriceImportWorker {

  private static final Logger log = LoggerFactory.getLogger(SupplierPriceImportWorker.class);

  private final SupplierPriceImportService importService;
  private final SupplierPriceImportJobService jobService;

  @Async("priceImportExecutor")
  @EventListener
  public void onSubmitted(SupplierPriceImportSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      ImportSummaryResponse summary =
          importService.importSupplierSheet(
              new ByteArrayInputStream(event.content()),
              event.sourceFile(),
              event.jobId(),
              event.window());
      jobService.markSucceeded(event.jobId(), summary);
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ (file sai định dạng…) → message thân thiện, hiện cho user.
      log.warn("Import giá trả sup lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
    } catch (RuntimeException e) {
      // Lỗi không lường trước: KHÔNG lộ message trần ra FE (§1.17) → generic, log đầy đủ.
      log.error("Import giá trả sup thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
