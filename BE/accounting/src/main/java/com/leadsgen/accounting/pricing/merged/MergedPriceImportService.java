package com.leadsgen.accounting.pricing.merged;

import com.leadsgen.accounting.pricing.merged.dto.MergedImportResultResponse;
import java.time.LocalDate;

/** Import file "giá đầy đủ" (MERGED): ghi giá đã gộp theo SKU với price_source=MERGED. */
public interface MergedPriceImportService {

  /**
   * Parse + ghi giá MERGED. Đồng bộ — trả thống kê ngay. {@code dateVersion} = ngày hiệu lực của
   * file (người import nhập): SKU đã có giá MERGED với date_version mới hơn → KHÔNG ghi đè.
   */
  MergedImportResultResponse importMergedPriceSheet(
      byte[] content, String sourceFile, LocalDate dateVersion);
}
