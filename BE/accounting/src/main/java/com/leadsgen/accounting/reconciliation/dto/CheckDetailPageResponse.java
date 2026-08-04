package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Trang kết quả Check detail (phân trang server-side). Giống pattern {@link OrderReconPageResponse}
 * nhưng cho báo cáo Check detail. Grand totals tính trên TOÀN BỘ dữ liệu khớp bộ lọc (không theo
 * trang) để hàng TỔNG luôn đúng — khớp hành vi cũ khi chưa phân trang.
 */
public record CheckDetailPageResponse(
    List<CheckDetailRow> items,
    int page,
    int size,
    long totalElements,
    int totalPages,
    /** Grand totals tính trên TOÀN BỘ orders khớp bộ lọc (không giới hạn theo trang). */
    GrandTotals grandTotals,
    List<String> allSellerIds,
    List<String> allNotes,
    List<String> allSups,
    List<java.time.LocalDate> allPaymentDates,
    List<java.math.BigDecimal> allBuyerPaidSelfs,
    List<java.math.BigDecimal> allBuyerPaidActuals,
    List<java.math.BigDecimal> allCls,
    List<java.math.BigDecimal> allTotalSelfWithFees,
    List<java.math.BigDecimal> allBuyerPaidCmss,
    List<java.math.BigDecimal> allDiffSelfCmss,
    List<java.math.BigDecimal> allScanlabels,
    List<java.math.BigDecimal> allDiscounts,
    List<java.math.BigDecimal> allSellerPaidReports) {

  /**
   * Tổng các cột tiền trên toàn bộ orders (không theo trang) — FE hiện ở hàng TỔNG vàng đầu bảng.
   */
  public record GrandTotals(
      BigDecimal buyerPaidSelf,
      BigDecimal buyerPaidActual,
      BigDecimal cl,
      BigDecimal totalSelfWithFee,
      BigDecimal buyerPaidCms,
      BigDecimal diffSelfCms,
      BigDecimal scanlabel,
      BigDecimal discount,
      BigDecimal sellerPaidReport) {}
}
