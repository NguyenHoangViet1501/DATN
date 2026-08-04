package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import java.util.List;

/** Nguồn data master sản phẩm từ Oracle read-only (thay cho file CSV export thủ công). */
public interface OracleProductSource {

  /**
   * Query dòng master theo tag (xưởng) BẮT BUỘC + shortcode TÙY CHỌN (blank/null → lấy toàn bộ sản
   * phẩm của tag), trả về cùng cấu trúc {@link ParsedProductSheet} như khi parse CSV → dùng chung
   * luồng đối chiếu. Dòng thiếu variant_id/sku bị bỏ qua (đếm vào skipped).
   *
   * @throws com.leadsgen.accounting.product.exception.OracleNotConfiguredException nếu chưa cấu
   *     hình
   * @throws com.leadsgen.accounting.product.exception.OracleQueryException nếu query lỗi
   */
  ParsedProductSheet query(String shortcode, String tag);

  /** Danh sách tag (xưởng) distinct từ Oracle (tb_partner.s_tag) — nguồn cho dropdown chọn xưởng. */
  List<String> queryTags();
}
