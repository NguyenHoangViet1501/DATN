package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Các tiêu chí lọc báo cáo Check detail (phân trang server-side). Gom nhóm để tránh danh sách param
 * quá dài trong method.
 */
public record CheckDetailFilter(
    LocalDate from,
    LocalDate to,
    String search,
    List<String> sellerIds,
    List<String> notes,
    List<String> sups,
    List<LocalDate> paymentDates,
    List<BigDecimal> buyerPaidSelfs,
    List<BigDecimal> buyerPaidActuals,
    List<BigDecimal> cls,
    List<BigDecimal> totalSelfWithFees,
    List<BigDecimal> buyerPaidCmss,
    List<BigDecimal> diffSelfCmss,
    List<BigDecimal> scanlabels,
    List<BigDecimal> discounts,
    List<BigDecimal> sellerPaidReports) {}
