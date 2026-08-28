package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostCalculator;
import com.leadsgen.accounting.costreport.calc.SupplierCostCalculatorRegistry;
import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.calc.SupplierImportTaxFormula;
import com.leadsgen.accounting.costreport.calc.SupplierTaxOrderInfo;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Điều phối việc tính giá vốn của MỘT đơn: chốt dữ kiện thuế mức đơn, tính thuế nhập khẩu per-line,
 * rồi giao cho công thức của ĐÚNG xưởng.
 *
 * <p>Đơn có dòng ở nhiều xưởng (hiếm nhưng có) → tách theo tag xưởng, mỗi nhóm chạy công thức của
 * xưởng đó; ship/label vẫn gom theo shipment bên trong từng nhóm. Xưởng chưa có công thức → mọi
 * dòng của nhóm bị đánh dấu thiếu giá kèm lý do, KHÔNG tính bằng công thức xưởng khác.
 */
@Component
@RequiredArgsConstructor
public class SupplierCostCalculationService {

  private final SupplierCostCalculatorRegistry calculators;
  private final CountryCodeResolver countryCodeResolver;

  /** Dòng của 1 đơn + dữ kiện mức đơn lấy từ Sale report. */
  public record Order(
      String orderId, String sellerId, String country, List<SupplierCostLine> lines) {}

  public List<SupplierCostLineResult> compute(Order order, SupplierCostContext ctx) {
    String iso2 = countryCodeResolver.toIso2(order.country());
    SupplierTaxOrderInfo taxInfo = ctx.taxInfoFor(order.country(), iso2, order.sellerId());
    boolean shipToUs = isShipToUs(order.country(), iso2);
    Map<String, BigDecimal> surcharges =
        SupplierImportTaxFormula.perLine(
            order.lines(), ctx.importTax(), taxInfo.shipToEu(), taxInfo.shipToEu() || shipToUs);

    List<SupplierCostLineResult> out = new ArrayList<>(order.lines().size());
    for (Map.Entry<String, List<SupplierCostLine>> group :
        byWorkshop(order.lines(), ctx).entrySet()) {
      List<SupplierCostLine> lines = withSurcharges(group.getValue(), surcharges);
      Optional<SupplierCostCalculator> calculator = calculators.forTag(group.getKey());
      if (calculator.isEmpty()) {
        String reason = "chưa có công thức giá vốn cho xưởng " + describeTag(group.getKey());
        lines.forEach(line -> out.add(SupplierCostLineResult.missing(line.lineKey(), reason)));
        continue;
      }
      out.addAll(calculator.get().calculate(lines, ctx.prices(), taxInfo));
    }
    return out;
  }

  private Map<String, List<SupplierCostLine>> byWorkshop(
      List<SupplierCostLine> lines, SupplierCostContext ctx) {
    Map<String, List<SupplierCostLine>> byKey = new LinkedHashMap<>();
    for (SupplierCostLine line : lines) {
      byKey
          .computeIfAbsent(workshopKeyOf(line.locationId(), ctx), k -> new ArrayList<>())
          .add(line);
    }
    return byKey;
  }

  /**
   * Khoá chọn công thức của 1 location: <b>TÊN location nếu có công thức khai theo tên</b>, còn lại
   * là tag.
   *
   * <p>Mặc định xưởng = tag (nhiều location cùng tag là cùng một xưởng, vd Snapfox + Snapfox TTS
   * đều tag {@code Sierra}). Nhưng tag {@code China} lại gom 5 xưởng KHÁC NHAU (Champy, EffiPrint,
   * Xufa, Tayna, TianLong) mỗi xưởng một bảng giá — chọn theo tag thì cả 5 chạy chung một công
   * thức. Nên ưu tiên tra theo tên trước: xưởng nào cần tách riêng thì khai calculator mang TÊN
   * location.
   *
   * <p>An toàn với các xưởng cũ: đã đối chiếu toàn bộ {@code locations} — không location nào có tên
   * trùng tag của một calculator khác, nên nhánh theo tên chỉ bắt đúng xưởng cố ý khai riêng.
   */
  private String workshopKeyOf(String locationId, SupplierCostContext ctx) {
    String name = ctx.workshopNameOf(locationId);
    if (name != null && calculators.forTag(name).isPresent()) {
      return name;
    }
    String tag = ctx.workshopTagOf(locationId);
    return tag == null ? "" : tag;
  }

  private static List<SupplierCostLine> withSurcharges(
      List<SupplierCostLine> lines, Map<String, BigDecimal> surcharges) {
    List<SupplierCostLine> out = new ArrayList<>(lines.size());
    for (SupplierCostLine line : lines) {
      BigDecimal surcharge = surcharges.get(line.lineKey());
      out.add(surcharge == null ? line : line.withImportSurcharge(surcharge));
    }
    return out;
  }

  private static String describeTag(String tag) {
    return tag == null || tag.isBlank() ? "(không xác định được xưởng của đơn)" : tag;
  }

  /** Đơn ship đến US (report ghi "United States"/"USA", hoặc ISO-2 "US"). */
  private static boolean isShipToUs(String country, String iso2) {
    if ("US".equals(iso2)) {
      return true;
    }
    if (country == null) {
      return false;
    }
    String c = country.trim().toUpperCase(Locale.ROOT);
    return c.equals("UNITED STATES") || c.equals("USA");
  }
}
