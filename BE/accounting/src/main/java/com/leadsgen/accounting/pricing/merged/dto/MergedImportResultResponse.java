package com.leadsgen.accounting.pricing.merged.dto;

import java.time.LocalDate;

/**
 * Kết quả import file "giá đầy đủ" (MERGED) — trả ngay (đồng bộ). {@code variantsCreated} = SKU
 * chưa có được tạo mới; {@code variantsPriced} = variant được ghi/cập nhật giá; {@code
 * variantsSkippedOlder} = SKU đã có giá với date_version MỚI HƠN nên bỏ qua; {@code rowsSkipped} =
 * dòng thiếu SKU.
 */
public record MergedImportResultResponse(
    String sourceFile,
    LocalDate dateVersion,
    int rowsTotal,
    int variantsPriced,
    int variantsCreated,
    int variantsSkippedOlder,
    int rowsSkipped) {}
