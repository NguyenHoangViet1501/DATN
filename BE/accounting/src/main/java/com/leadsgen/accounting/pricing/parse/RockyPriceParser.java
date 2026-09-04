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
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parser RIÊNG cho Rocky (Print Logistics / Print Logistics UK) — nhiều bản giá theo NGÀY trong
 * cùng file: tier "Standard Price 27.2.26", shipping "PL (12.2.26)" / "PL (13.4.26)"... KHÔNG dùng
 * chung {@code PriceSheetParser} (chuẩn 6 xưởng) để cách ly hoàn toàn. Tự chứa mọi helper.
 *
 * <p>Quy tắc chọn giá khi 1 key (tier-code, hoặc method|zone) có NHIỀU bản: lấy bản "mới nhất áp
 * dụng tới hôm nay" theo hạng:
 *
 * <ul>
 *   <li>baseline (không ngày, không "update") = thấp nhất;
 *   <li>có ngày D với D ≤ hôm nay = theo D (ngày lớn hơn thắng);
 *   <li>chữ "update" (không ngày) = cao nhất;
 *   <li>ngày D &gt; hôm nay (tương lai) = BỎ (chưa hiệu lực).
 * </ul>
 *
 * Hoà hạng → cột phải nhất. "Hôm nay" lấy từ {@link Clock} (tiêm để test tất định).
 *
 * <p>File Rocky chứa cả tag "Rocky" lẫn "Rocky UK" (2 location khác name) — GIỮ NGUYÊN label, không
 * gộp; downstream resolve mỗi tag về location riêng.
 */
@Component
public class RockyPriceParser {

  private static final Logger log = LoggerFactory.getLogger(RockyPriceParser.class);
  private static final int HEADER_ROWS = 4;
  private static final String NA = "na";
  private static final long BASELINE_RANK = Long.MIN_VALUE;
  private static final long UPDATE_RANK = Long.MAX_VALUE;

  private final Clock clock;

  /** Bean mặc định: đồng hồ hệ thống. */
  public RockyPriceParser() {
    this(Clock.systemDefaultZone());
  }

  /** Cho test: tiêm đồng hồ cố định. */
  RockyPriceParser(Clock clock) {
    this.clock = clock;
  }

