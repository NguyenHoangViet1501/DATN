package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker @Async xử lý import giá vốn nền: markRunning → import → markSucceeded/markFailed. Lỗi
 * nghiệp vụ ghi message thân thiện; lỗi không lường trước ghi message generic (§1.17).
 */
@Component
@RequiredArgsConstructor
public class CostReportImportWorker {

  private static final Logger log = LoggerFactory.getLogger(CostReportImportWorker.class);

  private final CostReportImportService importService;
  private final CostImportJobService jobService;

  @Async("costReportImportExecutor")
  @EventListener
  public void onSubmitted(CostReportImportSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    CostImportSummary summary;
    try {
      summary =
          importService.importCostReport(
              event.content(), event.sourceFile(), event.jobId(), event.invoiceMonth());
    } catch (BusinessException e) {
      log.warn("Import giá vốn lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
      return;
    } catch (RuntimeException e) {
      log.error("Import giá vốn thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
      return;
    }
    // Áp file xưởng (nếu có) ngay sau import report — lỗi áp xưởng KHÔNG làm hỏng import (vẫn
    // SUCCEEDED, bổ sung lại sau qua endpoint riêng).
    if (event.workshopContent() != null) {
      try {
        WorkshopApplyResult ws =
            importService.applyWorkshopCosts(
                event.jobId(), event.workshopContent(), event.workshopSourceFile());
        jobService.recordWorkshopResult(event.jobId(), ws);
        log.info(
            "Áp dữ liệu xưởng cho job {}: khớp {}/{} dòng (không khớp {})",
            event.jobId(),
            ws.matched(),
            ws.total(),
            ws.unmatched());
      } catch (RuntimeException e) {
        log.error("Áp dữ liệu xưởng thất bại cho job {} (import report vẫn OK)", event.jobId(), e);
      }
    }
    jobService.markSucceeded(event.jobId(), summary);
  }
}
