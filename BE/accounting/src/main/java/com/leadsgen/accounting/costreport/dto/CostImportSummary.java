package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/**
 * Kết quả import giá vốn (nội bộ, importer → job).
 *
 * @param rowsSkipped số dòng bỏ qua vì LỖI dữ liệu (thiếu order_id/sku)
 * @param rowsShipExcluded số dòng VẪN LƯU nhưng KHÔNG tính phí ship vào đối soát (partner không trả
 *     phí ship) — không phải lỗi, tách riêng khỏi {@code rowsSkipped} để hiện đúng bản chất
 */
public record CostImportSummary(
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    int rowsShipExcluded,
    List<String> skipReasons) {}
