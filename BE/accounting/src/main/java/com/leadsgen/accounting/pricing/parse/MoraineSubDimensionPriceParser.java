package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parser RIÊNG cho Moraine (Sub Dimension) — file 2 khối tiền tệ £(GBP) + $(USD). Giống Snowdon:
 * CHỈ lấy cột giá thuộc khối USD (group chứa "usd": "Production Service (USD)" / "Shipping service
 * (USD)"), bỏ toàn bộ khối GBP. Tự chứa toàn bộ helper để sửa Moraine KHÔNG ảnh hưởng parser khác.
 *
 * <p>Khối USD của Moraine: Standard Price (Starter→Diamond), Second side price (Front/Back),
 * shipping Standard/Express (zone GB). Point/Markup nằm ở cột meta dùng chung (không theo khối tiền
 * tệ) nên vẫn lấy được. parseDecimal bóc £ € $ ¥ + dấu phẩy nghìn; "Na"/rỗng → null.
 */
@Component
public class MoraineSubDimensionPriceParser {

  private static final Logger log = LoggerFactory.getLogger(MoraineSubDimensionPriceParser.class);
  private static final int HEADER_ROWS = 4;
  private static final String NA = "na";

  /** Đọc toàn bộ dòng giá + định nghĩa zone (từ header). Không đóng reader (do caller mở/đóng). */
  public ParsedPriceSheet parseSheet(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá bán Moraine thiếu dữ liệu (cần > 4 dòng header).");
    }
    // Các dòng header có thể KHÁC độ dài (file Moraine: dòng sub/colName ngắn hơn, cột "Adding"
    // cuối
    // của method phải nhất — Express — nằm NGOÀI độ dài 2 dòng đó). Tính width theo dòng dài nhất
    // rồi
    // ffill KÉO nhãn tới hết width → cột Adding cuối vẫn nhận đúng method/zone (không bị bỏ).
    int width = maxWidth(rows.get(0), rows.get(1), rows.get(2), rows.get(3));
    String[] group = ffill(rows.get(0), width);
    String[] sub = ffill(rows.get(1), width);
    String[] colName = rows.get(2);
    String[] colFill = ffill(rows.get(2), width);
    String[] sub2 = rows.get(3);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    // File 2 khối: group khối USD chứa "USD" → chỉ giữ giá khối USD (phát hiện theo nhãn).
    boolean usdBlock = hasUsdGroup(group);
    List<ColumnDef> columns =
        buildColumns(group, sub, colName, colFill, sub2, width, usdBlock, zoneDefs);

    List<ParsedPriceRow> result = new ArrayList<>();
    for (int i = HEADER_ROWS; i < rows.size(); i++) {
      ParsedPriceRow row = parseRow(rows.get(i), columns, i + 1);
      if (row != null) {
        result.add(row);
      }
    }
    return new ParsedPriceSheet(result, new ArrayList<>(zoneDefs.values()));
  }

  private List<String[]> readAll(Reader reader) {
    List<String[]> rows = new ArrayList<>();
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setIgnoreSurroundingSpaces(true).build();
    try (CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        rows.add(rec.values());
      }
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file giá bán Moraine.", e);
    }
    return rows;
  }

  private static boolean hasUsdGroup(String[] group) {
    for (String g : group) {
      if (clean(g).toLowerCase(Locale.ROOT).contains("usd")) {
        return true;
      }
    }
    return false;
  }

  // ----- Header → column definitions -----

  private List<ColumnDef> buildColumns(
      String[] group,
      String[] sub,
      String[] colName,
      String[] colFill,
      String[] sub2,
      int width,
      boolean usdBlock,
      Map<String, ZoneDef> zoneDefs) {
    List<ColumnDef> defs = new ArrayList<>(width);
    for (int i = 0; i < width; i++) {
      defs.add(
          classify(
              i,
              at(group, i),
              at(sub, i),
              at(colName, i),
              at(colFill, i),
              at(sub2, i),
              usdBlock,
              zoneDefs));
    }
    return defs;
  }

  private ColumnDef classify(
      int i,
      String g,
      String s,
      String c,
      String cFill,
      String s2,
      boolean usdBlock,
      Map<String, ZoneDef> zoneDefs) {
    ColumnDef meta = classifyMeta(i, s, c);
    return meta != null ? meta : classifyPricing(i, g, s, c, cFill, s2, usdBlock, zoneDefs);
  }

  private ColumnDef classifyMeta(int i, String s, String c) {
    String cl = clean(c).toLowerCase(Locale.ROOT);
    Kind k =
        switch (cl) {
          case "category" -> Kind.CATEGORY;
          case "product" -> Kind.PRODUCT;
          case "size name" -> Kind.SIZE;
          case "color" -> Kind.COLOR;
          case "shortcode" -> Kind.SHORTCODE;
          case "location" -> Kind.LOCATION;
          case "point" -> Kind.POINT;
          case "markup rate" -> Kind.MARKUP;
          default -> null;
        };
    if (k != null) {
      return ColumnDef.of(i, k);
    }
    if (cl.startsWith("note") || cl.equals("tax") || "Shipping Group".equalsIgnoreCase(s)) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    return null;
  }

  private ColumnDef classifyPricing(
      int i,
      String g,
      String s,
      String c,
      String cFill,
      String s2,
      boolean usdBlock,
      Map<String, ZoneDef> zoneDefs) {
    String gl = clean(g).toLowerCase(Locale.ROOT);
    if (gl.startsWith("note")) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    // CHỈ lấy cột giá khối USD; bỏ khối GBP. usdBlock=false (file không có "usd") → không lọc.
    if (usdBlock && !gl.contains("usd")) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    String sc = clean(s);
    // Shipping: group chứa "shipping" để bắt "Shipping service (USD)".
    boolean shipping = gl.contains("shipping") || sc.toLowerCase(Locale.ROOT).contains("shipping");
    if (!shipping) {
      if ("Standard Price".equalsIgnoreCase(sc)) {
        TierCode t = tierOf(c);
        return t == null ? ColumnDef.of(i, Kind.IGNORE) : ColumnDef.tier(i, t);
      }
      if (sc.toLowerCase(Locale.ROOT).startsWith("priority")) {
        return ColumnDef.addon(i, AddonType.PRIORITY, isAdding(c));
      }
      if ("Order with Label".equalsIgnoreCase(sc)) {
        return ColumnDef.addon(i, AddonType.ORDER_WITH_LABEL, isAdding(c));
      }
      if ("Second side price".equalsIgnoreCase(sc)) {
        // 1 cột không tên con → FRONT_BACK (đồng nhất rule chung, tránh feeType rỗng).
        String feeType = normalizeFeeType(c);
        return ColumnDef.sideFee(i, feeType.isEmpty() ? "FRONT_BACK" : feeType);
      }
      // contains: khớp cả "ProActive Tracking" lẫn tiền tố vùng "US ProActive Tracking".
      if (sc.toLowerCase(Locale.ROOT).contains("proactive tracking")) {
        return ColumnDef.addon(i, AddonType.PROACTIVE_TRACKING, isAdding(c));
      }
      if (sc.toLowerCase(Locale.ROOT).startsWith("design fee")) {
        return ColumnDef.addon(i, AddonType.DESIGN_FEE, false);
      }
    } else {
      ShippingMethod m = methodOf(sc);
      ZoneParse z = parseZone(cFill);
      if (m != null && z != null) {
        if (z.def() != null && !z.def().members().isEmpty()) {
          zoneDefs.put(z.zoneKey(), z.def());
        }
        return ColumnDef.shipping(i, m, z.zoneKey(), "adding".equalsIgnoreCase(clean(s2)));
      }
    }
    return ColumnDef.of(i, Kind.IGNORE);
  }

  // ----- Data row → ParsedPriceRow -----

  private ParsedPriceRow parseRow(String[] rec, List<ColumnDef> columns, int rowNumber) {
    RowAccumulator acc = new RowAccumulator();
    for (ColumnDef def : columns) {
      apply(def, at(rec, def.index()), acc);
    }
    if (clean(acc.shortcode).isEmpty() || acc.sizeNames().isEmpty()) {
      return null;
    }
    return acc.toRow(rowNumber);
  }

  private void apply(ColumnDef def, String raw, RowAccumulator acc) {
    switch (def.kind()) {
      case CATEGORY -> acc.category = clean(raw);
      case PRODUCT -> acc.product = clean(raw);
      case SIZE -> acc.size = clean(raw);
      case COLOR -> acc.color = clean(raw);
      case SHORTCODE -> acc.shortcode = clean(raw);
      case LOCATION -> acc.location = clean(raw);
      case POINT -> acc.point = parseDecimal(raw);
      case MARKUP -> acc.markupRate = parseDecimal(raw);
      case TAX -> acc.tax = emptyToNull(clean(raw));
      case SHIPPING_GROUP -> acc.putShippingGroup(emptyToNull(clean(raw)));
      case TIER -> acc.tiers.put(def.tier(), parseDecimal(raw));
      case SIDE_FEE -> acc.sideFees.put(def.sideFeeType(), parseDecimal(raw));
      case ADDON -> acc.putAddon(def.addon(), def.adding(), parseDecimal(raw));
      case SHIPPING -> acc.putShipping(def.method(), def.zone(), def.adding(), parseDecimal(raw));
      case IGNORE -> {
        /* bỏ qua */
      }
    }
  }

  // ----- Static helpers (tự chứa, KHÔNG dùng chung parser khác) -----

  /**
   * Forward-fill KÉO tới hết {@code width} (kể cả index vượt độ dài dòng) — để nhãn group/sub/zone
   * phủ cả cột "Adding" cuối khi các dòng header lệch độ dài.
   */
  private static String[] ffill(String[] row, int width) {
    String[] out = new String[width];
    String last = "";
    for (int i = 0; i < width; i++) {
      String v = i < row.length ? clean(row[i]) : "";
      if (!v.isEmpty()) {
        last = v;
      }
      out[i] = last;
    }
    return out;
  }

  private static int maxWidth(String[]... rows) {
    int m = 0;
    for (String[] r : rows) {
      m = Math.max(m, r.length);
    }
    return m;
  }

  private static String at(String[] arr, int i) {
    return (arr != null && i >= 0 && i < arr.length) ? arr[i] : "";
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }

  private static String emptyToNull(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  private static boolean isAdding(String colName) {
    return clean(colName).toLowerCase(Locale.ROOT).contains("adding");
  }

  /** Bóc $ € £ ¥ và dấu phẩy nghìn; "Na"/rỗng → null; hậu tố % → phân số. */
  static BigDecimal parseDecimal(String raw) {
    String t = clean(raw);
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return null;
    }
    t =
        t.replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("¥", "")
            .replace(",", "")
            .trim();
    if (t.isEmpty()) {
      return null;
    }
    boolean percent = t.endsWith("%");
    if (percent) {
      t = t.substring(0, t.length() - 1).trim();
    }
    try {
      BigDecimal v = new BigDecimal(t);
      return percent ? v.movePointLeft(2) : v;
    } catch (NumberFormatException e) {
      log.warn("Moraine: giá trị số không hợp lệ, bỏ qua: '{}'", raw);
      return null;
    }
  }

  static String normalizeFeeType(String colName) {
    String s = clean(colName);
    s = s.replaceAll("(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
    s = s.replaceAll("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$", "");
    s = s.replaceAll("\\(.*?\\)", " ").toUpperCase(Locale.ROOT);
    s = s.replaceAll("[^A-Z0-9]+", "_");
    return s.replaceAll("^_+|_+$", "");
  }

  private static TierCode tierOf(String c) {
    return switch (clean(c).toLowerCase(Locale.ROOT)) {
      case "starter" -> TierCode.STARTER;
      case "bronze" -> TierCode.BRONZE;
      case "silver" -> TierCode.SILVER;
      case "gold" -> TierCode.GOLD;
      case "platium", "platinum" -> TierCode.PLATINUM;
      case "diamond" -> TierCode.DIAMOND;
      default -> null;
    };
  }

  static ShippingMethod methodOf(String sub) {
    String s = clean(sub).toLowerCase(Locale.ROOT);
    s = s.replaceAll("(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
    s = s.replaceAll("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$", "");
    s = s.trim();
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

  private static final Pattern COUNTRY_CODE = Pattern.compile("[A-Za-z]{2}");

  private static ZoneParse parseZone(String colName) {
    String txt = clean(colName);
    if (txt.isEmpty()) {
      return null;
    }
    String base = stripVersion(txt);
    String low = base.toLowerCase(Locale.ROOT);
    if (low.startsWith("us state")) {
      List<String> members = extractParenCodes(base);
      return new ZoneParse(
          ShippingZones.US_STATE, new ZoneDef(ShippingZones.US_STATE, ZoneKind.US_STATE, members));
    }
    if (low.startsWith("ww")) {
      return new ZoneParse(ShippingZones.WW, null);
    }
    List<String> tokens = splitCsv(base);
    if (!tokens.isEmpty()) {
      if (tokens.stream().allMatch(t -> t.toLowerCase(Locale.ROOT).startsWith("us-"))) {
        List<String> members =
            tokens.stream().map(t -> t.substring(3).toUpperCase(Locale.ROOT)).toList();
        return new ZoneParse(
            ShippingZones.US_STATE,
            new ZoneDef(ShippingZones.US_STATE, ZoneKind.US_STATE, members));
      }
      if (tokens.size() == 1 && tokens.get(0).equalsIgnoreCase(ShippingZones.US)) {
        return new ZoneParse(ShippingZones.US, null);
      }
      if (tokens.stream().allMatch(t -> COUNTRY_CODE.matcher(t).matches())) {
        List<String> members =
            tokens.stream().map(t -> t.toUpperCase(Locale.ROOT)).sorted().toList();
        String key = "C_" + String.join("_", members);
        return new ZoneParse(key, new ZoneDef(key, ZoneKind.COUNTRY, members));
      }
    }
    if (low.equals("us")) {
      return new ZoneParse(ShippingZones.US, null);
    }
    return null;
  }

  private static String stripVersion(String s) {
    String r = s;
    r = r.replaceAll("(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
    r = r.replaceAll("\\s*\\([\\d.\\s]+\\)\\s*$", "");
    r = r.replaceAll("\\s*-\\s*[\\d.]+\\s*$", "");
    r = r.replaceAll("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$", "");
    return r.trim();
  }

  private static List<String> extractParenCodes(String base) {
    List<String> out = new ArrayList<>();
    int o = base.indexOf('(');
    int c = o >= 0 ? base.indexOf(')', o + 1) : -1;
    if (o < 0 || c <= o) {
      return out;
    }
    for (String tok : base.substring(o + 1, c).split(",")) {
      String t = clean(tok);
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
    for (String tok : s.split(",")) {
      String t = clean(tok);
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }

  private record ZoneParse(String zoneKey, ZoneDef def) {}

  // ----- Internal types -----

  private enum Kind {
    CATEGORY,
    PRODUCT,
    SIZE,
    COLOR,
    SHORTCODE,
    LOCATION,
    POINT,
    MARKUP,
    TAX,
    SHIPPING_GROUP,
    TIER,
    SIDE_FEE,
    ADDON,
    SHIPPING,
    IGNORE
  }

  private record ColumnDef(
      int index,
      Kind kind,
      TierCode tier,
      String sideFeeType,
      AddonType addon,
      boolean adding,
      ShippingMethod method,
      String zone) {

    static ColumnDef of(int i, Kind k) {
      return new ColumnDef(i, k, null, null, null, false, null, null);
    }

    static ColumnDef tier(int i, TierCode t) {
      return new ColumnDef(i, Kind.TIER, t, null, null, false, null, null);
    }

    static ColumnDef sideFee(int i, String type) {
      return new ColumnDef(i, Kind.SIDE_FEE, null, type, null, false, null, null);
    }

    static ColumnDef addon(int i, AddonType a, boolean adding) {
      return new ColumnDef(i, Kind.ADDON, null, null, a, adding, null, null);
    }

    static ColumnDef shipping(int i, ShippingMethod m, String zoneKey, boolean adding) {
      return new ColumnDef(i, Kind.SHIPPING, null, null, null, adding, m, zoneKey);
    }
  }

  private static final class RowAccumulator {
    private String category;
    private String product;
    private String size = "";
    private String color;
    private String shortcode;
    private String location;
    private BigDecimal point;
    private BigDecimal markupRate;
    private String tax;
    private String shippingGroup;
    private final Map<TierCode, BigDecimal> tiers = new EnumMap<>(TierCode.class);
    private final Map<String, BigDecimal> sideFees = new LinkedHashMap<>();
    private final Map<AddonType, BigDecimal[]> addons = new EnumMap<>(AddonType.class);
    private final Map<String, BigDecimal[]> shipping = new LinkedHashMap<>();

    void putShippingGroup(String v) {
      if (v != null) {
        shippingGroup = v;
      }
    }

    void putAddon(AddonType type, boolean adding, BigDecimal value) {
      BigDecimal[] pair = addons.computeIfAbsent(type, k -> new BigDecimal[2]);
      setPair(pair, adding, value);
    }

    void putShipping(ShippingMethod m, String zoneKey, boolean adding, BigDecimal value) {
      BigDecimal[] pair = shipping.computeIfAbsent(m + "|" + zoneKey, k -> new BigDecimal[2]);
      setPair(pair, adding, value);
    }

    private static void setPair(BigDecimal[] pair, boolean adding, BigDecimal value) {
      int idx = adding ? 1 : 0;
      if (value != null) {
        pair[idx] = value;
      }
    }

    List<String> sizeNames() {
      List<String> out = new ArrayList<>();
      for (String s : size.split(",")) {
        String t = s.trim();
        if (!t.isEmpty()) {
          out.add(t);
        }
      }
      return out;
    }

    ParsedPriceRow toRow(int rowNumber) {
      List<AddonValue> addonList = new ArrayList<>();
      addons.forEach(
          (type, p) -> {
            if (p[0] != null || p[1] != null) {
              addonList.add(new AddonValue(type, p[0], p[1]));
            }
          });
      List<ShippingValue> shipList = new ArrayList<>();
      shipping.forEach(
          (key, p) -> {
            if (p[0] != null || p[1] != null) {
              String[] mz = key.split("\\|", 2);
              shipList.add(new ShippingValue(ShippingMethod.valueOf(mz[0]), mz[1], p[0], p[1]));
            }
          });
      return new ParsedPriceRow(
          rowNumber,
          category,
          product,
          sizeNames(),
          color,
          shortcode,
          location,
          point,
          markupRate,
          tax,
          shippingGroup,
          new EnumMap<>(tiers),
          new LinkedHashMap<>(sideFees),
          addonList,
          shipList);
    }
  }
}
