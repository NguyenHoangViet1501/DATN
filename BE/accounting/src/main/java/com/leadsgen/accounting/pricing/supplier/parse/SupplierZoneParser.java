package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Header cột shipping của file trả sup → (method, zone key, membership). Quy ước zone giống hệt
 * bảng giá bán để sau này đối soát tra cùng một kiểu key: {@code US}, {@code US_STATE}, {@code WW},
 * nhóm country {@code C_<codes>} (mã đã sort).
 */
final class SupplierZoneParser {

  private static final Pattern COUNTRY_CODE = Pattern.compile("[A-Za-z]{2}");

  private SupplierZoneParser() {}

  /** Nhãn tầng 2 → phương thức ship; null = không nhận diện được. */
  static ShippingMethod methodOf(String sub) {
    String s = SupplierLabels.stripVersion(sub).toLowerCase(Locale.ROOT);
    if (s.contains("priority express")) {
      return ShippingMethod.PRIORITY_EXPRESS;
    }
    if (s.contains("express")) {
      return ShippingMethod.EXPRESS;
    }
    if (s.contains("economy")) {
      return ShippingMethod.ECONOMY;
    }
    if (s.contains("standard")) {
      return ShippingMethod.STANDARD;
    }
    return null;
  }

  /** Tên cột zone → key + membership (null với US/WW vì resolver đã fallback sẵn). */
  static ZoneParse parseZone(String colName) {
    String base = SupplierLabels.stripVersion(colName);
    if (base.isEmpty()) {
      return null;
    }
    String low = base.toLowerCase(Locale.ROOT);
    if (low.startsWith("us state")) {
      return usState(extractParenCodes(base));
    }
    if (low.startsWith("ww")) {
      return new ZoneParse(ShippingZones.WW, null);
    }
    List<String> tokens = splitCsv(base);
    if (tokens.size() == 1 && tokens.get(0).equalsIgnoreCase(ShippingZones.US)) {
      return new ZoneParse(ShippingZones.US, null);
    }
    if (!tokens.isEmpty()
        && tokens.stream().allMatch(t -> t.toLowerCase(Locale.ROOT).startsWith("us-"))) {
      return usState(tokens.stream().map(t -> t.substring(3).toUpperCase(Locale.ROOT)).toList());
    }
    if (!tokens.isEmpty() && tokens.stream().allMatch(t -> COUNTRY_CODE.matcher(t).matches())) {
      List<String> members = tokens.stream().map(t -> t.toUpperCase(Locale.ROOT)).sorted().toList();
      String key = "C_" + String.join("_", members);
      return new ZoneParse(key, new ZoneDef(key, ZoneKind.COUNTRY, members));
    }
    return null;
  }

  private static ZoneParse usState(List<String> members) {
    return new ZoneParse(
        ShippingZones.US_STATE, new ZoneDef(ShippingZones.US_STATE, ZoneKind.US_STATE, members));
  }

  /** Mã trong "(...)" — vd "US State (AA, US-AK)" → [AA, AK]. */
  private static List<String> extractParenCodes(String base) {
    List<String> out = new ArrayList<>();
    int open = base.indexOf('(');
    int close = open >= 0 ? base.indexOf(')', open + 1) : -1;
    if (open < 0 || close <= open) {
      return out;
    }
    for (String token : base.substring(open + 1, close).split(",")) {
      String t = SupplierLabels.clean(token);
      if (t.toLowerCase(Locale.ROOT).startsWith("us-")) {
        t = t.substring(3);
      }
      t = t.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }

  private static List<String> splitCsv(String s) {
    List<String> out = new ArrayList<>();
    for (String token : s.split(",")) {
      String t = SupplierLabels.clean(token);
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }

  /** Kết quả parse 1 header zone: zoneKey (luôn có) + def membership (null nếu US/WW). */
  record ZoneParse(String zoneKey, ZoneDef def) {}
}
