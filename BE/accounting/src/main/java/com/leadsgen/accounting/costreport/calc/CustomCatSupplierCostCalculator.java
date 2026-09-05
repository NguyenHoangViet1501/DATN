package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.shared.tax.UsStateSaleTax;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng CUSTOMCAT — tag bảng giá {@code Barnett} (2 location: "CustomCat" và "CustomCat
 * TTS"). Dùng công thức chuẩn ({@link StandardSupplierCostCalculator}), lệch 2 chỗ:
 *
 * <ul>
 *   <li><b>Giá label vào CỘT SHIP</b>: SKU order-with-label thì khoản label nằm ở cột ship, cột
 *       label luôn 0 — xem {@link #calculate} và {@link #labelByLine}.
 *   <li><b>KHÔNG thu VAT/IOSS</b> (xưởng US), chỉ thuế nhập khẩu của SKU có cấu hình — xem {@link
 *       #vatCollectedByWorkshop}.
 * </ul>
 *
 * <p><b>Ship của sản phẩm thường</b> giữ nguyên nhánh chuẩn, và không cần chặn gì cho SKU
 * order-with-label: bảng giá tách hẳn 2 nhóm nên không variant nào có cả hai loại giá — 2555
 * variant ở "CustomCat TTS" chỉ có giá label (100% thuộc category "Order With Label", KHÔNG khai
 * giá ship → ship ra 0), còn sản phẩm thường chỉ có giá ship. Xưởng khai giá ship cho SKU
 * order-with-label thì phải soi lại hoá đơn xem có thu cả hai không.
 */
@Component
public class CustomCatSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "CustomCat". */
  public static final String TAG = "Barnett";

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Thuế của dòng = <b>sale tax Mỹ</b> (chỉ bang Hawaii, 4.5% × {@code base + ship} — xem {@link
   * UsStateSaleTax}) <b>+ thuế nhập khẩu</b> của SKU có cấu hình.
   *
   * <p>Cùng công thức sale tax với RVPrint, chỉ khác danh sách bang: bảng suất khai theo xưởng nên
   * hai bên dùng chung một nguồn với đối soát doanh thu.
   *
   * <p>KHÔNG thu VAT/IOSS (xưởng ở US) — giữ nguyên như trước, xem {@link #vatCollectedByWorkshop}.
   */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    BigDecimal surcharge = line.tax().surcharge();
    BigDecimal saleTax = UsStateSaleTax.taxOf(TAG, line.country(), line.addState(), base, ship);
    if (saleTax == null) {
      return SupplierTaxAmount.surchargeOnly(surcharge);
    }
    return new SupplierTaxAmount(saleTax, surcharge, saleTax.add(surcharge));
  }

  /**
   * Chạy công thức chuẩn rồi CỘNG giá label của SKU order-with-label vào cột SHIP ({@link
   * #labelByLine} trả rỗng nên công thức chuẩn không tính khoản này lần thứ hai).
   *
   * <p>Nhận biết SKU order-with-label bằng việc bảng giá khai {@code ORDER_WITH_LABEL} cho variant
   * đó, thu 1 lần / PACKAGE — bảng giá khai {@code 0.50 / 0.00} nên ra đúng "0.50 một lần mỗi
   * package". Cùng cách nhận biết với các xưởng khác có nhóm SKU này, KHÔNG dùng cờ addon của
   * report.
   *
   * <p>Dòng không tra được giá giữ nguyên mọi khoản = 0 (xem {@link SupplierCostLineResult#plus}).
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
   * Cột label LUÔN 0: giá label của xưởng này được xếp sang cột SHIP ({@link #calculate}), và
   * nghiệp vụ không có khoản label riêng nào khác.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return Map.of();
  }

  /**
   * Xưởng ở US nên KHÔNG thu VAT/IOSS: đơn EU của xưởng ngoài EU rơi vào nhánh IOSS — khoản đó
   * người mua trả rồi nộp cho EU thay SELLER, không phải tiền trả xưởng.
   *
   * <p>Vẫn thu THUẾ NHẬP KHẨU nếu SKU có cấu hình. Hiện bảng {@code variant_import_taxes} chưa có
   * dòng nào cho xưởng này nên khoản đó là 0 — cấu hình thêm là tự tính.
   */
  @Override
  protected boolean vatCollectedByWorkshop() {
    return false;
  }
}
