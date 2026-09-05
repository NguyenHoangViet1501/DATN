package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostServices;
import com.leadsgen.accounting.costreport.calc.SupplierCostSides;
import com.leadsgen.accounting.costreport.calc.SupplierTaxLineInfo;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đổi dòng Sale report đã parse thành dòng để TÍNH giá vốn: resolve xưởng + variant, tách số mặt
 * in, đọc cờ dịch vụ, dựng khoá shipment và dữ kiện thuế.
 *
 * <p>Các quy tắc resolve (partner → location, đuôi shipping_group là xưởng giao chứ không phải
 * group mới, ưu tiên PARTNER_NAME rồi mới suy từ group) lặp lại đúng như bên import Sale report /
 * đối soát doanh thu — hai luồng phải nhìn cùng một đơn giống hệt nhau thì số mới so được.
 */
public final class SupplierCostLineMapper {

  /** {@code {"front":1,"back":1,"other":0}} — cùng regex mà đối soát doanh thu dùng. */
  private static final Pattern SIDE_FIELD =
      Pattern.compile("\"(front|back|other)\"\\s*:\\s*(\\d+)");

  /** Cờ addon bật: {@code {"PRIORITY":true,...}}. */
  private static final Pattern ADDON_TRUE = Pattern.compile("\"([A-Za-z0-9_]+)\"\\s*:\\s*true");

  /** Nhóm "BGP-SG-&lt;số&gt;-&lt;xưởng&gt;": đuôi xưởng KHÔNG tạo shipping group mới. */
  private static final Pattern SHIPPING_GROUP_WORKSHOP =
      Pattern.compile("^(BGP-SG-[A-Za-z0-9]+)-.+$", Pattern.CASE_INSENSITIVE);

  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

  private SupplierCostLineMapper() {}

  public static List<SupplierCostLine> map(List<ParsedSaleRow> rows, SupplierCostContext ctx) {
    Map<String, String> locationIndex = buildLocationIndex(ctx);
    Map<String, String> partnerNameIndex = buildPartnerNameIndex(ctx);
    List<SupplierCostLine> out = new ArrayList<>(rows.size());
    for (ParsedSaleRow row : rows) {
      out.add(toLine(row, ctx, locationIndex, partnerNameIndex));
    }
    return out;
  }

  private static SupplierCostLine toLine(
      ParsedSaleRow row,
      SupplierCostContext ctx,
      Map<String, String> locationIndex,
      Map<String, String> partnerNameIndex) {
    String locationId =
        resolveLocation(
            row.partnerName(),
            partnerFromShippingGroup(row.shippingGroup(), partnerNameIndex),
            locationIndex);
    ProductVariant variant = ctx.variantOf(row.sku(), row.ffSku(), locationId);
    // XƯỞNG CỦA DÒNG = xưởng của CHÍNH variant đã dùng để tra giá, không phải xưởng suy từ
    // PARTNER_NAME/shipping_group của report. Hai cái này lệch nhau khi report ghi partner một đằng
    // mà SKU chỉ có variant ở xưởng khác: variantOf lúc đó lùi về tra theo SKU trần và trả variant
    // của xưởng KHÁC — giữ locationId cũ thì dòng ăn giá xưởng A nhưng bị gắn tag/partner xưởng B,
    // và tệ hơn là chạy công thức của xưởng B. Variant khớp đúng (sku|locationId) thì 2 giá trị
    // bằng nhau nên nhánh này không đổi gì. Không tra được variant → giữ locationId để dòng thiếu
    // giá vẫn biết thuộc xưởng nào.
    String effectiveLocation =
        variant != null && variant.getLocationId() != null ? variant.getLocationId() : locationId;
    return new SupplierCostLine(
        lineKey(row),
        row.orderId(),
        nz(row.packageId()),
        shipmentKey(row),
        variant == null ? null : variant.getId(),
        effectiveLocation,
        row.qty() == null ? 1 : row.qty(),
        sidesOf(row.side()),
        servicesOf(row.addons()),
        row.country(),
        row.addState(),
        methodOf(row.shippingMethod()),
        taxInfoOf(row, ctx, effectiveLocation),
        variant == null ? null : variant.getProductShortcode(),
        variant == null ? null : ctx.productName(variant.getProductShortcode()));
  }

  /** Khoá dòng: trùng khoá nghiệp vụ của Sale report (order|package|seq|sku). */
  public static String lineKey(ParsedSaleRow row) {
    return nz(row.orderId())
        + "|"
        + nz(row.packageId())
        + "|"
        + nz(row.shippingSeq())
        + "|"
        + nz(row.sku());
  }

