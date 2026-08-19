package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import com.leadsgen.accounting.pricing.exception.PriceImportJobNotFoundException;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời job cập nhật giá tier 6 từ Oracle. {@code submit} lưu job PENDING (commit ngay) rồi phát
 * event để worker @Async xử lý nền; các mark* chạy transaction riêng để trạng thái luôn được ghi kể
 * cả khi transaction ghi giá rollback (mirror ProductUpdateJobServiceImpl).
 *
 * <p>Cố ý ĐỂ TRỐNG {@code priceSource}: job này chỉ đụng bậc TIER_6 và KHÔNG gắn {@code batch_id}
 * vào từng dòng giá, nên không thu hồi theo lô được — để trống thì màn Lịch sử không mời người dùng
 * bấm "Thu hồi" một thao tác vô hiệu.
 */
@Service
@RequiredArgsConstructor
public class Tier6OracleJobServiceImpl implements Tier6OracleJobService {

  private static final int MAX_ERROR = 1000;

  private final PriceImportJobRepository jobRepository;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public PriceImportJob submit(String shortcode, String tag) {
    PriceImportJob job =
        jobRepository.save(
            PriceImportJob.builder()
                .sourceFile(sourceFile(shortcode, tag))
                .status(PriceImportStatus.PENDING)
                .build());
    eventPublisher.publishEvent(new Tier6OracleSubmittedEvent(job.getId(), shortcode, tag));
    return job;
  }

  /** Nhãn nguồn hiển thị ở Lịch sử, thay cho tên file khi nguồn là Oracle. */
  private static String sourceFile(String shortcode, String tag) {
    String scope = isBlank(tag) ? "(tất cả xưởng)" : tag;
    return isBlank(shortcode)
        ? "oracle-tier6:" + scope
        : "oracle-tier6:" + shortcode + "@" + scope;
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, Tier6ImportResultResponse result) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.SUCCEEDED);
    job.setRowsTotal(result.rowsTotal());
    job.setVariantsPriced(result.variantsPriced());
    job.setRowsSkipped(result.rowsSkipped());
    // Không có cột riêng cho "SKU không khớp" → ghi vào ghi chú của job cho tra cứu sau.
    job.setSkippedReasons("SKU không khớp variant: " + result.skuNotFound());
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.FAILED);
    job.setErrorMessage(cap(errorMessage, MAX_ERROR));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  private PriceImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new PriceImportJobNotFoundException("Job không tồn tại: " + id));
  }

  private static String cap(String value, int max) {
    if (value == null) {
      return null;
    }
    return value.length() <= max ? value : value.substring(0, max);
  }
}
