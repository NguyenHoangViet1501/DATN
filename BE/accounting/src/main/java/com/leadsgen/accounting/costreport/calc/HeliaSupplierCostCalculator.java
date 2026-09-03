package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng HELIA (US Print Factory) — tag bảng giá {@code Helia} (2 location: "US Print
 * Factory" và "US Print Factory TTS"). Base tính đúng công thức chuẩn ({@link
 * StandardSupplierCostCalculator}); 3 chỗ lệch khuôn, đều là LUẬT THU của xưởng:
 *
 * <ul>
 *   <li><b>Label</b> = ĐÚNG giá bảng giá của SKU order-with-label, thu 1 lần / package, KHÔNG phụ
 *       phí mỗi item (khác Swift POD) — xem {@link #labelByLine}.
 *   <li><b>Phí nhãn 0.50 cho đơn US</b>: package KHÔNG có giá label trong bảng giá mà ship trong US
 *       bằng STANDARD / EXPRESS thì thu {@code 0.50 / package}, KHÔNG phụ thuộc bang và KHÔNG phụ
 *       thuộc việc bảng giá có giá ship hay không. Package đã có giá label của SKU order-with-label
 *       thì lấy ĐÚNG giá đó, KHÔNG cộng thêm 0.50 — xem {@link SupplierUsPackageFee}.
 *   <li><b>Thuế nhập khẩu vào cột SHIP</b>: xưởng thu khoản 3.5 / package như tiền ship chứ không
 *       phải tiền thuế — xem {@link #calculate}. Ngoài khoản này xưởng KHÔNG thu thuế nào (không
 *       VAT/IOSS) nên cột tax luôn 0 — xem {@link #taxOf}.
 * </ul>
 *
 * <p><b>Ship</b> giữ nguyên nhánh chuẩn: tra được giá theo method × zone thì dùng, không có thì 0 —
 * ship STANDARD trong US bảng giá không khai nên ra 0, đúng như xưởng tính.
 */
@Component
public class HeliaSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "US Print Factory". */
  public static final String TAG = "Helia";

  /**
   * Phí nhãn vận chuyển của đơn ship trong US: 0.50 / package. Bảng giá không có cột này nên phải
   * code cứng — đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal US_SHIP_LABEL_FEE = new BigDecimal("0.50");

  /** Method ship trong US bị thu phí nhãn 0.50 (ECONOMY / PRIORITY_EXPRESS thì KHÔNG). */
  private static final Set<ShippingMethod> US_LABEL_FEE_METHODS =
      Set.of(ShippingMethod.STANDARD, ShippingMethod.EXPRESS);

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Chạy công thức chuẩn rồi CHUYỂN thuế nhập khẩu sang cột ship: xưởng thu khoản 3.5 / package như
   * tiền ship, cột tax của xưởng này luôn 0 ({@link #taxOf}).
   *
   * <p>Khoản thuế nhập khẩu do {@link SupplierImportTaxFormula} chốt ở tầng điều phối (đã thu 1 lần
   * mỗi package, gắn vào đúng 1 dòng của package) nên ở đây chỉ đọc ra và cộng vào ship — KHÔNG tự
   * phân bổ lại, để giá vốn và đối soát doanh thu dùng chung một cách tính.
   *
   * <p>Dòng không tra được giá ({@code priced=false}) giữ nguyên mọi khoản = 0: package thiếu giá
   * thì caller xử lý cả package, không nhét riêng tiền ship vào đó.
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    Map<String, BigDecimal> importTax = importTaxByLine(orderLines);
    if (importTax.isEmpty()) {
      return rows;
    }
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    for (SupplierCostLineResult row : rows) {
      out.add(row.plus(BigDecimal.ZERO, importTax.getOrDefault(row.lineKey(), BigDecimal.ZERO)));
    }
    return out;
  }

  /** Thuế nhập khẩu đã gắn vào dòng ở tầng điều phối; dòng không có khoản này thì không có mặt. */
  private static Map<String, BigDecimal> importTaxByLine(List<SupplierCostLine> lines) {
    Map<String, BigDecimal> out = new HashMap<>();
    for (SupplierCostLine line : lines) {
      BigDecimal surcharge = line.tax().surcharge();
      if (surcharge.signum() != 0) {
        out.put(line.lineKey(), surcharge);
      }
    }
    return out;
  }

  /**
   * Helia KHÔNG thu thuế → cột tax luôn 0, bỏ toàn bộ luật thuế của công thức chuẩn: cả VAT/IOSS
   * ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu (khoản này chuyển sang cột ship ở {@link
   * #calculate}).
   *
   * <p>Không chặn ở tầng điều phối vì thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có dòng ở
   * xưởng khác — chặn ở đây thì chỉ dòng của Helia đổi cột, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label của Helia = <b>ĐÚNG giá label của SKU order-with-label (1 lần / package)</b>, hoặc
   * <b>0.50 / package</b> nếu package không có giá label mà đơn ship trong US. Hai khoản KHÔNG cộng
   * dồn: package có SKU order-with-label thì trả đúng giá bảng giá, không thu thêm gì.
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * đó — KHÔNG dùng cờ addon của report, giống Swift POD / Gearment: report của các xưởng này không
   * bật cờ đó nên dựa vào cờ thì cột label luôn 0 trong khi xưởng có tính tiền.
   *
   * <p><b>KHÔNG có phụ phí mỗi item</b> (Swift POD thu thêm {@code 0.25 × quantity}, Helia thì
   * không): đây là lý do mỗi xưởng một class thay vì kế thừa lẫn nhau.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = labelPairs(lines, prices);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "một lần / package".
    Map<String, BigDecimal> out = new HashMap<>(labelPriceByPackage(lines, prices));
    // Phí nhãn 0.50 / package cho đơn ship trong US — bỏ package đã có giá label ở trên.
    out.putAll(
        SupplierUsPackageFee.perPackage(
            lines,
            prices,
            US_LABEL_FEE_METHODS,
            US_SHIP_LABEL_FEE,
            SupplierUsPackageFee.packagesOf(lines, pairs.keySet())));
    return out;
  }
}
