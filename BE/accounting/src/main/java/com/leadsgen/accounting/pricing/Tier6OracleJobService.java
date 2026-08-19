package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import java.util.UUID;

/**
 * Vòng đời job "tự động cập nhật giá tier 6". Dùng lại bảng {@code price_import_jobs} (cùng bản
 * chất: 1 lần nạp giá, có lịch sử) — client poll trạng thái qua GET /api/v1/price-imports/{jobId}.
 */
public interface Tier6OracleJobService {

  /** Tạo job PENDING (commit ngay) rồi phát event cho worker xử lý nền. */
  PriceImportJob submit(String shortcode, String tag);

  void markRunning(UUID id);

  void markSucceeded(UUID id, Tier6ImportResultResponse result);

  void markFailed(UUID id, String errorMessage);
}
