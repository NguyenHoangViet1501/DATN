package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Giá vốn xưởng KATAPRINT — tag bảng giá {@code Yose} (2 location: Kataprint, Kataprint TTS). Xưởng
 * CHỈ thu tiền base: không giá ship, không cột label, không thuế.
 *
 * <ul>
 *   <li><b>Base</b> = {@code (blank + phí in các mặt) × qty}, CỘNG thêm phí nhãn ship 1 lần /
 *       package — xem {@link #baseExtraByLine}. Bảng giá khai blank 2.20–8.88, {@code FRONT/BACK
 *       PRINT} 2.00, {@code SLEEVE_PRINT} 1.00.
 *   <li><b>Ship</b> = 0: bảng giá KHÔNG khai giá ship cho method/zone nào. Xưởng khai về sau là tự
 *       tính, không phải sửa gì ở đây.
 *   <li><b>Cột label luôn 0</b> ({@link #labelByLine}): giá label của SKU order-with-label được
 *       cộng vào BASE chứ không để ở cột label — giống {@link BryceSupplierCostCalculator}.
 *   <li><b>Tax</b> = 0 ({@link #taxOf}), kể cả thuế nhập khẩu tầng điều phối đã gắn vào dòng.
 * </ul>
 */
@Component
public class YoseSupplierCostCalculator extends StandardSupplierCostCalculator {

  /** Tag ở cột Location của bảng giá — KHÔNG phải tên hiển thị "Kataprint". */
  public static final String TAG = "Yose";

  /**
   * Phí nhãn ship của package KHÔNG phải order-with-label: 0.05 / package, cộng vào base. Đơn loại
   * này xưởng phải tự gửi nhãn ship nên vẫn thu đúng khoản đó. Bảng giá không có cột này nên phải
   * code cứng — đổi giá thì sửa hằng số này.
   */
  private static final BigDecimal SHIP_LABEL_FEE = new BigDecimal("0.05");

  @Override
  public String workshopTag() {
    return TAG;
  }

  /**
   * Chạy công thức chuẩn rồi cộng khoản phí nhãn ship vào BASE — công thức chuẩn không có chỗ cho
   * khoản "thu 1 lần / package rơi vào cột base".
   *
   * <p>Dòng không tra được giá ({@code priced=false}) giữ nguyên mọi khoản = 0: package thiếu giá
   * thì caller xử lý cả package, không nhét riêng phụ phí vào đó — xem {@link
   * SupplierCostLineResult#plus}.
   */
  @Override
  public List<SupplierCostLineResult> calculate(
      List<SupplierCostLine> orderLines, SupplierPriceLookup prices, SupplierTaxOrderInfo taxInfo) {
    List<SupplierCostLineResult> rows = super.calculate(orderLines, prices, taxInfo);
    Map<String, BigDecimal> baseExtra = baseExtraByLine(orderLines, prices);
    if (baseExtra.isEmpty()) {
      return rows;
    }
    List<SupplierCostLineResult> out = new ArrayList<>(rows.size());
    for (SupplierCostLineResult row : rows) {
      out.add(row.plus(baseExtra.getOrDefault(row.lineKey(), BigDecimal.ZERO), BigDecimal.ZERO));
    }
    return out;
  }

  /**
   * Khoản cộng vào BASE — 2 khoản LOẠI TRỪ nhau, đều thu 1 lần / package:
   *
   * <ol>
   *   <li>Package có SKU order-with-label (bảng giá khai {@code ORDER_WITH_LABEL} cho variant) →
   *       ĐÚNG giá label của bảng giá (hiện {@code 0.05}, khai cho 559/874 variant).
   *   <li>Package còn lại → {@link #SHIP_LABEL_FEE}, vì đơn đó xưởng phải gửi nhãn ship.
   * </ol>
   *
   * <p>KHÔNG lọc theo zone/method như {@link SupplierUsPackageFee}: nghiệp vụ chốt mọi package
   * không phải order-with-label đều thu, không phân biệt nước nhận hay phương thức ship. Nếu về sau
   * chỉ thu cho đơn US thì dùng lại helper đó.
   *
   * <p>Nhận biết SKU order-with-label bằng BẢNG GIÁ chứ không bằng cờ addon của report — report của
   * xưởng này không bật cờ nên dựa vào cờ thì khoản label luôn 0 trong khi xưởng có tính tiền.
   */
  private static Map<String, BigDecimal> baseExtraByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    Map<String, BigDecimal[]> labelPairs = labelPairs(lines, prices);
    // Giá label khai adding = 0.00 → phân bổ theo package cho ra đúng "một lần / package".
    Map<String, BigDecimal> out =
        new HashMap<>(SupplierCostFormulas.allocatePerPackage(lines, labelPairs));
    Set<String> withLabel = SupplierUsPackageFee.packagesOf(lines, labelPairs.keySet());
    Set<String> charged = new HashSet<>();
    for (SupplierCostLine line : lines) {
      String packageKey = SupplierUsPackageFee.packageKey(line);
      if (line.variantId() == null || withLabel.contains(packageKey)) {
        continue;
      }
      if (charged.add(packageKey)) {
        out.put(line.lineKey(), SHIP_LABEL_FEE);
      }
    }
    return out;
  }

  /**
   * Cột label LUÔN 0: giá label của SKU order-with-label đã được cộng vào base ở {@link
   * #baseExtraByLine} — trả map rỗng để công thức chuẩn không cộng lần thứ hai vào cột label.
   */
  @Override
  protected Map<String, BigDecimal> labelByLine(
      List<SupplierCostLine> lines, SupplierPriceLookup prices) {
    return Map.of();
  }

  /** Xưởng KHÔNG thu thuế: không VAT/IOSS, và cũng không thu thuế nhập khẩu. */
  @Override
  protected SupplierTaxAmount taxOf(
      SupplierTaxOrderInfo taxInfo, SupplierCostLine line, BigDecimal base, BigDecimal ship) {
    return SupplierTaxAmount.zero();
  }
}
