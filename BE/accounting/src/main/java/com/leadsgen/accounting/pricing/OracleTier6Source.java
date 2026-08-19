package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.dto.OracleTier6Row;
import java.util.List;

/** Query bảng giá tier 6 trực tiếp từ Oracle read-only (thay thao tác export CSV thủ công). */
public interface OracleTier6Source {

  /**
   * @param shortcode lọc theo shortcode sản phẩm; null/rỗng = không lọc.
   * @param tag lọc theo tag xưởng (S_TAG của partner); null/rỗng = tất cả xưởng.
   * @return danh sách dòng giá tier 6 theo thứ tự Oracle trả về (có thể trùng SKU).
   */
  List<OracleTier6Row> query(String shortcode, String tag);
}
