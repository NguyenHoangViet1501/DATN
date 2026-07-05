package com.leadsgen.accounting.seller.dto;

import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Kết quả xem trước query Oracle tier seller (đồng bộ). {@code total} = số dòng hợp lệ; {@code rows}
 * cắt tối đa {@code cap} dòng để payload nhẹ ({@code truncated}=true nếu bị cắt). JSON key →
 * snake_case.
 */
public record SellerTierPreviewResponse(
    int total, int skipped, boolean truncated, List<Row> rows) {

  /** 1 dòng tier để hiển thị xem trước. */
  public record Row(
      String sellerId,
      String sellerName,
      String sellerEmail,
      Integer tier,
      LocalDateTime effectiveFrom,
      LocalDateTime effectiveTo) {}

  public static SellerTierPreviewResponse from(ParsedSellerSheet sheet, int cap) {
    List<SellerTierRow> all = sheet.rows();
    List<Row> rows =
        all.stream()
            .limit(cap)
            .map(
                r ->
                    new Row(
                        r.sellerId(),
                        r.sellerName(),
                        r.sellerEmail(),
                        r.tier(),
                        r.effectiveFrom(),
                        r.effectiveTo()))
            .toList();
    return new SellerTierPreviewResponse(all.size(), sheet.skipped(), all.size() > cap, rows);
  }
}
