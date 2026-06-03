package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import java.io.InputStream;

/** Import file "Giá bán" → gán giá (tier/side_fee/addon/shipping) cho từng product_variant. */
public interface PriceImportService {

  /**
   * @param input nội dung file CSV (UTF-8).
   * @param sourceFile tên file nguồn — dùng để suy location (tag cột Location + tên trong file) và
   *     lưu audit.
   */
  ImportSummaryResponse importPriceSheet(InputStream input, String sourceFile);
}
