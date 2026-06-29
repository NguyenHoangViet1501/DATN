package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền: lắng nghe {@link SaleReportImportSubmittedEvent}, gọi import (transaction riêng) và
 * cập nhật trạng thái job, rồi TÍNH & GHI snapshot đối soát (đóng băng kết quả). Lỗi async ghi vào
 * job (markFailed) — không nuốt âm thầm (§1.21 #6). Lỗi đối soát KHÔNG làm hỏng import (đã thành
 * công) → chỉ log, có thể tính lại sau.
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
    SaleReportImportSummary summary;
    try {
      summary = importService.importSaleReport(event.content(), event.sourceFile(), event.jobId());
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ (vd file sai định dạng) → message đã thân thiện + có ErrorCode → hiện cho
      // user.
      log.warn("Import Sale report lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
      return;
    } catch (RuntimeException e) {
      // Lỗi không lường trước: KHÔNG lộ message trần ra FE (§1.17) → dùng message generic, log đầy
      // đủ.
      log.error("Import Sale report thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
      return;
    }
    // Đối soát + apply payment_history XONG mới markSucceeded → nút "Xem" trên FE chỉ bật khi dữ
    // liệu
    // ĐỦ (snapshot đã có buyer_paid_actual), tránh hiện trạng thái dở dang "Chưa TT" rồi vài giây
    // sau
    // mới fill. Lỗi đối soát KHÔNG làm hỏng import (đã OK) → chỉ log, có thể tính lại sau.
    try {
      reconciliationService.reconcileAndPersist(event.jobId());
      // LUÔN apply (kể cả không có file payment): content null → mọi order về "Chưa TT"
      // (NO_PAYMENT),
      // tránh để nguyên trạng thái so seller_paid (Khớp/Lệch) khi chưa có thanh toán thực tế.
      reconciliationService.applyPaymentHistory(event.jobId(), event.paymentContent());
    } catch (RuntimeException e) {
      log.error(
          "Đối soát/apply payment_history thất bại cho job {} (import vẫn OK)", event.jobId(), e);
    }
    jobService.markSucceeded(event.jobId(), summary);
  }
}