  public ParsedPriceSheet parseSheet(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá bán Rocky thiếu dữ liệu (cần > 4 dòng header).");
    }
    LocalDate today = LocalDate.now(clock);
    String[] group = ffill(rows.get(0));
    String[] sub = ffill(rows.get(1));
    String[] colName = rows.get(2);
    String[] colFill = ffill(colName);
    String[] sub2 = rows.get(3);
    int width = maxWidth(group, sub, colName, colFill, sub2);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    List<ColumnDef> columns =
        buildColumns(group, sub, colName, colFill, sub2, width, today, zoneDefs);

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
      throw new PriceImportException("Không đọc được file giá bán Rocky.", e);
    }
    return rows;
  }

  // ----- Header → column definitions -----

  private List<ColumnDef> buildColumns(
      String[] group,
      String[] sub,
      String[] colName,
      String[] colFill,
      String[] sub2,
      int width,
      LocalDate today,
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
              today,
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
      LocalDate today,
      Map<String, ZoneDef> zoneDefs) {
    ColumnDef meta = classifyMeta(i, s, c);
    return meta != null ? meta : classifyPricing(i, g, s, c, cFill, s2, today, zoneDefs);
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
      LocalDate today,
      Map<String, ZoneDef> zoneDefs) {
    if (clean(g).toLowerCase(Locale.ROOT).startsWith("note")) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    String sc = clean(s);
    boolean shipping =
        "Shipping service".equalsIgnoreCase(clean(g))
            || sc.toLowerCase(Locale.ROOT).contains("shipping");
    if (!shipping) {
      // Tier: gom "Standard Price" + "Standard Price 27.2.26" → cùng tier-code, chọn theo ngày.
      if (sc.toLowerCase(Locale.ROOT).startsWith("standard price")) {
        TierCode t = tierOf(c);
        if (t == null) {
          return ColumnDef.of(i, Kind.IGNORE);
        }
        Long rank = versionRank(sc, today); // ngày nằm ở SUB
        return rank == null ? ColumnDef.of(i, Kind.IGNORE) : ColumnDef.tier(i, t, rank);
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
    } else {
      ShippingMethod m = methodOf(sc);
      ZoneParse z = parseZone(cFill);
      if (m != null && z != null) {
        Long rank = versionRank(cFill, today); // ngày nằm ở COL-NAME zone
        if (rank == null) {
          return ColumnDef.of(i, Kind.IGNORE); // bản tương lai → bỏ
        }
        if (z.def() != null && !z.def().members().isEmpty()) {
          zoneDefs.put(z.zoneKey(), z.def());
        }
        return ColumnDef.shipping(i, m, z.zoneKey(), "adding".equalsIgnoreCase(clean(s2)), rank);
      }
    }
    return ColumnDef.of(i, Kind.IGNORE);
  }

  /**
   * Hạng "bản mới nhất tới hôm nay". null = bản tương lai (D &gt; hôm nay) → bỏ. baseline = {@link
   * #BASELINE_RANK}; "update" = {@link #UPDATE_RANK}; có ngày ≤ hôm nay = epochDay.
   */
  private static Long versionRank(String header, LocalDate today) {
    String low = clean(header).toLowerCase(Locale.ROOT);
    if (low.contains("update")) {
      return UPDATE_RANK;
    }
    LocalDate d = findDate(header);
    if (d == null) {
      return BASELINE_RANK;
    }
    return d.isAfter(today) ? null : d.toEpochDay();
  }

  private static final Pattern DATE = Pattern.compile("(\\d{1,2})\\.(\\d{1,2})\\.(\\d{2})");

  /**
   * Tách ngày "d.M.yy" (2 số năm → 20xx) trong chuỗi header. Sai format → null (coi như không
   * ngày).
   */
  private static LocalDate findDate(String s) {
    Matcher m = DATE.matcher(clean(s));
    if (!m.find()) {
      return null;
    }
    try {
      int day = Integer.parseInt(m.group(1));
      int month = Integer.parseInt(m.group(2));
      int year = 2000 + Integer.parseInt(m.group(3));
      return LocalDate.of(year, month, day);
    } catch (RuntimeException e) {
      log.warn("Rocky: ngày header không hợp lệ, coi như không ngày: '{}'", s);
      return null;
    }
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
      case LOCATION -> acc.location = clean(raw); // giữ nguyên "Rocky" / "Rocky UK"
      case POINT -> acc.point = parseDecimal(raw);
      case MARKUP -> acc.markupRate = parseDecimal(raw);
      case TAX -> acc.tax = emptyToNull(clean(raw));
      case SHIPPING_GROUP -> acc.putShippingGroup(emptyToNull(clean(raw)));
      case TIER -> acc.putTier(def.tier(), parseDecimal(raw), def.rank());
      case SIDE_FEE -> acc.sideFees.put(def.sideFeeType(), parseDecimal(raw));
      case ADDON -> acc.putAddon(def.addon(), def.adding(), parseDecimal(raw));
      case SHIPPING ->
          acc.putShipping(def.method(), def.zone(), def.adding(), parseDecimal(raw), def.rank());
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
      log.warn("Rocky: giá trị số không hợp lệ, bỏ qua: '{}'", raw);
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

  /**
   * Bỏ hậu tố version: "(d.M.yy)", "- d.M.yy", "(...)" số, "- Update"/"(Update)" để ra tên zone.
   */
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
      String zone,
      long rank) {

    static ColumnDef of(int i, Kind k) {
      return new ColumnDef(i, k, null, null, null, false, null, null, 0L);
    }

    static ColumnDef tier(int i, TierCode t, long rank) {
      return new ColumnDef(i, Kind.TIER, t, null, null, false, null, null, rank);
    }

    static ColumnDef sideFee(int i, String type) {
      return new ColumnDef(i, Kind.SIDE_FEE, null, type, null, false, null, null, 0L);
    }

    static ColumnDef addon(int i, String a, boolean adding) {
      return new ColumnDef(i, Kind.ADDON, null, null, a, adding, null, null, 0L);
    }

    static ColumnDef shipping(int i, ShippingMethod m, String zoneKey, boolean adding, long rank) {
      return new ColumnDef(i, Kind.SHIPPING, null, null, null, adding, m, zoneKey, rank);
    }
  }

  /** Tích luỹ 1 dòng; tier & shipping CHỌN bản hạng cao nhất (mới nhất tới hôm nay). */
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
    private final Map<TierCode, Long> tierRank = new EnumMap<>(TierCode.class);
    private final Map<String, BigDecimal> sideFees = new LinkedHashMap<>();
    private final Map<String, BigDecimal[]> addons = new LinkedHashMap<>();
    private final Map<String, BigDecimal[]> shipping = new LinkedHashMap<>();
    private final Map<String, Long> shipRank = new HashMap<>();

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

    /** Tier: giữ giá của bản hạng cao nhất (≥ để bản phải-nhất cùng hạng thắng). */
    void putTier(TierCode code, BigDecimal value, long rank) {
      Long cur = tierRank.get(code);
      if (cur == null || rank >= cur) {
        tiers.put(code, value);
        tierRank.put(code, rank);
      }
    }

    /**
     * Shipping: hạng cao hơn (bản mới hơn) → reset cặp 1st/adding của bản đó; cùng hạng → điền slot
     * còn lại; hạng thấp hơn → bỏ. (1st luôn đứng trước Adding trong header nên reset rồi điền
     * đúng.)
     */
    void putShipping(
        ShippingMethod m, String zoneKey, boolean adding, BigDecimal value, long rank) {
      String key = m + "|" + zoneKey;
      int idx = adding ? 1 : 0;
      Long best = shipRank.get(key);
      if (best == null || rank > best) {
        BigDecimal[] pair = new BigDecimal[2];
        pair[idx] = value;
        shipping.put(key, pair);
        shipRank.put(key, rank);
      } else if (rank == best) {
        shipping.get(key)[idx] = value;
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
