package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import java.io.InputStream;
import java.util.UUID;

/** Import file "Giá bán" → gán giá (tier/side_fee/addon/shipping) cho từng product_variant. */
public interface PriceImportService {

  /**
   * @param input nội dung file CSV (UTF-8).
   * @param sourceFile tên file nguồn — dùng để suy location (tag cột Location + tên trong file) và
   *     lưu audit.
   * @param source FACTORY (giá xưởng) hoặc PROMOTION (file CTKM) — ghi vào price_source.
   * @param jobId id job import (= price_import_jobs.id) → lưu vào batch_id mọi bản giá ghi trong
   *     lần này, để soft-delete theo lô và truy ngược phiên bản giá đã dùng khi đối soát.
   * @param window cửa sổ hiệu lực giá XƯỞNG (apply_from bắt buộc, apply_to tùy chọn) — nhiều window
   *     cùng active/variant; null với KM (PROMOTION đọc cửa sổ từ note trong file như cũ).
   */
  ImportSummaryResponse importPriceSheet(
      InputStream input, String sourceFile, PriceSource source, UUID jobId, ImportWindow window);
}
