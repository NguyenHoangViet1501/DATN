package com.leadsgen.accounting.seller.dto;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import java.time.LocalDateTime;

/**
 * 1 kỳ tier của seller cho trang quản lý — trả ĐỦ dữ liệu DB TRỪ created_at/updated_at/version (chỉ
 * dùng nội bộ). {@code tier} nguyên bản 0–6.
 */
public record SellerTierResponse(
    Long id,
    String sellerId,
    String sellerName,
    String sellerEmail,
    Integer tier,
    LocalDateTime effectiveFrom,
    LocalDateTime effectiveTo) {

  public static SellerTierResponse from(SellerTierHistory s) {
    return new SellerTierResponse(
        s.getId(),
        s.getSellerId(),
        s.getSellerName(),
        s.getSellerEmail(),
        s.getTier(),
        s.getEffectiveFrom(),
        s.getEffectiveTo());
  }
}
