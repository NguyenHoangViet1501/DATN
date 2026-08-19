package com.leadsgen.accounting.pricing.calc;

import java.util.List;

/**
 * Kết quả đối chiếu bảng giá tier 6 Oracle với giá đang lưu.
 *
 * @param rowsTotal tổng dòng Oracle trả về (kể cả trùng SKU).
 * @param skusTotal số SKU phân biệt sau khi gom trùng.
 * @param rowsSkipped dòng Oracle bỏ qua vì thiếu SKU hoặc không có giá tier 6.
 * @param changed số variant sẽ đổi giá.
 * @param added số variant sẽ được tạo giá tier 6 mới.
 * @param unchanged số variant đã đúng giá — không hiển thị chi tiết, chỉ đếm.
 * @param skuNotFound số SKU không khớp variant nào.
 * @param rows chi tiết các dòng CHANGED / ADDED / SKU_NOT_FOUND (không gồm UNCHANGED).
 */
public record Tier6Diff(
    int rowsTotal,
    int skusTotal,
    int rowsSkipped,
    int changed,
    int added,
    int unchanged,
    int skuNotFound,
    List<Tier6DiffRow> rows) {}
