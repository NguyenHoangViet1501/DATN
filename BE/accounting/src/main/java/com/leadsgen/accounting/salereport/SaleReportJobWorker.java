package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Worker nền: lắng nghe {@link SaleReportJobSubmittedEvent}, chạy query Oracle (ngoài transaction
 * MySQL — không giữ connection MySQL suốt 2-3 phút) rồi lưu kết quả. Lỗi ghi vào job (markFailed),
 * không nuốt âm thầm (§1.21 #6). Chạy trên platform-thread pool (saleReportOracleExecutor).
 */
@Component
@RequiredArgsConstructor
public class SaleReportJobWorker {

  private static final Logger log = LoggerFactory.getLogger(SaleReportJobWorker.class);

  /** Giới hạn dòng lưu vào job (chặn phình DB/bộ nhớ khi khoảng ngày quá rộng). */
  private static final int STORE_CAP = 100_000;

  private final SaleReportJobService jobService;
  private final OracleSaleReportSource oracleSource;

  @Async("saleReportOracleExecutor")
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onSubmitted(SaleReportJobSubmittedEvent event) {
    UUID jobId = event.jobId();
    if (!jobService.markRunning(jobId)) {
      log.info("Sale report job {} không còn PENDING (đã hủy?) → bỏ chạy.", jobId);
      return;
    }
    try {
      SaleReportRawData data;
      if (event.queryType() == com.leadsgen.accounting.salereport.domain.SaleReportQueryType.PACKAGE_IDS) {
        data = oracleSource.queryByPackageIds(event.packageIds(), STORE_CAP, jobId);
      } else {
        data = oracleSource.query(event.from(), event.to(), STORE_CAP, jobId);
      }
      jobService.markSucceeded(jobId, data, data.rows().size() >= STORE_CAP);
    } catch (BusinessException e) {
      // Có thể do hủy (Statement.cancel → ORA-01013). markFailed đã guard chỉ ghi khi còn RUNNING
      // nên job đã CANCELLED sẽ không bị ghi đè thành FAILED.
      log.warn("Sale report job {} dừng (lỗi nghiệp vụ hoặc bị hủy): {}", jobId, e.getMessage());
      jobService.markFailed(jobId, e.getMessage());
    } catch (RuntimeException e) {
      log.error("Sale report job {} thất bại", jobId, e);
      jobService.markFailed(jobId, ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
