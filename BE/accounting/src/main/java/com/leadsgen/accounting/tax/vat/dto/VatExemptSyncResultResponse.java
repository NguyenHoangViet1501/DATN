package com.leadsgen.accounting.tax.vat.dto;

/**
 * Kết quả đồng bộ seller miễn VAT từ Oracle (đồng bộ). {@code total} = số dòng Oracle trả về hợp lệ;
 * {@code inserted}/{@code updated} = thêm mới / cập nhật thành approved; {@code deleted} = seller cũ
 * approved không còn trong Oracle → chuyển state 'deleted'. Wire key → snake_case.
 */
public record VatExemptSyncResultResponse(int total, int inserted, int updated, int deleted) {}
