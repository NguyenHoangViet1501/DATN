package com.leadsgen.accounting.pricing.dto;

import jakarta.validation.constraints.Size;

/**
 * Tham số cập nhật giá tier 6 từ Oracle. Cả hai đều TÙY CHỌN: để trống hết = lấy toàn bộ bảng giá
 * tier 6 (hơn 20k dòng); chọn tag xưởng để thu hẹp phạm vi.
 */
public record Tier6OracleUpdateRequest(
    @Size(max = 64) String shortcode, @Size(max = 64) String tag) {}
