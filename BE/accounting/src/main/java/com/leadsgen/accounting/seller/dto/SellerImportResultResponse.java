package com.leadsgen.accounting.seller.dto;

/**
 * Kết quả import tier seller (đồng bộ, trả ngay cho client).
 *
 * @param rowsTotal tổng dòng đọc được trong file.
 * @param rowsSkipped dòng bỏ qua do thiếu ID/tier hoặc lỗi định dạng.
 * @param rowsUpdated số dòng cập nhật.
 * @param rowsInserted số dòng thêm mới.
 */
public record SellerImportResultResponse(
    int rowsTotal, int rowsSkipped, int rowsUpdated, int rowsInserted) {}
