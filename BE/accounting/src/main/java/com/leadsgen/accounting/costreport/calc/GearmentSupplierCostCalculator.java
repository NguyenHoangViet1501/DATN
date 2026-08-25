package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng GEARMENT — tag bảng giá là {@code Vini} (2 location: "Gearment" và "Gearment TTS").
 * Dùng nguyên công thức chuẩn ({@link StandardSupplierCostCalculator}).
 *
 * <p>Luật thu của xưởng này TRÙNG khuôn Swift POD, nhưng cố ý viết thành class RIÊNG chứ không kế
 * thừa {@link SwiftPodSupplierCostCalculator}: hai xưởng độc lập nhau, xưởng này đổi giá/đổi cách
 * thu thì không được kéo theo xưởng kia. Handbook §1.5.2 cho phép trùng ở bản sao thứ 2 — gom chung
 * chỉ khi có xưởng thứ 3 cùng khuôn.
 *
 * <ul>
 *   <li><b>Có giá ship</b> theo method × zone (ECONOMY / STANDARD / EXPRESS), nên nhánh ship của
 *       công thức chuẩn cho ra số thật thay vì 0. Zone suy từ địa chỉ đơn: đơn US khớp bang trong bộ
 *       US_STATE của tag Vini → US_STATE, còn lại → US; đơn ngoài US → WW.
 *   <li><b>KHÔNG có thuế</b>: xưởng không thu thuế nên cột tax của giá vốn tự tính luôn 0 — xem
 *       {@link #taxOf}.
 *   <li><b>Label</b>: SKU order-with-label thu ĐÚNG giá bảng giá, {@code 0.50 / package}, KHÔNG có
 *       phụ phí mỗi item như Swift POD. Trigger khác công thức chuẩn — xem {@link #labelByLine}.
 *   <li><b>Priority</b>: bảng giá để trống cột này (toàn "Na") nên khoản đó luôn 0. Cột chứa khoản
 *       này khai theo Swift POD — xem {@link #priorityInLabel}.
 *   <li><b>ProActive Tracking</b>: bảng giá ghi chữ "Scanlabel.me" ở cột giá thay vì số tiền → parse
 *       ra null, khoản đó luôn 0 (dùng mặc định của công thức chuẩn, không override).
 * </ul>
 *
 * <p><b>Zone WW chỉ có giá STANDARD — đây là ĐÚNG, không phải thiếu dữ liệu.</b> Đơn ship ngoài US
 * mà dùng ECONOMY / EXPRESS thì tra không ra giá và ship tính bằng 0 theo đúng bảng giá xưởng khai.
 * Đừng "sửa" bằng cách fallback sang giá STANDARD hay giá zone US — sẽ tính thừa tiền ship.
 */
@Component
public class GearmentSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Gearment". */
  public static final String TAG = "Vini";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Gearment tính phí Priority vào cột LABEL (SUP_LABEL_COST), không cộng vào SUP_COST — khai theo
   * đúng luật Swift POD.
   *
   * <p>Hiện KHÔNG đổi số của bất kỳ dòng nào: bảng giá Gearment để trống cột Priority nên khoản này
   * luôn 0 dù nằm ở cột nào. Khi nào xưởng khai giá Priority thì phải soi lại hoá đơn thật xem họ
   * xếp khoản đó vào cột nào rồi chỉnh chỗ này.
   */
  @Override
  protected boolean priorityInLabel() {
    return true;
  }

  /**
   * Gearment KHÔNG thu thuế → cột tax của giá vốn tự tính luôn 0, bỏ toàn bộ luật thuế của công thức
   * chuẩn: cả VAT/IOSS ({@link SupplierTaxPolicy}) lẫn thuế nhập khẩu mà tầng điều phối đã tính sẵn
   * và gắn vào {@code line.tax().surcharge()}.
   *
   * <p>Không chặn ở tầng điều phối vì khoản thuế nhập khẩu tính cho CẢ ĐƠN, mà một đơn có thể có
   * dòng ở xưởng khác — chặn ở đây thì chỉ dòng của Gearment bị bỏ thuế, dòng xưởng khác vẫn đúng.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }

  /**
   * Cột label của Gearment = <b>ĐÚNG giá label của SKU, thu 1 lần / PACKAGE</b> (bảng giá khai first
   * 0.50 / adding 0.00 → mỗi package 0.50).
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * đó (1310 variant ở location "Gearment TTS" + 10 ở "Gearment") — KHÔNG dùng cờ addon của report,
   * vì report của xưởng này không bật cờ đó nên dựa vào cờ thì cột label luôn bằng 0 trong khi xưởng
   * có tính tiền.
   *
   * <p><b>KHÔNG có phụ phí mỗi item.</b> Swift POD thu thêm {@code 0.25 × quantity} cho sản phẩm
   * order-with-label, Gearment thì KHÔNG — nghiệp vụ chốt vậy. Đây chính là lý do 2 xưởng phải là 2
   * class riêng: cùng khuôn dữ liệu nhưng khác luật thu, gom chung là hỏng một trong hai.
   *
   * <p>Toàn bộ 1320 variant có khai giá label của xưởng này đều thuộc category "Order With Label",
   * không variant nào ngoài category đó được khai giá — nên "category Order With Label thì không
   * cộng phụ phí" tương đương "không dòng nào có phụ phí", không cần đọc category ở tầng calc (tầng
   * này cố ý không biết gì về product/category, xem {@link SupplierCostLine}).
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> pairs =
        addonPairs(lines, prices, SupplierFeeTypes.ORDER_WITH_LABEL, line -> true);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "0.50 một lần / package".
    return SupplierCostFormulas.allocatePerPackage(lines, pairs);
  }
}
