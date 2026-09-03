package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.SupplierCostReconService.ImportResult;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền của đối soát giá vốn tự tính: nghe event, nạp Sale report + tính, rồi cập nhật job.
 * Lỗi async ghi vào job (markFailed) — không nuốt âm thầm (§1.21 #6).
 */
@Component
@RequiredArgsConstructor
public class SupplierCostReconWorker {

  private static final Logger log = LoggerFactory.getLogger(SupplierCostReconWorker.class);

  private final SupplierCostReconService reconService;
  private final SupplierCostJobService jobService;

  @Async("priceImportExecutor")
  @EventListener
  public void onSubmitted(SupplierCostReconSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      ImportResult result =
          reconService.importSaleReport(event.content(), event.sourceFile(), event.jobId());
      // File invoice xưởng nạp KÈM lúc import → áp luôn để có chênh lệch ngay, khỏi phải thao tác
      // 2 bước. Nạp sau ở trang kết quả vẫn dùng đúng hàm này.
      //
      // Áp file xưởng TRƯỚC khi báo SUCCEEDED: FE poll trạng thái job và dừng ngay khi thấy
      // SUCCEEDED để hiện popup kết quả. Báo xong trước rồi mới áp file thì popup chộp đúng lúc
      // chưa dòng nào có số xưởng — hiện 0 package khớp / 0 lệch và nhãn "chưa nạp file xưởng",
      // phải F5 mới thấy số thật.
      if (event.workshopContent() != null && event.workshopContent().length > 0) {
        // recordHistory = false: file nạp kèm là một phần của lần chạy đầu, không phải bổ sung.
        jobService.applyWorkshopFile(
            event.jobId(), event.workshopContent(), event.workshopFile(), false);
      }
      jobService.markSucceeded(
          event.jobId(), result.summary(), result.rowsTotal(), result.rowsSkipped());
    } catch (BusinessException e) {
      log.warn("Đối soát giá vốn lỗi nghiệp vụ (job {}): {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
    } catch (RuntimeException e) {
      log.error("Đối soát giá vốn thất bại (job {})", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
