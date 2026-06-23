package com.leadsgen.accounting.pricing.merged.parse;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Parse file "giá đầy đủ" (MERGED) — format MỚI, khác file giá cũ: 3 tầng header (dòng 0 = index
 * rác; dòng 1 = nhóm method ship Economy/Standard/Express/Priority; dòng 2 = TÊN cột), định danh
 * bằng SKU chi tiết, ship theo TỪNG NƯỚC (tên cột chứa mã nước + "Shipping fee"/"Addition"). Đọc
 * HEADER ĐỘNG theo tên cột (không hardcode index) để chịu lệch cột. "Na"/rỗng → null.
 */
@Component
public class MergedPriceParser {

  private static final Logger log = LoggerFactory.getLogger(MergedPriceParser.class);
  private static final int HEADER_ROWS = 3;
  private static final String NA = "na";

  /** Mã bang Mỹ (đi với "US State") — để phân biệt zone US_STATE với nhóm nước thường. */
  private static final Set<String> US_STATE_CODES =
      Set.of("AK", "HI", "PR", "AA", "AE", "AP", "AS", "GU", "PW", "VI", "MP");

  /** Parse toàn bộ file. */
  public ParsedMergedSheet parse(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá đầy đủ thiếu dữ liệu (cần > 3 dòng header).");
    }
    String[] methodGroup =
        ffill(rows.get(1)); // nhóm method ship (Economy/Standard/Express/Priority)
    String[] colName = rows.get(2);
    int width = Math.max(methodGroup.length, colName.length);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    List<ColumnDef> columns = new ArrayList<>(width);
    for (int i = 0; i < width; i++) {
      columns.add(classify(at(colName, i), at(methodGroup, i), zoneDefs));
    }

