package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceImportJob;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Vòng đời job import bảng giá trả sup (tạo, tra cứu, lịch sử, thu hồi, cập nhật trạng thái). */
public interface SupplierPriceImportJobService {

  /** Tạo job PENDING và kích hoạt xử lý nền. {@code window} = cửa sổ hiệu lực (bắt buộc). */
  SupplierPriceImportJob submit(byte[] content, String sourceFile, ImportWindow window);

  SupplierPriceImportJob get(UUID id);

  /**
   * Lịch sử import phân trang, sort created_at DESC. {@code from}/{@code to} (có thể null) lọc theo
   * created_at trong múi giờ VN; {@code q} lọc theo tên file.
   */
  SupplierImportJobPageResponse listJobs(
      int page, int size, LocalDate from, LocalDate to, String q);

  /** Chi tiết created/skipped của job. */
  List<PriceImportJobDetail> details(UUID id);

  /**
   * Thu hồi 1 lần import: soft-delete (active=0) toàn bộ giá của batch trên 4 bảng supplier_*, đánh
   * dấu revoked_at. Idempotent: gọi lại khi đã thu hồi → trả job, không đổi gì.
   */
  SupplierImportJobResponse revoke(UUID id);

  void markRunning(UUID id);

  void markSucceeded(UUID id, ImportSummaryResponse summary);

  void markFailed(UUID id, String errorMessage);
}
