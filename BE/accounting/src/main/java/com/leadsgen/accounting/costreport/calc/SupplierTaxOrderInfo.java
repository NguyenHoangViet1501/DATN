package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;

/**
 * Dữ kiện thuế THEO ĐƠN (mọi dòng cùng nước nhận, cùng seller) — lấy giống hệt đối soát doanh thu.
 *
 * @param rate thuế suất của nước nhận (EU/UK); null = nước không có thuế suất → VAT = 0
 * @param shipToEu đơn ship vào EU (không tính GB)
 * @param shipToUk đơn ship vào UK
 * @param sellerVatExempt seller nằm trong danh sách miễn VAT đã duyệt
 */
public record SupplierTaxOrderInfo(
    BigDecimal rate, boolean shipToEu, boolean shipToUk, boolean sellerVatExempt) {

  public static SupplierTaxOrderInfo noTax() {
    return new SupplierTaxOrderInfo(null, false, false, false);
  }
}
