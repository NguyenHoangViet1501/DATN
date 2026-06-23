package com.leadsgen.accounting.product.parse;

import java.util.List;

/**
 * Kết quả parse file "Update sản phẩm": {@code rows} = dòng hợp lệ; {@code skipped} = số dòng bỏ
 * qua (thiếu variant_id/sku); {@code skipReasons} = vài lý do đầu (cắt bớt) để hiển thị trong job.
 */
public record ParsedProductSheet(
    List<ParsedProductRow> rows, int skipped, List<String> skipReasons) {}
