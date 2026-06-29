package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.parse.ParsedProductSheet;

/** Nguồn data master sản phẩm từ Oracle read-only (thay cho file CSV export thủ công). */
public interface OracleProductSource {

  /**
   * Query toàn bộ dòng master theo shortcode + tag (xưởng), trả về cùng cấu trúc {@link
   * ParsedProductSheet} như khi parse CSV → dùng chung luồng đối chiếu. Dòng thiếu variant_id/sku
   * bị bỏ qua (đếm vào skipped).
   *
   * @throws com.leadsgen.accounting.product.exception.OracleNotConfiguredException nếu chưa cấu
   *     hình
   * @throws com.leadsgen.accounting.product.exception.OracleQueryException nếu query lỗi
   */
  ParsedProductSheet query(String shortcode, String tag);
}
