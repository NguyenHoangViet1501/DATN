package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import java.util.List;
import java.util.UUID;

/** Quản lý vòng đời job import giá bán (tạo, tra cứu, cập nhật trạng thái). */
public interface PriceImportJobService {

  /** Tạo job PENDING và kích hoạt xử lý nền. Trả job đã lưu (để lấy id). */
  PriceImportJob submit(byte[] content, String sourceFile);

  PriceImportJob get(UUID id);

  /** Chi tiết created/skipped của job (có cấu trúc theo trường). */
  List<PriceImportJobDetail> details(UUID id);

  void markRunning(UUID id);

  void markSucceeded(UUID id, ImportSummaryResponse summary);

  void markFailed(UUID id, String errorMessage);
}
