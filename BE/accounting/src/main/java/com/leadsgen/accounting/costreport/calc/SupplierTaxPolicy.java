package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Thuế của giá vốn — SOI GƯƠNG đúng luật thuế của đối soát doanh thu ({@code
 * RevenueReconciliationServiceImpl}), chỉ khác đầu vào: base và ship lấy của GIÁ VỐN (bảng giá trả
 * sup) thay vì giá bán.
 *
 * <p>Ba mốc công thức, đúng như doanh thu:
 *
 * <ul>
 *   <li><b>Trước 1/7/2026</b> (hoặc thiếu payment_date): {@code rate × (base + ship)}, không gate
 *       EU/IOSS/UK, không cộng thuế nhập khẩu vào base.
 *   <li><b>1/7 → trước 10/7</b>: gate theo vùng — EU (xưởng EU: VAT, xưởng ngoài EU: IOSS) · UK:
 *       VAT; base thuế = {@code base + ship}.
 *   <li><b>Từ 10/7</b>: như trên nhưng base thuế CÓ cộng thuế nhập khẩu; UK chỉ tính khi xưởng ở
 *       UK.
 * </ul>
 *
 * <p>Khác doanh thu ở 2 điểm, đều do bản chất giá vốn:
 *
 * <ol>
 *   <li><b>KHÔNG trừ discount</b> — discount là khoản giảm cho người mua, không liên quan tiền trả
 *       xưởng.
 *   <li><b>KHÔNG phụ thuộc cờ thuế của report</b> ({@code reportHasTax}): giá vốn là tiền phải trả
 *       xưởng nên thuế cứ theo ĐÚNG QUY TẮC (vùng đích + mốc ngày + miễn VAT) mà tính, report ghi
 *       cột tax bằng 0 cũng vẫn tính. Trước đây bám theo cờ này nên đơn UK mà report để tax 0 thì
 *       giá vốn ra thuế 0 — sai bản chất. Doanh thu VẪN dùng cờ đó (đối chiếu với số report), nên
 *       hai bên có thể lệch ở đúng các dòng report bỏ trống thuế.
 * </ol>
 *
 * <p>Tổng thuế dòng = VAT/IOSS + thuế nhập khẩu (từ 10/7 khoản nhập khẩu vừa nằm trong base VAT vừa
 * cộng thêm — đúng như doanh thu đang chạy).
 */
public final class SupplierTaxPolicy {

  /** Công thức mới (cộng thuế nhập khẩu vào base VAT) áp từ mốc này. */
  private static final LocalDateTime NEW_TAX_FROM = LocalDateTime.of(2026, 7, 10, 0, 0, 0);

  /** Từ mốc này mới gate theo vùng EU/IOSS/UK; trước đó là công thức legacy. */
  private static final LocalDateTime TAX_WINDOW_START = LocalDateTime.of(2026, 7, 1, 0, 0, 0);

  private SupplierTaxPolicy() {}

  public static SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo order, SupplierTaxLineInfo line, BigDecimal base, BigDecimal ship) {
    BigDecimal surcharge = line.surcharge();
    BigDecimal vat = vatOf(order, line, base, ship, surcharge);
    return new SupplierTaxAmount(vat, surcharge, vat.add(surcharge));
  }

  private static BigDecimal vatOf(
      SupplierTaxOrderInfo order,
      SupplierTaxLineInfo line,
      BigDecimal base,
      BigDecimal ship,
      BigDecimal surcharge) {
    if (order.rate() == null) {
      return BigDecimal.ZERO;
    }
    LocalDateTime paymentAt = line.paymentDate();
    boolean fromNewTax = paymentAt != null && !paymentAt.isBefore(NEW_TAX_FROM);
    boolean inWindow =
        paymentAt != null
            && !paymentAt.isBefore(TAX_WINDOW_START)
            && paymentAt.isBefore(NEW_TAX_FROM);
    if (!fromNewTax && !inWindow) {
      // Legacy: không gate vùng, không cộng thuế nhập khẩu vào base.
      return scale2(order.rate().multiply(base.add(ship)));
    }
    BigDecimal taxBase = fromNewTax ? base.add(ship).add(surcharge) : base.add(ship);
    if (order.shipToEu()) {
      return euVat(order, line, taxBase);
    }
    if (order.shipToUk()) {
      // Từ 10/7: chỉ xưởng UK mới thu VAT UK (xưởng ngoài UK ship vào UK không có VAT, cũng không
      // rơi vào nhánh IOSS như EU). Cửa sổ 1/7→10/7 giữ hành vi cũ: chỉ xét đơn ship đến UK.
      boolean workshopOk = !fromNewTax || line.workshopInUk();
      return !order.sellerVatExempt() && workshopOk
          ? scale2(order.rate().multiply(taxBase))
          : BigDecimal.ZERO;
    }
    return BigDecimal.ZERO;
  }

  /** EU: xưởng trong EU → VAT (trừ seller miễn VAT); xưởng ngoài EU → IOSS (trừ đơn có số IOSS). */
  private static BigDecimal euVat(
      SupplierTaxOrderInfo order, SupplierTaxLineInfo line, BigDecimal taxBase) {
    boolean charge = line.workshopInEu() ? !order.sellerVatExempt() : !line.iossExempt();
    return charge ? scale2(order.rate().multiply(taxBase)) : BigDecimal.ZERO;
  }

  private static BigDecimal scale2(BigDecimal v) {
    return v.setScale(2, RoundingMode.HALF_UP);
  }
}
