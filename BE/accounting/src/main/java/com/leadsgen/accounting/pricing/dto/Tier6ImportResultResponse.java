package com.leadsgen.accounting.pricing.dto;

/**
 * Kết quả import giá tier 6 (đồng bộ, trả ngay cho client).
 *
 * @param rowsTotal tổng dòng đọc được trong file.
 * @param rowsSkipped dòng bỏ qua do thiếu SKU hoặc giá không hợp lệ.
 * @param variantsPriced số variant đã gán giá tier 6 (upsert thành công).
 * @param skuNotFound số SKU không khớp variant nào trong hệ thống.
 */
public record Tier6ImportResultResponse(
    int rowsTotal, int rowsSkipped, int variantsPriced, int skuNotFound) {}
