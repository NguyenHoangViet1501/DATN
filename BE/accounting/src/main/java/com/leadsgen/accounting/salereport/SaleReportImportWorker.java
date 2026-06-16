package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền: lắng nghe {@link SaleReportImportSubmittedEvent}, gọi import (transaction riêng) và cập
 * nhật trạng thái job, rồi TÍNH & GHI snapshot đối soát (đóng băng kết quả). Lỗi async ghi vào job
 * (markFailed) — không nuốt âm thầm (§1.21 #6). Lỗi đối soát KHÔNG làm hỏng import (đã thành công) →
 * chỉ log, có thể tính lại sau.
 */
@Component
@RequiredArgsConstructor
public class SaleReportImportWorker {

  private static final Logger log = LoggerFactory.getLogger(SaleReportImportWorker.class);

  private final SaleReportImportService importService;
  private final SaleReportImportJobService jobService;
  private final RevenueReconciliationService reconciliationService;

  @Async("saleReportImportExecutor")
  @EventListener
  public void onSubmitted(SaleReportImportSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      SaleReportImportSummary summary =
          importService.importSaleReport(event.content(), event.sourceFile(), event.jobId());
      jobService.markSucceeded(event.jobId(), summary);
    } catch (RuntimeException e) {
      log.error("Import Sale report thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), e.getMessage());
      return;
    }
    try {
      reconciliationService.reconcileAndPersist(event.jobId());
    } catch (RuntimeException e) {
      log.error("Tính & ghi snapshot đối soát thất bại cho job {} (import vẫn OK)", event.jobId(), e);
      return;
    }
    if (event.paymentContent() == null) {
      return;
    }
    try {
      reconciliationService.applyPaymentHistory(event.jobId(), event.paymentContent());
    } catch (RuntimeException e) {
      log.error("Apply payment_history thất bại cho job {} (snapshot đối soát vẫn OK)", event.jobId(), e);
    }
  }
}
