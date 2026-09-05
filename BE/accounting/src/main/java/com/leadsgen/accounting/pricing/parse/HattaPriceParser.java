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
 * Parser RIÊNG cho Hatta (Textildruck EU) — file 2 khối tiền tệ €→$. Khác Snowdon: khối USD KHÔNG
 * đánh dấu "usd" ở group (shipping USD đổi group thành "Shipping fee"; Second side USD không có dấu
 * hiệu). USD chỉ đánh dấu ở SUB của tier ("Standard Price (USD rate 1.2)"). Vì vậy dùng CẮT THEO VỊ
 * TRÍ: tìm cột đầu tiên có "usd" (group hoặc sub) → chỉ giữ cột giá TỪ ĐÓ trở đi, bỏ khối € bên
 * trái.
 *
 * <p>Hệ quả: chỉ lưu phần có trong khối USD (tier USD, Front/Back USD, Standard shipping EU USD).
 * Các mục chỉ có ở khối € (Priority/Order with Label/Sleeve/Neck/Design fee, US/WW &
 * Economy/Express) KHÔNG được lưu — đúng yêu cầu "chỉ lấy giá USD". KHÔNG dùng chung {@code
 * PriceSheetParser}.
 */
@Component
public class HattaPriceParser {

  private static final Logger log = LoggerFactory.getLogger(HattaPriceParser.class);
  private static final int HEADER_ROWS = 4;
  private static final String NA = "na";

  public ParsedPriceSheet parseSheet(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá bán Hatta thiếu dữ liệu (cần > 4 dòng header).");
    }
    String[] group = ffill(rows.get(0));
    String[] sub = ffill(rows.get(1));
    String[] colName = rows.get(2);
    String[] colFill = ffill(colName);
    String[] sub2 = rows.get(3);
    int width = maxWidth(group, sub, colName, colFill, sub2);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    // Cột bắt đầu khối USD = cột đầu tiên có "usd" ở group/sub (vd sub "Standard Price (USD rate
    // 1.2)").
    // -1 = không có khối USD → không cắt (giữ nguyên). Cột giá TRƯỚC mốc này (khối €) sẽ bị bỏ.
    int usdStart = usdBlockStart(group, sub, width);
    List<ColumnDef> columns =
        buildColumns(group, sub, colName, colFill, sub2, width, usdStart, zoneDefs);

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
      throw new PriceImportException("Không đọc được file giá bán Hatta.", e);
    }
    return rows;
  }

  private static int usdBlockStart(String[] group, String[] sub, int width) {
    for (int i = 0; i < width; i++) {
      if (at(group, i).toLowerCase(Locale.ROOT).contains("usd")
          || at(sub, i).toLowerCase(Locale.ROOT).contains("usd")) {
        return i;
      }
    }
    return -1;
  }

  // ----- Header → column definitions -----

  private List<ColumnDef> buildColumns(
      String[] group,
      String[] sub,
      String[] colName,
      String[] colFill,
      String[] sub2,
      int width,
      int usdStart,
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
              usdStart,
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
      int usdStart,
      Map<String, ZoneDef> zoneDefs) {
    ColumnDef meta = classifyMeta(i, s, c);
    return meta != null ? meta : classifyPricing(i, g, s, c, cFill, s2, usdStart, zoneDefs);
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
      int usdStart,
      Map<String, ZoneDef> zoneDefs) {
    String gl = clean(g).toLowerCase(Locale.ROOT);
    if (gl.startsWith("note")) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    // Cắt theo vị trí: cột giá thuộc khối € (trước mốc USD) → bỏ; chỉ giữ cột từ khối USD trở đi.
    if (usdStart >= 0 && i < usdStart) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    String sc = clean(s);
    // Shipping: group chứa "shipping" để bắt cả "Shipping service" lẫn "Shipping fee" (USD Hatta).
    boolean shipping = gl.contains("shipping") || sc.toLowerCase(Locale.ROOT).contains("shipping");
    if (!shipping) {
      // Tier: "Standard Price (USD rate 1.2)" → startsWith.
      if (sc.toLowerCase(Locale.ROOT).startsWith("standard price")) {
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
        return ColumnDef.sideFee(i, normalizeFeeType(c));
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

  // ----- Static helpers (tự chứa) -----

  private static String[] ffill(String[] row) {
    String[] out = new String[row.length];
    String last = "";
    for (int i = 0; i < row.length; i++) {
      String v = clean(row[i]);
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

  /** Bóc $ € £ ¥ và dấu phẩy; "Na"/rỗng → null; hậu tố % → phân số. */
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
      log.warn("Hatta: giá trị số không hợp lệ, bỏ qua: '{}'", raw);
      return null;
    }
  }

  static String normalizeFeeType(String colName) {
    String s = clean(colName);
    s =
        s.replaceAll(
            "(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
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
    s =
        s.replaceAll(
            "(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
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
    r =
        r.replaceAll(
            "(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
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
      String addon,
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

    static ColumnDef addon(int i, String a, boolean adding) {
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
    private final Map<String, BigDecimal[]> addons = new LinkedHashMap<>();
    private final Map<String, BigDecimal[]> shipping = new LinkedHashMap<>();

    void putShippingGroup(String v) {
      if (v != null) {
        shippingGroup = v;
      }
    }

    void putAddon(String type, boolean adding, BigDecimal value) {
      BigDecimal[] pair = addons.computeIfAbsent(type, k -> new BigDecimal[2]);
      int idx = adding ? 1 : 0;
      if (value != null) {
        pair[idx] = value;
      }
    }

    void putShipping(ShippingMethod m, String zoneKey, boolean adding, BigDecimal value) {
      BigDecimal[] pair = shipping.computeIfAbsent(m + "|" + zoneKey, k -> new BigDecimal[2]);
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
