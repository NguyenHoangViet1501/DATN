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
 * Giá vốn xưởng BRYCE — tag bảng giá {@code Bryce}. Cùng khuôn thu với Helia ({@link
 * HeliaSupplierCostCalculator}) nhưng cố ý viết thành class RIÊNG, không kế thừa: hai xưởng độc
 * lập, xưởng kia đổi luật thu thì không được kéo theo xưởng này. Handbook §1.5.2 cho phép trùng ở
 * bản sao thứ 2 — gom chung khi có xưởng thứ 3 cùng khuôn.
 *
 * <ul>
 *   <li><b>Base</b> = công thức chuẩn, CỘNG thêm 1 trong 2 khoản (loại trừ nhau, thu 1 lần /
 *       package): giá label của SKU order-with-label nếu bảng giá có khai, còn không thì {@code
 *       0.50} cho đơn ship trong US bằng STANDARD / EXPRESS — xem {@link #baseExtraByLine}.
 *   <li><b>Cột label luôn 0</b>: đây là điểm KHÁC Helia — cùng 2 khoản trên, Helia xếp vào cột
 *       label, Bryce cộng thẳng vào base. Giá label của SKU vẫn là ĐÚNG giá bảng giá, KHÔNG phụ phí
 *       mỗi item — xem {@link #labelByLine}.
 *   <li><b>Ship</b> = 0: bảng giá của xưởng KHÔNG khai giá ship cho method/zone nào cả, nên nhánh
 *       ship của công thức chuẩn tra không ra và cho 0. Xưởng khai giá ship về sau là tự tính,
 *       không phải sửa gì ở đây.
 *   <li><b>Thuế nhập khẩu vào cột SHIP</b>: xưởng thu khoản này như tiền ship chứ không phải tiền
 *       thuế — xem {@link #calculate}. Ngoài khoản đó xưởng KHÔNG thu thuế nào (không VAT/IOSS) nên
 *       cột tax luôn 0 — xem {@link #taxOf}.
 * </ul>
 */
@Component
public class BryceSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá. */
  public static final String TAG = "Bryce";

  /**
   * Phí ship của đơn trong US: 0.50 / package, cộng vào base. Bảng giá không có cột này nên phải
   * code cứng — đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal US_SHIP_FEE = new BigDecimal("0.50");

  /** Method ship trong US bị thu 0.50 (ECONOMY / PRIORITY_EXPRESS thì KHÔNG). */
  private static final Set<ShippingMethod> US_SHIP_FEE_METHODS =
      Set.of(ShippingMethod.STANDARD, ShippingMethod.EXPRESS);

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Chạy công thức chuẩn rồi bù 2 khoản mà công thức chuẩn không có chỗ để tính: khoản cộng vào
   * BASE ({@link #baseExtraByLine}) và thuế nhập khẩu cộng vào SHIP (cột tax luôn 0 — xem {@link
   * #taxOf}).
   *
   * <p>Thuế nhập khẩu do {@link SupplierImportTaxFormula} chốt ở tầng điều phối (đã thu 1 lần mỗi
   * package, gắn vào đúng 1 dòng của package) nên ở đây chỉ đọc ra và đổi cột — KHÔNG tự phân bổ
   * lại, để giá vốn và đối soát doanh thu dùng chung một cách tính.
   *
   * <p>Dòng không tra được giá ({@code priced=false}) giữ nguyên mọi khoản = 0: package thiếu giá
   * thì caller xử lý cả package, không nhét riêng phụ phí vào đó.
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    Map<String, BigDecimal> baseExtra = baseExtraByLine(orderLines, prices);
    Map<String, BigDecimal> shipExtra = importTaxByLine(orderLines);
    if (baseExtra.isEmpty() && shipExtra.isEmpty()) {
      return rows;
    }
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    for (SupplierCostLineResult row : rows) {
      out.add(
          row.plus(
              baseExtra.getOrDefault(row.lineKey(), BigDecimal.ZERO),
              shipExtra.getOrDefault(row.lineKey(), BigDecimal.ZERO)));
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
   * Bryce KHÔNG thu thuế → cột tax luôn 0, bỏ toàn bộ luật thuế của công thức chuẩn: cả VAT/IOSS
   * ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu (khoản này chuyển sang cột ship ở {@link
   * #calculate}).
   *
   * <p>Không chặn ở tầng điều phối vì thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có dòng ở
   * xưởng khác — chặn ở đây thì chỉ dòng của Bryce đổi cột, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label của Bryce LUÔN 0: xưởng cộng cả giá label của SKU order-with-label vào base, nên
   * khoản đó chuyển sang {@link #baseExtraByLine} — trả map rỗng ở đây để công thức chuẩn không
   * cộng lần thứ hai vào cột label.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return Map.of();
  }

  /**
   * Khoản cộng vào BASE ngoài công thức chuẩn — 2 khoản LOẠI TRỪ nhau, đều thu 1 lần / package:
   *
   * <ol>
   *   <li>Package có SKU order-with-label (bảng giá khai {@code ORDER_WITH_LABEL} cho variant) →
   *       ĐÚNG giá label của bảng giá, KHÔNG phụ phí mỗi item (Swift POD thu thêm {@code 0.25 ×
   *       quantity}, xưởng này thì không).
   *   <li>Package còn lại, nếu ship trong US bằng STANDARD/EXPRESS → {@code 0.50}.
   * </ol>
   *
   * <p>Nhận biết SKU order-with-label bằng bảng giá chứ KHÔNG dùng cờ addon của report, giống Helia
   * / Swift POD / Gearment: report của các xưởng này không bật cờ đó nên dựa vào cờ thì khoản label
   * luôn 0 trong khi xưởng có tính tiền.
   */
  private static Map<String, BigDecimal> baseExtraByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> labelPairs = labelPairs(lines, prices);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "một lần / package".
    Map<String, BigDecimal> out =
        new HashMap<>(SupplierCostFormulas.allocatePerPackage(lines, labelPairs));
    // Package chưa có giá label mà ship trong US → thu 0.50 thay cho khoản label.
    out.putAll(
        SupplierUsPackageFee.perPackage(
            lines,
            prices,
            US_SHIP_FEE_METHODS,
            US_SHIP_FEE,
            SupplierUsPackageFee.packagesOf(lines, labelPairs.keySet())));
    return out;
  }
}
