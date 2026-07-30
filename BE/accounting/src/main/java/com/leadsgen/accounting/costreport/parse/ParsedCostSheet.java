package com.leadsgen.accounting.costreport.parse;

import java.util.List;

/**
 * Kết quả parse file giá vốn.
 *
 * @param rows dòng hợp lệ — GIỮ mọi dòng bất kể ai trả phí ship; việc loại phí ship thể hiện qua
 *     {@code ParsedCostRow.countShippingFee}, KHÔNG loại bỏ cả dòng
 * @param skipped số dòng bỏ qua vì LỖI dữ liệu (thiếu order_id/sku)
 * @param skipReasons lý do bỏ qua, tối đa 50 dòng đầu
 * @param shipExcluded số dòng KHÔNG tính phí ship (partner không trả ship) — thống kê để báo lại,
 *     KHÔNG phải lỗi nên tách riêng khỏi {@code skipped}
 */
public record ParsedCostSheet(
    List<ParsedCostRow> rows, int skipped, List<String> skipReasons, int shipExcluded) {}
