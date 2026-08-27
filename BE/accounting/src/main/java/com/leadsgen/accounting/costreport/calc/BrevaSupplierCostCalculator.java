package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng BREVA (Print Logistics US) — tag bảng giá {@code Breva} (2 location: "Print
 * Logistics US" và "Print Logistics US TTS"). Dùng công thức chuẩn ({@link
 * StandardSupplierCostCalculator}), lệch 3 chỗ — đều là LUẬT THU của xưởng:
 *
 * <ul>
 *   <li><b>Phí in theo THỨ TỰ mặt</b>, không theo vị trí mặt: bảng giá khai "1st Print Price" /
 *       "2nd Print Price" thay cho Front/Back. Đơn in 2 mặt = {@code blank + 1st + 2nd} (CỘNG cả
 *       hai, không phải lấy giá 2nd thay thế) — xem {@link #printFeeOf}.
 *   <li><b>Label</b> = ĐÚNG giá bảng giá của SKU order-with-label (1 lần / package), HOẶC {@code
 *       0.30 / package} khi package không có giá label mà đơn ship trong US bằng ECONOMY / STANDARD
 *       / EXPRESS. Hai khoản LOẠI TRỪ nhau — xem {@link #labelByLine}.
 *   <li><b>KHÔNG thu thuế</b> → cột tax luôn 0, xem {@link #taxOf}.
 * </ul>
 *
 * <p><b>Ship = 0</b>: bảng giá KHÔNG khai cột ship nào (kể cả WW) nên nhánh ship của công thức
 * chuẩn tra không ra và cho 0. Priority / Sleeve / Neck Label cũng để trống ("Na") nên bằng 0 —
 * xưởng khai thêm là tự tính, không phải sửa gì ở đây.
 */
@Component
public class BrevaSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Print Logistics US". */
  public static final String TAG = "Breva";

  private static final String FIRST = SupplierFeeTypes.FIRST_PRINT;
  private static final String SECOND = SupplierFeeTypes.SECOND_PRINT;
  private static final String SLEEVE = SupplierFeeTypes.SLEEVE_PRINT;

  /**
   * Phí nhãn ship của đơn trong US: 0.30 / package. Bảng giá không có cột này (bảng giá chỉ khai
   * 0.30 ở cột Label của SKU order-with-label) nên phải code cứng — đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal US_LABEL_FEE = new BigDecimal("0.30");

  /** Method ship trong US bị thu phí nhãn 0.30 (PRIORITY_EXPRESS thì KHÔNG). */
  private static final Set<ShippingMethod> US_LABEL_FEE_METHODS =
      Set.of(ShippingMethod.ECONOMY, ShippingMethod.STANDARD, ShippingMethod.EXPRESS);

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Phí in của 1 sản phẩm = <b>giá mặt thứ nhất + giá mặt thứ hai + …</b> theo TỔNG số mặt in của
   * dòng, KHÔNG phân biệt front / back / sleeve: bảng giá xưởng này khai theo thứ tự mặt nên "mặt
   * đầu tiên" ăn giá {@code 1st Print Price} dù report ghi mặt đó là front hay back.
   *
   * <ul>
   *   <li>1 mặt → {@code 1st}
   *   <li>2 mặt → {@code 1st + 2nd} (nghiệp vụ chốt: CỘNG, không thay thế)
   *   <li>từ 3 mặt → {@code 1st + 2nd + Sleeve × (số mặt − 2)} — bảng giá chỉ khai tới mặt 2, các
   *       mặt sau ăn giá Sleeve Print. Cột Sleeve hiện để trống ("Na") nên thực tế bằng {@code 1st
   *       + 2nd}; xưởng khai giá Sleeve là tự tính.
   * </ul>
   */
  @Override
  protected BigDecimal printFeeOf(SupplierCostLine line, SupplierPriceLookup prices) {
    SupplierCostSides sides = line.sides();
    int total = sides.front() + sides.back() + sides.other();
    if (total <= 0) {
      return BigDecimal.ZERO;
    }
    String variantId = line.variantId();
    LocalDateTime at = line.priceAt();
    BigDecimal fee = SupplierCostFormulas.nz(prices.printFee(variantId, FIRST, at));
    if (total >= 2) {
      fee = fee.add(SupplierCostFormulas.nz(prices.printFee(variantId, SECOND, at)));
    }
    if (total > 2) {
      BigDecimal extra = SupplierCostFormulas.nz(prices.printFee(variantId, SLEEVE, at));
      fee = fee.add(extra.multiply(BigDecimal.valueOf(total - 2L)));
    }
    return fee;
  }

  /**
   * Breva KHÔNG thu thuế → cột tax luôn 0, bỏ toàn bộ luật thuế của công thức chuẩn: cả VAT/IOSS
   * ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu mà tầng điều phối đã gắn vào {@code
   * line.tax().surcharge()}.
   *
   * <p>Không chặn ở tầng điều phối vì khoản thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có
   * dòng ở xưởng khác — chặn ở đây thì chỉ dòng của Breva bỏ thuế, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label = <b>giá label của SKU order-with-label</b> (bảng giá khai 0.30 / 0.00 → 1 lần /
   * package, KHÔNG phụ phí mỗi item), <b>hoặc 0.30 / package</b> khi package không có giá label mà
   * đơn ship trong US. Hai khoản KHÔNG cộng dồn: đơn order-with-label chỉ trả đúng giá bảng giá.
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * (44 dòng, tất cả đều thuộc category "Order With Label") — KHÔNG dùng cờ addon của report, giống
   * Helia / Swift POD / Gearment.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs = labelPairs(lines, prices);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "một lần / package".
    Map<String, BigDecimal> out = new HashMap<>(labelPriceByPackage(lines, prices));
    out.putAll(
        SupplierUsPackageFee.perPackage(
            lines,
            prices,
            US_LABEL_FEE_METHODS,
            US_LABEL_FEE,
            SupplierUsPackageFee.packagesOf(lines, pairs.keySet())));
    return out;
  }
}
