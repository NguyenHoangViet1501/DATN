package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostImportSummary;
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
      summary = importService.importCostReport(event.content(), event.sourceFile(), event.jobId());
    } catch (BusinessException e) {
      log.warn("Import giá vốn lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
      return;
    } catch (RuntimeException e) {
      log.error("Import giá vốn thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
      return;
    }
    jobService.markSucceeded(event.jobId(), summary);
  }
}
