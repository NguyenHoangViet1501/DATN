package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import java.util.List;

/**
 * Kết quả xem trước query Oracle trước khi xác nhận cập nhật. {@code total} = tổng dòng hợp lệ
 * query được; {@code rows} = danh sách hiển thị (cắt còn tối đa {@code cap} dòng để tránh payload
 * to); {@code truncated} = true nếu đã cắt bớt. JSON key → snake_case.
 */
public record OracleProductPreviewResponse(
    int total, int skipped, boolean truncated, List<OracleProductRowResponse> rows) {

  public static OracleProductPreviewResponse from(ParsedProductSheet sheet, int cap) {
    List<OracleProductRowResponse> rows =
        sheet.rows().stream().limit(cap).map(OracleProductRowResponse::from).toList();
    return new OracleProductPreviewResponse(
        sheet.rows().size(), sheet.skipped(), sheet.rows().size() > cap, rows);
  }
}
