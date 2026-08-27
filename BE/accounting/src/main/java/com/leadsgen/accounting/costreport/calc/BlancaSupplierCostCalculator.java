package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng BLANCA (Beeful) — tag bảng giá {@code Blanca}. Base tính đúng công thức chuẩn
 * ({@link StandardSupplierCostCalculator}): {@code (blank + phí in các mặt) × qty}.
 *
 * <ul>
 *   <li><b>Ship của sản phẩm thường</b> = giá bảng giá theo method × zone, thu 1 lần / shipment —
 *       nguyên nhánh chuẩn, không khai giá thì 0.
 *   <li><b>Ship của SKU order-with-label</b> = GIÁ LABEL của bảng giá, cộng vào cột SHIP chứ không
 *       vào cột label — xem {@link #calculate}.
 *   <li><b>Cột label luôn 0</b> ({@link #labelByLine}) và <b>cột tax luôn 0</b> ({@link #taxOf}):
 *       nghiệp vụ chưa chốt 2 khoản này cho xưởng.
 * </ul>
 */
@Component
public class BlancaSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Beeful". */
  public static final String TAG = "Blanca";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Chạy công thức chuẩn rồi cộng GIÁ LABEL của SKU order-with-label vào cột SHIP — xưởng thu khoản
   * đó như tiền ship, nên không để ở cột label ({@link #labelByLine} trả rỗng để công thức chuẩn
   * không tính khoản này lần thứ hai).
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * đó, và thu 1 lần / PACKAGE — cùng cách mà Swift POD / Gearment / Helia / Breva đang dùng, vì
   * report của các xưởng này không bật cờ addon nên dựa vào cờ thì khoản đó luôn 0.
   *
   * <p>Khoản này CỘNG THÊM vào giá ship tra được của bảng giá (không thay thế). Thực tế SKU
   * order-with-label không có giá ship riêng nên cột ship ra đúng giá label; nếu về sau xưởng khai
   * cả hai cho cùng một SKU thì phải soi hoá đơn xem có thu cả hai hay không.
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    Map<String, BigDecimal> labelToShip = labelPriceByPackage(orderLines, prices);
    if (labelToShip.isEmpty()) {
      return rows;
    }
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    for (SupplierCostLineResult row : rows) {
      out.add(row.plus(BigDecimal.ZERO, labelToShip.getOrDefault(row.lineKey(), BigDecimal.ZERO)));
    }
    return out;
  }

  /**
   * Cột label của Blanca LUÔN 0: giá label của xưởng này được xếp sang cột SHIP ({@link
   * #calculate}), và nghiệp vụ chưa chốt khoản label riêng nào khác.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return Map.of();
  }

  /**
   * CHƯA tính thuế cho xưởng này — nghiệp vụ chưa chốt nên cột tax để 0 thay vì áp luật thuế của
   * đối soát doanh thu (Beeful ở EU/UK nên nhánh VAT sẽ ra số thật, chốt sai còn tệ hơn để trống).
   *
   * <p>Khi có luật thuế thì XOÁ override này để dùng lại {@link SupplierTaxPolicy} của công thức
   * chuẩn, hoặc viết luật riêng ở đây.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }
}
