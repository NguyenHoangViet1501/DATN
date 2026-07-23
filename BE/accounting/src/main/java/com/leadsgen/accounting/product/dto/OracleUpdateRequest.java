package com.leadsgen.accounting.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Tham số "Tự động cập nhật" từ Oracle: tag xưởng (BẮT BUỘC, chọn dropdown) + shortcode (TÙY CHỌN,
 * nhập tay). Chỉ tag → cập nhật toàn bộ sản phẩm của tag; kèm shortcode → lọc thêm theo shortcode.
 */
public record OracleUpdateRequest(
    @Size(max = 100) String shortcode, @NotBlank @Size(max = 100) String tag) {}
