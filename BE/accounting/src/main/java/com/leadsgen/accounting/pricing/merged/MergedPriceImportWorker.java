package com.leadsgen.accounting.pricing.merged;

import com.leadsgen.accounting.pricing.merged.dto.MergedImportResultResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền: lắng nghe {@link MergedImportSubmittedEvent}, chạy import giá đầy đủ (có thể vài phút
 * với file vài chục nghìn dòng) rồi cập nhật trạng thái job vào {@link MergedImportJobTracker}. Lỗi
 * ghi vào job (markFailed) — KHÔNG nuốt âm thầm (§1.21 #6). Client poll job để biết kết quả.
 */
@Component
@RequiredArgsConstructor
public class MergedPriceImportWorker {

  private static final Logger log = LoggerFactory.getLogger(MergedPriceImportWorker.class);

  private final MergedPriceImportService importService;
  private final MergedImportJobTracker tracker;

  @Async("priceImportExecutor")
  @EventListener
  public void onSubmitted(MergedImportSubmittedEvent event) {
    tracker.markRunning(event.jobId());
    try {
      MergedImportResultResponse result =
          importService.importMergedPriceSheet(
              event.content(), event.sourceFile(), event.dateVersion());
      tracker.markSucceeded(event.jobId(), result);
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ (file sai định dạng...) → message thân thiện + có ErrorCode → hiện cho user.
      log.warn("Import giá đầy đủ lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      tracker.markFailed(event.jobId(), e.getMessage());
    } catch (RuntimeException e) {
      // Lỗi không lường trước: KHÔNG lộ message trần ra FE (§1.17) → message generic, log đầy đủ.
      log.error("Import giá đầy đủ thất bại cho job {}", event.jobId(), e);
      tracker.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
