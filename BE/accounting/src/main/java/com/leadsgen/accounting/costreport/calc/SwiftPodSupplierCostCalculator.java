package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng SWIFT POD — tag bảng giá là {@code Denali} (2 location: "Swift POD" và "Swift POD
 * TTS"). Dùng nguyên công thức chuẩn ({@link StandardSupplierCostCalculator}).
 *
 * <p>Khác Matterhorn ở DỮ LIỆU, không ở công thức:
 *
 * <ul>
 *   <li><b>Có giá ship</b> theo method × zone (STANDARD / EXPRESS / PRIORITY_EXPRESS), nên nhánh
 *       ship của công thức chuẩn cho ra số thật thay vì 0. Zone suy từ địa chỉ đơn: đơn US khớp
 *       bang trong bộ US_STATE của tag Denali → US_STATE, còn lại → US; đơn ngoài US → WW.
 *   <li><b>KHÔNG có thuế</b>: xưởng này không thu thuế nên cột tax của giá vốn tự tính luôn bằng 0 —
 *       xem {@link #taxOf}.
 *   <li><b>Priority</b>: bảng giá khai 0.25/0.25 cho cả 2 location, và khoản này xưởng xếp vào cột
 *       LABEL chứ không cộng vào base — xem {@link #priorityInLabel}.
 *   <li><b>Label</b>: SKU order-with-label thu {@code 0.50 / package + 0.25 / item}. Trigger và
 *       cách thu KHÁC công thức chuẩn — xem {@link #labelByLine}.
 *   <li><b>ProActive Tracking</b>: bảng giá để trống cột này nên khoản đó luôn 0 (dùng mặc định của
 *       công thức chuẩn, không override).
 * </ul>
 *
 * <p><b>Zone WW chỉ có giá STANDARD — đây là ĐÚNG, không phải thiếu dữ liệu.</b> Đơn ship ngoài US
 * mà dùng EXPRESS / PRIORITY_EXPRESS thì tra không ra giá và ship tính bằng 0 theo đúng quy tắc
 * nghiệp vụ (xưởng không thu 2 method này cho đơn quốc tế). Đừng "sửa" bằng cách fallback sang giá
 * STANDARD hay giá zone US — sẽ tính thừa tiền ship. Test khoá hành vi này ở {@code
 * SwiftPodSupplierCostCalculatorTest}.
 */
@Component
public class SwiftPodSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Swift POD". */
  public static final String TAG = "Denali";

  /**
   * Phụ phí CỐ ĐỊNH 0.25 mỗi ITEM của sản phẩm order-with-label — bảng giá không có cột này (cột
   * ProActive Tracking của xưởng để trống hết) nên phải code cứng. Đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal LABEL_FEE_PER_ITEM = new BigDecimal("0.25");

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Swift POD tính phí Priority vào cột LABEL (SUP_LABEL_COST), không cộng vào SUP_COST. Cách thu
   * vẫn nguyên như công thức chuẩn (1 lần "first" / package, item sau ăn "adding") — chỉ đổi cột.
   */
  @Override
  protected boolean priorityInLabel() {
    return true;
  }

  /**
   * Swift POD KHÔNG thu thuế → cột tax của giá vốn tự tính luôn 0, bỏ toàn bộ luật thuế của công
   * thức chuẩn: cả VAT/IOSS ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu mà tầng điều phối đã tính
   * sẵn và gắn vào {@code line.tax().surcharge()}.
   *
   * <p>Không chặn ở tầng điều phối vì khoản thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có
   * dòng ở xưởng khác — chặn ở đây thì chỉ dòng của Swift POD bị bỏ thuế, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label của Swift POD = <b>giá label của SKU (thu 1 lần / PACKAGE) + 0.25 × quantity</b>.
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * đó (nhóm 798 variant ở location "Swift POD TTS", tất cả đều thuộc category "Order With Label")
   * — KHÔNG dùng cờ addon của report, vì report xưởng này không bao giờ bật cờ đó (kỳ SW 10-16.08:
   * 0/762 dòng) nên dựa vào cờ thì cột label luôn bằng 0 trong khi xưởng có tính tiền.
   *
   * <p>Công thức đối chiếu khớp 100% số xưởng thực tính của kỳ SW 10-16.08: 161/161 package
   * order-with-label đúng tuyệt đối ({@code 0.50 + 0.25 × qty} — vd qty 1 → 0.75, qty 4 → 1.50).
   *
   * <p>Phụ phí 0.25 tính trên quantity của CHÍNH DÒNG order-with-label. Dữ liệu thực tế không có
   * package trộn SKU order-with-label với SKU thường (685/685 package thuần một loại) nên chưa phân
   * biệt được "0.25 mỗi item của package" và "0.25 mỗi item order-with-label"; chọn cách sau vì sát
   * mô tả nghiệp vụ hơn.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs =
        addonPairs(lines, prices, SupplierFeeTypes.ORDER_WITH_LABEL, line -> true);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "0.50 một lần / package".
    Map<String, BigDecimal> out =
        new HashMap<>(SupplierCostFormulas.allocatePerPackage(lines, pairs));
    for (SupplierCostLine line : lines) {
      if (pairs.containsKey(line.lineKey())) {
        out.merge(
            line.lineKey(),
            LABEL_FEE_PER_ITEM.multiply(BigDecimal.valueOf(line.safeQty())),
            BigDecimal::add);
      }
    }
    return out;
  }
}