    List<ParsedMergedRow> result = new ArrayList<>();
    for (int i = HEADER_ROWS; i < rows.size(); i++) {
      ParsedMergedRow row = parseRow(rows.get(i), columns, i + 1);
      if (row != null) {
        result.add(row);
      }
    }
    if (result.isEmpty()) {
      throw new PriceImportException("File giá đầy đủ không có dòng hợp lệ (thiếu cột SKU?).");
    }
    return new ParsedMergedSheet(result, new ArrayList<>(zoneDefs.values()));
  }

  private List<String[]> readAll(Reader reader) {
    List<String[]> rows = new ArrayList<>();
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setIgnoreSurroundingSpaces(true).build();
    try (CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        rows.add(rec.values());
      }
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file giá đầy đủ.", e);
    }
    return rows;
  }

  // ----- Header → column definition -----

  private ColumnDef classify(String name, String methodGroup, Map<String, ZoneDef> zoneDefs) {
    String head = firstLine(name).toLowerCase(Locale.ROOT);
    if (head.isEmpty()) {
      return ColumnDef.ignore();
    }
    Kind meta =
        switch (head) {
          case "sku" -> Kind.SKU;
          case "product name", "product" -> Kind.PRODUCT;
          case "catergory", "category" -> Kind.CATEGORY;
          case "color" -> Kind.COLOR;
          case "size", "size name" -> Kind.SIZE;
          case "location" -> Kind.LOCATION;
          case "shipping group" -> Kind.SHIPPING_GROUP;
          case "point" -> Kind.POINT;
          default -> null;
        };
    if (meta != null) {
      return ColumnDef.of(meta);
    }
    TierCode tier = tierOf(head);
    if (tier != null) {
      return ColumnDef.tier(tier);
    }
    if (head.contains("2nd printing side") || head.contains("second side")) {
      return ColumnDef.sideFee("FRONT_BACK");
    }
    if (head.contains("design fee")) {
      return ColumnDef.addon(AddonType.DESIGN_FEE);
    }
    if (head.contains("sleeve printing")) {
      return ColumnDef.addon(AddonType.SLEEVE_PRINTING);
    }
    if (head.contains("5k stiches") || head.contains("5k stitches")) {
      return ColumnDef.addon(AddonType.EMBROIDERY_5K);
    }
    // Cột ship: tên có "shipping fee" (1st) hoặc "addition/adding shipping fee" (adding).
    if (head.contains("shipping fee")) {
      return classifyShipping(head, methodGroup, zoneDefs);
    }
    return ColumnDef.ignore();
  }

  /** Cột ship: method từ tên (ưu tiên) hoặc nhóm; zone từ phần mã nước đầu tên. null → IGNORE. */
  private ColumnDef classifyShipping(
      String head, String methodGroup, Map<String, ZoneDef> zoneDefs) {
    boolean adding = head.contains("addition") || head.contains("adding");
    ShippingMethod method = methodOfName(head);
    if (method == null) {
      method = methodOfGroup(methodGroup);
    }
    if (method == null) {
      return ColumnDef.ignore();
    }
    ZoneParse z = zoneOf(head);
    if (z == null) {
      return ColumnDef.ignore();
    }
    if (z.def() != null && !z.def().members().isEmpty()) {
      zoneDefs.put(z.zoneKey(), z.def());
    }
    return ColumnDef.shipping(method, z.zoneKey(), adding);
  }

  // ----- Data row → ParsedMergedRow -----

  private ParsedMergedRow parseRow(String[] rec, List<ColumnDef> columns, int rowNumber) {
    Acc acc = new Acc();
    for (int i = 0; i < columns.size(); i++) {
      apply(columns.get(i), at(rec, i), acc);
    }
    if (clean(acc.sku).isEmpty()) {
      return null; // thiếu SKU → bỏ
    }
    return acc.toRow(rowNumber);
  }

  private void apply(ColumnDef def, String raw, Acc acc) {
    switch (def.kind()) {
      case SKU -> acc.sku = clean(raw);
      case PRODUCT -> acc.product = clean(raw);
      case CATEGORY -> acc.category = clean(raw);
      case COLOR -> acc.color = clean(raw);
      case SIZE -> acc.size = clean(raw);
      case LOCATION -> {
        String v = clean(raw);
        if (!v.isEmpty()) {
          acc.location = v; // 2 cột "Location" — giữ giá trị non-empty
        }
      }
      case SHIPPING_GROUP -> acc.shippingGroup = emptyToNull(clean(raw));
      case POINT -> acc.point = parseDecimal(raw);
      case TIER -> acc.tiers.put(def.tier(), parseDecimal(raw));
      case SIDE_FEE -> acc.sideFees.put(def.sideFeeType(), parseDecimal(raw));
      case ADDON -> acc.putAddon(def.addon(), parseDecimal(raw));
      case SHIPPING -> acc.putShipping(def.method(), def.zone(), def.adding(), parseDecimal(raw));
      case IGNORE -> {
        /* bỏ qua */
      }
    }
  }

  // ----- Zone / method helpers -----

  /**
   * Method từ TÊN cột (vd "GB Express Shipping fee" dù nằm ngoài vùng Express). null nếu không có.
   */
  private static ShippingMethod methodOfName(String head) {
    if (head.contains("priority express")) {
      return ShippingMethod.PRIORITY_EXPRESS;
    }
    if (head.contains("express")) {
      return ShippingMethod.EXPRESS;
    }
    if (head.contains("economy")) {
      return ShippingMethod.ECONOMY;
    }
    if (head.contains("standard") || head.contains("ground")) {
      return ShippingMethod.STANDARD;
    }
    return null;
  }

  /** Method từ nhóm header (dòng 1: Economy/Standard/Express/Priority). */
  private static ShippingMethod methodOfGroup(String group) {
    String g = clean(group).toLowerCase(Locale.ROOT);
    if (g.contains("priority")) {
      return ShippingMethod.PRIORITY_EXPRESS;
    }
    if (g.contains("express")) {
      return ShippingMethod.EXPRESS;
    }
    if (g.contains("economy")) {
      return ShippingMethod.ECONOMY;
    }
    if (g.contains("standard")) {
      return ShippingMethod.STANDARD;
    }
    return null;
  }

  /**
   * Tách zone từ tên cột ship: lấy phần mã nước ĐẦU tên (trước từ mô tả method/fee đầu tiên). Vd
   * "AK,HI,PR Shipping fee" → US_STATE[AK,HI,PR]; "GB Express Shipping fee" → C_GB; "DK,FI,SE,...
   * Shipping fee" → C_BE_BG_...; "US ..." → US; "WW ..." → WW.
   */
  private static ZoneParse zoneOf(String head) {
    String zoneStr = cutAtMarker(head).trim();
    String low = zoneStr.toLowerCase(Locale.ROOT);
    if (low.startsWith("state")) {
      zoneStr = zoneStr.substring(5).trim();
      low = zoneStr.toLowerCase(Locale.ROOT);
    }
    if (zoneStr.isEmpty() || low.equals("us")) {
      return new ZoneParse(ShippingZones.US, null);
    }
    if (low.equals("ww")) {
      return new ZoneParse(ShippingZones.WW, null);
    }
    List<String> tokens = new ArrayList<>();
    for (String tok : zoneStr.split(",")) {
      String t = tok.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
      if (t.length() == 2) {
        tokens.add(t);
      }
    }
    if (tokens.isEmpty()) {
      return null;
    }
    if (tokens.stream().allMatch(US_STATE_CODES::contains)) {
      return new ZoneParse(
          ShippingZones.US_STATE, new ZoneDef(ShippingZones.US_STATE, ZoneKind.US_STATE, tokens));
    }
    List<String> sorted = tokens.stream().sorted().toList();
    String key = "C_" + String.join("_", sorted);
    return new ZoneParse(key, new ZoneDef(key, ZoneKind.COUNTRY, sorted));
  }

  /** Cắt tên cột tại từ mô tả đầu tiên → còn lại phần mã nước/zone ở đầu. */
  private static String cutAtMarker(String head) {
    int cut = head.length();
    for (String m :
        new String[] {
          "shipping",
          "addition",
          "adding",
          "priority",
          "express",
          "economy",
          "standard",
          "ground",
          "fee",
          "item"
        }) {
      int idx = head.indexOf(m);
      if (idx >= 0 && idx < cut) {
        cut = idx;
      }
    }
    return head.substring(0, cut);
  }

  // ----- Static helpers -----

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

  private static String at(String[] arr, int i) {
    return (arr != null && i >= 0 && i < arr.length) ? arr[i] : "";
  }

  private static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }

  private static String firstLine(String s) {
    String c = clean(s);
    int nl = c.indexOf('\n');
    return nl < 0 ? c : c.substring(0, nl).trim();
  }

  private static String emptyToNull(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  private static TierCode tierOf(String head) {
    String w = head.split("[\\s/]")[0];
    return switch (w) {
      case "starter" -> TierCode.STARTER;
      case "bronze" -> TierCode.BRONZE;
      case "silver" -> TierCode.SILVER;
      case "gold" -> TierCode.GOLD;
      case "platium", "platinum" -> TierCode.PLATINUM;
      case "diamond" -> TierCode.DIAMOND;
      default -> null;
    };
  }

  static BigDecimal parseDecimal(String raw) {
    String t = clean(raw);
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return null;
    }
    t = t.replace("$", "").replace(",", "").trim();
    if (t.isEmpty()) {
      return null;
    }
    try {
      return new BigDecimal(t);
    } catch (NumberFormatException e) {
      log.warn("Giá trị số không hợp lệ, bỏ qua: '{}'", raw);
      return null;
    }
  }

  private record ZoneParse(String zoneKey, ZoneDef def) {}

  private enum Kind {
    SKU,
    PRODUCT,
    CATEGORY,
    COLOR,
    SIZE,
    LOCATION,
    SHIPPING_GROUP,
    POINT,
    TIER,
    SIDE_FEE,
    ADDON,
    SHIPPING,
    IGNORE
  }

  private record ColumnDef(
      Kind kind,
      TierCode tier,
      String sideFeeType,
      AddonType addon,
      boolean adding,
      ShippingMethod method,
      String zone) {

    static ColumnDef ignore() {
      return new ColumnDef(Kind.IGNORE, null, null, null, false, null, null);
    }

    static ColumnDef of(Kind k) {
      return new ColumnDef(k, null, null, null, false, null, null);
    }

    static ColumnDef tier(TierCode t) {
      return new ColumnDef(Kind.TIER, t, null, null, false, null, null);
    }

    static ColumnDef sideFee(String type) {
      return new ColumnDef(Kind.SIDE_FEE, null, type, null, false, null, null);
    }

    static ColumnDef addon(AddonType a) {
      return new ColumnDef(Kind.ADDON, null, null, a, false, null, null);
    }

    static ColumnDef shipping(ShippingMethod m, String zoneKey, boolean adding) {
      return new ColumnDef(Kind.SHIPPING, null, null, null, adding, m, zoneKey);
    }
  }

  /** Tích luỹ giá trị 1 dòng (mutable nội bộ) → xuất {@link ParsedMergedRow} bất biến. */
  private static final class Acc {
    private String sku;
    private String product;
    private String category;
    private String color;
    private String size;
    private String location;
    private String shippingGroup;
    private BigDecimal point;
    private final Map<TierCode, BigDecimal> tiers = new EnumMap<>(TierCode.class);
    private final Map<String, BigDecimal> sideFees = new LinkedHashMap<>();
    private final Map<AddonType, BigDecimal[]> addons = new EnumMap<>(AddonType.class);
    private final Map<String, BigDecimal[]> shipping = new LinkedHashMap<>();

    void putAddon(AddonType type, BigDecimal value) {
      BigDecimal[] pair = addons.computeIfAbsent(type, k -> new BigDecimal[2]);
      if (value != null) {
        pair[0] = value; // addon dạng đơn giá trị (1st)
      }
    }

    void putShipping(ShippingMethod m, String zoneKey, boolean adding, BigDecimal value) {
      BigDecimal[] pair = shipping.computeIfAbsent(m + "|" + zoneKey, k -> new BigDecimal[2]);
      if (value != null) {
        pair[adding ? 1 : 0] = value;
      }
    }

    ParsedMergedRow toRow(int rowNumber) {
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
      return new ParsedMergedRow(
          rowNumber,
          sku,
          product,
          category,
          color,
          size,
          location,
          shippingGroup,
          point,
          new EnumMap<>(tiers),
          new LinkedHashMap<>(sideFees),
          addonList,
          shipList);
    }
  }
}
