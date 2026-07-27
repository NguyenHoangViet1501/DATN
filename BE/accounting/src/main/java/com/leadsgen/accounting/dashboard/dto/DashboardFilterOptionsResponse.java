package com.leadsgen.accounting.dashboard.dto;

import java.util.List;

/**
 * Giá trị đổ vào 2 dropdown lọc của Dashboard, lấy từ ĐÚNG dữ liệu có thật trong kỳ đang xem (cùng
 * khoảng ngày với /analytics) — tránh cho người dùng chọn seller/xưởng không có đơn nào.
 *
 * @param sellers seller có đơn trong kỳ, sắp theo email rồi id
 * @param factoryPartners tên xưởng ĐÃ gộp theo tag (sup), sắp A→Z
 */
public record DashboardFilterOptionsResponse(
    List<DashboardSellerOptionResponse> sellers, List<String> factoryPartners) {

  /** 1 lựa chọn seller; {@code sellerEmail} null khi seller chưa có trong seller_tier_history. */
  public record DashboardSellerOptionResponse(String sellerId, String sellerEmail) {}
}
