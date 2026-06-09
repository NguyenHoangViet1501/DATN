package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Doanh thu của 1 lần import: gom seller_paid theo ngày payment_date + tổng chung. */
public record RevenueSummaryResponse(List<ByDay> byDay, BigDecimal grandTotal) {

  /** 1 ngày: số order + tổng seller_paid. */
  public record ByDay(LocalDate paymentDay, long orderCount, BigDecimal sellerPaidTotal) {}
}
