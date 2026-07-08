package com.leadsgen.accounting.tax.vat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Thêm seller miễn VAT thủ công. Chỉ bắt buộc {@code userId} (S_USER_ID); các field còn lại tuỳ
 * chọn. Không trùng user_id đang ở trạng thái 'approved' (kiểm tra ở service). Wire snake_case.
 */
public record CreateVatExemptSellerRequest(
    @NotBlank @Size(max = 32) String userId,
    @Size(max = 32) String vatNumber,
    @Size(max = 2) String countryCode,
    @Size(max = 255) String company) {}
