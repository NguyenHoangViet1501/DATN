package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;

/**
 * Dữ kiện thuế THEO ĐƠN (mọi dòng cùng nước nhận, cùng seller) — lấy giống hệt đối soát doanh thu.
 *
 * @param rate thuế suất của nước nhận (EU/UK); null = nước không có thuế suất → VAT = 0
 * @param shipToEu đơn ship vào EU (không tính GB)
 * @param shipToUk đơn ship vào UK
 * @param sellerVatExempt seller nằm trong danh sách miễn VAT đã duyệt
 * @param destIso2 mã ISO2 nước nhận — cho xưởng chỉ thu thuế ở MỘT SỐ nước (Rocky: chỉ Ba Lan).
 *     null = không xác định được nước (dòng thiếu địa chỉ) → coi như không khớp nước nào.
 */
public record SupplierTaxOrderInfo(
    BigDecimal rate, boolean shipToEu, boolean shipToUk, boolean sellerVatExempt, String destIso2) {

  /** Dạng cũ (chưa cần biết nước nhận) — giữ để không phải sửa mọi chỗ đang dùng. */
  public SupplierTaxOrderInfo(
      BigDecimal rate, boolean shipToEu, boolean shipToUk, boolean sellerVatExempt) {
    this(rate, shipToEu, shipToUk, sellerVatExempt, null);
  }

  public static SupplierTaxOrderInfo noTax() {
    return new SupplierTaxOrderInfo(null, false, false, false, null);
  }

  /** Đơn có ship vào đúng nước này? So theo ISO2 nên không phụ thuộc cách report ghi tên nước. */
  public boolean shipTo(String iso2) {
    return iso2 != null && iso2.equalsIgnoreCase(destIso2);
  }
}
