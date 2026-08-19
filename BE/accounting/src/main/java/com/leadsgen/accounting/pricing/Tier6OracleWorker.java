package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Worker nền: lắng nghe {@link Tier6OracleSubmittedEvent}, query lại Oracle rồi ghi giá tier 6, cập
 * nhật trạng thái job. Lỗi async ghi vào job (markFailed) — không nuốt âm thầm (§1.21 #6).
 */
@Component
@RequiredArgsConstructor
public class Tier6OracleWorker {

  private static final Logger log = LoggerFactory.getLogger(Tier6OracleWorker.class);

  private final Tier6OracleService tier6OracleService;
  private final Tier6OracleJobService jobService;

  @Async("priceImportExecutor")
  @EventListener
  public void onSubmitted(Tier6OracleSubmittedEvent event) {
    jobService.markRunning(event.jobId());
    try {
      jobService.markSucceeded(
          event.jobId(), tier6OracleService.apply(event.shortcode(), event.tag()));
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ (Oracle chưa cấu hình, query lỗi...) → message thân thiện cho user.
      log.warn("Cập nhật giá tier 6 lỗi nghiệp vụ cho job {}: {}", event.jobId(), e.getMessage());
      jobService.markFailed(event.jobId(), e.getMessage());
    } catch (RuntimeException e) {
      // Lỗi không lường trước: KHÔNG lộ message trần ra FE (§1.17) → message generic, log đầy đủ.
      log.error("Cập nhật giá tier 6 thất bại cho job {}", event.jobId(), e);
      jobService.markFailed(event.jobId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
    }
  }
}
