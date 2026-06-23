package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Quản lý vòng đời job import giá bán (tạo, tra cứu, cập nhật trạng thái). */
public interface PriceImportJobService {

  /** Tạo job PENDING và kích hoạt xử lý nền. {@code source}=FACTORY|PROMOTION. Trả job đã lưu. */
  PriceImportJob submit(byte[] content, String sourceFile, PriceSource source);

  PriceImportJob get(UUID id);

  /**
   * Lịch sử import phân trang, sort created_at DESC. {@code from}/{@code to} (ngày, có thể null)
   * lọc theo created_at trong múi giờ VN; null = không giới hạn đầu/cuối tương ứng.
   */
  PriceImportJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to);

  /** Chi tiết created/skipped của job (có cấu trúc theo trường). */
  List<PriceImportJobDetail> details(UUID id);

  void markRunning(UUID id);

  void markSucceeded(UUID id, ImportSummaryResponse summary);

  void markFailed(UUID id, String errorMessage);
}
