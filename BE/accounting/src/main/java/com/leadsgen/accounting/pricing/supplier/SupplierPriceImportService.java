package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import java.io.InputStream;
import java.util.UUID;

/**
 * Import file "Bảng giá Dev Vận hành" (giá TRẢ SUP) → gán giá blank / mặt in / dịch vụ thêm / ship
 * cho từng product_variant, theo 1 cửa sổ hiệu lực.
 */
public interface SupplierPriceImportService {

  /**
   * @param input nội dung file CSV (UTF-8).
   * @param sourceFile tên file nguồn — dùng để suy location (tag cột Location + tên trong file) và
   *     lưu audit.
   * @param jobId id job import (= supplier_price_import_jobs.id) → ghi vào batch_id mọi dòng giá
   *     của lần này để thu hồi theo lô và truy ngược phiên bản đã dùng.
   * @param window cửa sổ hiệu lực (apply_from bắt buộc, apply_to tuỳ chọn) — áp cho toàn bộ file;
   *     nhiều window cùng active trên 1 variant.
   */
  ImportSummaryResponse importSupplierSheet(
      InputStream input, String sourceFile, UUID jobId, ImportWindow window);
}
