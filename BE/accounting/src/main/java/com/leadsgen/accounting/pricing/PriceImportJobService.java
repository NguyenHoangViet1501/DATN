package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Quản lý vòng đời job import giá bán (tạo, tra cứu, cập nhật trạng thái). */
public interface PriceImportJobService {

  /**
   * Tạo job PENDING và kích hoạt xử lý nền. {@code source}=FACTORY|PROMOTION. {@code window} = cửa
   * sổ hiệu lực giá xưởng (FACTORY); null với KM. Trả job đã lưu.
   */
  PriceImportJob submit(byte[] content, String sourceFile, PriceSource source, ImportWindow window);

  PriceImportJob get(UUID id);

  /**
   * Lịch sử import phân trang, sort created_at DESC. {@code from}/{@code to} (ngày, có thể null)
   * lọc theo created_at trong múi giờ VN; null = không giới hạn đầu/cuối tương ứng.
   */
  PriceImportJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to, String q);

  /** Chi tiết created/skipped của job (có cấu trúc theo trường). */
  List<PriceImportJobDetail> details(UUID id);

  /**
   * Thu hồi 1 lần import giá XƯỞNG: soft-delete (active=0) toàn bộ giá của batch (= jobId) trên 5
   * bảng, đánh dấu revoked_at. Đối soát sẽ tự bỏ qua + fallback window khác. Chỉ áp dụng job
   * FACTORY; job KM/khác → 422. Idempotent: gọi lại khi đã thu hồi → trả về job, không đổi gì.
   */
  PriceImportJobResponse revoke(UUID id);

  void markRunning(UUID id);

  void markSucceeded(UUID id, ImportSummaryResponse summary);

  void markFailed(UUID id, String errorMessage);
}
