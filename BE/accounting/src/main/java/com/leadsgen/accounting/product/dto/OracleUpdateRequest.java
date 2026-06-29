package com.leadsgen.accounting.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Tham số "Tự động cập nhật" từ Oracle: shortcode (nhập tay) + tag xưởng (chọn dropdown). Hiện bắt
 * buộc cả hai (khớp query tay); sau có thể nới lỏng chỉ 1 trong 2.
 */
public record OracleUpdateRequest(
    @NotBlank @Size(max = 100) String shortcode, @NotBlank @Size(max = 100) String tag) {}
