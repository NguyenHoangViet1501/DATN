package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dữ kiện thuế THEO DÒNG — đúng bộ mà đối soát doanh thu dùng, chỉ khác là base/ship sẽ lấy của giá
 * vốn.
 *
 * @param paymentDate mốc xác định công thức thuế đang áp (legacy &lt; 1/7 · cửa sổ 1/7–10/7 · mới
 *     từ 10/7)
 * @param workshopInEu xưởng sản xuất nằm trong EU (theo location của dòng/variant)
 * @param workshopInUk xưởng sản xuất nằm ở UK
 * @param iossExempt dòng có số IOSS trong report → nhánh IOSS không thu VAT
 * @param reportHasTax report ghi dòng này CÓ thuế — cùng cờ mà doanh thu dùng để bật/tắt VAT
 * @param importSurcharge thuế nhập khẩu của dòng (đã tính sẵn theo vùng đích + calc_type); 0 nếu
 *     không có
 * @param saleTaxRate thuế suất SALE TAX đọc từ cột {@code S_PARTNER_TAX_SNAPSHOT} của report (dạng
 *     phân số, vd 0.0854 cho bang NY); null = dòng không có sale tax
 */
public record SupplierTaxLineInfo(
    LocalDateTime paymentDate,
    boolean workshopInEu,
    boolean workshopInUk,
    boolean iossExempt,
    boolean reportHasTax,
    BigDecimal importSurcharge,
    BigDecimal saleTaxRate) {

  /** Dòng không có sale tax — giữ chữ ký cũ cho gọn ở những chỗ không dùng khoản này. */
  public SupplierTaxLineInfo(
      LocalDateTime paymentDate,
      boolean workshopInEu,
      boolean workshopInUk,
      boolean iossExempt,
      boolean reportHasTax,
      BigDecimal importSurcharge) {
    this(paymentDate, workshopInEu, workshopInUk, iossExempt, reportHasTax, importSurcharge, null);
  }

  public static SupplierTaxLineInfo none() {
    return new SupplierTaxLineInfo(null, false, false, false, false, BigDecimal.ZERO);
  }

  public BigDecimal surcharge() {
    return importSurcharge == null ? BigDecimal.ZERO : importSurcharge;
  }
}