  /** Có shipping_group → gom theo group (bỏ đuôi xưởng); không có → gom theo package/order. */
  private static String shipmentKey(ParsedSaleRow row) {
    String group = nz(row.shippingGroup()).trim();
    if (!group.isEmpty()) {
      Matcher m = SHIPPING_GROUP_WORKSHOP.matcher(group);
      return "G|" + (m.matches() ? m.group(1) : group);
    }
    String delivery = nz(row.packageId()).isBlank() ? nz(row.orderId()) : nz(row.packageId());
    return "P|" + delivery;
  }

  private static SupplierCostSides sidesOf(String sideJson) {
    if (sideJson == null) {
      return SupplierCostSides.NONE;
    }
    int front = 0;
    int back = 0;
    int other = 0;
    Matcher m = SIDE_FIELD.matcher(sideJson);
    while (m.find()) {
      int n = Integer.parseInt(m.group(2));
      switch (m.group(1).toLowerCase(Locale.ROOT)) {
        case "front" -> front += n;
        case "back" -> back += n;
        default -> other += n;
      }
    }
    return new SupplierCostSides(front, back, other);
  }

  /** ProActive Tracking đi theo cờ SCAN_LABEL — đúng cờ mà Sale report parser dựng. */
  private static SupplierCostServices servicesOf(String addonsJson) {
    if (addonsJson == null || addonsJson.isBlank()) {
      return SupplierCostServices.NONE;
    }
    boolean priority = false;
    boolean label = false;
    boolean proactive = false;
    Matcher m = ADDON_TRUE.matcher(addonsJson);
    while (m.find()) {
      switch (m.group(1).toUpperCase(Locale.ROOT)) {
        case "PRIORITY" -> priority = true;
        case "ORDER_WITH_LABEL" -> label = true;
        case "SCAN_LABEL", "PROACTIVE_TRACKING" -> proactive = true;
        default -> {
          /* dịch vụ khác chưa tính ở giá vốn */
        }
      }
    }
    return new SupplierCostServices(priority, label, proactive);
  }

  /**
   * Thuế nhập khẩu để trống ở đây — tính theo ĐƠN ở bước sau rồi gắn lại vào dòng. Sale tax của Mỹ
   * KHÔNG lấy từ report nữa mà tra theo bang ở tầng tính (xem {@code UsStateSaleTax}).
   */
  private static SupplierTaxLineInfo taxInfoOf(
      ParsedSaleRow row, SupplierCostContext ctx, String locationId) {
    boolean reportHasTax = row.systemTax() != null && row.systemTax().signum() != 0;
    boolean iossExempt = row.ioss() != null && !row.ioss().isBlank();
    return new SupplierTaxLineInfo(
        row.paymentDate(),
        ctx.workshopInEu(locationId),
        ctx.workshopInUk(locationId),
        iossExempt,
        reportHasTax,
        BigDecimal.ZERO);
  }

  private static ShippingMethod methodOf(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return ShippingMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  // ----- resolve xưởng (mirror import Sale report) -----

  private static Map<String, String> buildLocationIndex(SupplierCostContext ctx) {
    Map<String, String> index = new HashMap<>();
    for (Location loc : ctx.locations().values()) {
      putIfKey(index, loc.getTag(), loc.getId()); // tag trước
      putIfKey(index, loc.getName(), loc.getId()); // name đè (ưu tiên)
    }
    return index;
  }

  private static Map<String, String> buildPartnerNameIndex(SupplierCostContext ctx) {
    Map<String, String> index = new HashMap<>();
    for (Location loc : ctx.locations().values()) {
      putIfKey(index, loc.getName(), loc.getName());
    }
    return index;
  }

  private static void putIfKey(Map<String, String> index, String raw, String value) {
    String key = normalize(raw);
    if (!key.isEmpty()) {
      index.put(key, value);
    }
  }

  private static String resolveLocation(
      String rawPartnerName, String partnerFromGroup, Map<String, String> index) {
    String id = lookup(rawPartnerName, index);
    return id != null ? id : lookup(partnerFromGroup, index);
  }

  private static String lookup(String partnerName, Map<String, String> index) {
    String key = normalize(partnerName);
    return key.isEmpty() ? null : index.get(key);
  }

  /** "BGP-SG-77-TSCTTS" → tên location khớp đuôi sau dấu gạch ngang cuối ("TSC TTS"). */
  private static String partnerFromShippingGroup(
      String shippingGroup, Map<String, String> partnerNameIndex) {
    String s = nz(shippingGroup).trim();
    int idx = s.lastIndexOf('-');
    if (idx < 0 || idx == s.length() - 1) {
      return null;
    }
    String suffix = s.substring(idx + 1).trim();
    if (suffix.isEmpty()) {
      return null;
    }
    String matched = partnerNameIndex.get(normalize(suffix));
    return matched != null ? matched : suffix;
  }

  private static String normalize(String s) {
    return s == null ? "" : NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }
}
