package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import java.io.ByteArrayInputStream;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker chạy nền: lắng nghe {@link PriceImportSubmittedEvent}, gọi import (transaction riêng) và
 * cập nhật trạng thái job. Lỗi async được ghi vào job (markFailed) — không nuốt âm thầm (§1.21 #6).
 */
@Component
@RequiredArgsConstructor
public class PriceImportWorker {

  private static final Logger log = LoggerFactory.getLogger(PriceImportWorker.class);

  private final PriceImportService priceImportService;
  private final PriceImportJobService jobService;

  @Async("priceImportExecutor")
  @EventListener
  public void onSubmitted(PriceImportSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      ImportSummaryResponse summary =
          priceImportService.importPriceSheet(
              new ByteArrayInputStream(event.content()),
              event.sourceFile(),
              event.source(),
              event.jobId());
      jobService.markSucceeded(event.jobId(), summary);
    } catch (RuntimeException e) {
      log.error("Import giá bán thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), e.getMessage());
    }
  }
}
