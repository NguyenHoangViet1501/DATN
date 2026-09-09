package com.leadsgen.accounting.costreport.suppliercost.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Yêu cầu đối soát lại một nhóm package theo một đợt bảng giá.
 *
 * @param packageIds các package đã tích ở bảng (phải cùng một xưởng)
 * @param applyFrom {@code apply_from} của đợt giá được chọn — khoá đợt, lấy từ danh sách {@code GET
 *     /{jobId}/price-windows}
 */
public record SupplierCostWindowRecalcRequest(
    @NotEmpty List<String> packageIds, @NotNull LocalDateTime applyFrom) {}
