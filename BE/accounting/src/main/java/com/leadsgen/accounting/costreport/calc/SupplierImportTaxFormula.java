package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Thuế nhập khẩu PER-LINE — mirror đúng cách đối soát doanh thu đang tính (chỉ khác là dùng cho vế
 * giá vốn): chỉ áp cho đơn có payment_date từ 1/7/2026, dòng mà report ghi CÓ thuế, và variant có
 * cấu hình thuế cho vùng đích. {@code calc_type = quantity} → rate × qty mỗi dòng; còn lại thu 1
 * LẦN mỗi package (gắn vào dòng thoả điều kiện đầu tiên) để tổng theo package vẫn đúng.
 */
public final class SupplierImportTaxFormula {

  private static final LocalDate IMPORT_TAX_FROM = LocalDate.of(2026, 7, 1);
  private static final String CALC_TYPE_QUANTITY = "quantity";

  private SupplierImportTaxFormula() {}

  /**
   * @param applies đơn ship đến vùng có thuế nhập khẩu (EU hoặc US)
   * @return lineKey → tiền thuế nhập khẩu; dòng không có mặt = 0
   */
  public static Map<String, BigDecimal> perLine(
      List<SupplierCostLine> lines,
      SupplierImportTaxLookup rates,
      boolean shipToEu,
      boolean applies) {
    if (!applies) {
      return Map.of();
    }
    Map<String, BigDecimal> out = new HashMap<>();
    Set<String> chargedPackages = new HashSet<>();
    for (SupplierCostLine line : lines) {
      LocalDateTime paidAt = line.tax().paymentDate();
      if (line.variantId() == null
          || paidAt == null
          || paidAt.toLocalDate().isBefore(IMPORT_TAX_FROM)
          || !line.tax().reportHasTax()) {
        continue;
      }
      SupplierImportTaxRate rate = rates.rateAt(line.variantId(), paidAt, shipToEu);
      if (rate == null || rate.rate() == null) {
        continue;
      }
      if (CALC_TYPE_QUANTITY.equalsIgnoreCase(rate.calcType())) {
        out.put(
            line.lineKey(),
            rate.rate()
                .multiply(BigDecimal.valueOf(line.safeQty()))
                .setScale(2, RoundingMode.HALF_UP));
      } else if (chargedPackages.add(line.packageId() == null ? "" : line.packageId())) {
        out.put(line.lineKey(), rate.rate());
      }
    }
    return out;
  }
}
