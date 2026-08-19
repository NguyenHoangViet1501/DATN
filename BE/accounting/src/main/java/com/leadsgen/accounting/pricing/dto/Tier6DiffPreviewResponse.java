package com.leadsgen.accounting.pricing.dto;

import com.leadsgen.accounting.pricing.calc.Tier6Diff;
import java.util.List;

/**
 * Kết quả xem trước cập nhật giá tier 6 từ Oracle.
 *
 * <p>Oracle trả về hơn 20k dòng nhưng gần hết là "giữ nguyên" — nên response chỉ mang SỐ ĐẾM đầy đủ
 * của 4 nhóm cộng với CHI TIẾT của 3 nhóm đáng xem (đổi giá / thêm mới / SKU không khớp). Nhóm giữ
 * nguyên không bao giờ được liệt kê. {@code truncated} = true khi cả 3 nhóm đáng xem vẫn vượt
 * {@code cap} dòng và đã bị cắt bớt (job cập nhật vẫn xử lý ĐỦ, không bị cắt).
 */
public record Tier6DiffPreviewResponse(
    int rowsTotal,
    int skusTotal,
    int rowsSkipped,
    int changed,
    int added,
    int unchanged,
    int skuNotFound,
    boolean truncated,
    List<Tier6DiffRowResponse> rows) {

  public static Tier6DiffPreviewResponse from(Tier6Diff diff, int cap) {
    List<Tier6DiffRowResponse> rows =
        diff.rows().stream().limit(cap).map(Tier6DiffRowResponse::from).toList();
    return new Tier6DiffPreviewResponse(
        diff.rowsTotal(),
        diff.skusTotal(),
        diff.rowsSkipped(),
        diff.changed(),
        diff.added(),
        diff.unchanged(),
        diff.skuNotFound(),
        diff.rows().size() > cap,
        rows);
  }
}
