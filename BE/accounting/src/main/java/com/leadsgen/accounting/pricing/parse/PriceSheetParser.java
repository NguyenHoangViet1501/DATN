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
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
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
 * Parse file "Giá bán" (CSV, header 4 tầng, merged cell). Đọc HEADER ĐỘNG: phân loại từng cột theo
 * nhãn group/sub-group thay vì hardcode index → chạy được cho mọi nhà cung cấp dù bộ cột khác nhau
 * (vd Second side price: Matterhorn 5 cột, Sierra 9 cột). "Na"/rỗng → null. Cột shipping trùng theo
 * mốc ngày → giữ giá trị non-null bên phải nhất (mới nhất).
 */
@Component
public class PriceSheetParser {

  private static final Logger log = LoggerFactory.getLogger(PriceSheetParser.class);
  private static final int HEADER_ROWS = 4;
  private static final String NA = "na";
  private static final String ADDITIONAL_SERVICE_GROUP = "Additional Service";

  /** Đọc dòng giá (back-compat); zone defs bỏ qua. */
  public List<ParsedPriceRow> parse(Reader reader) {
    return parseSheet(reader).rows();
  }

  /** Đọc toàn bộ dòng giá + định nghĩa zone (từ header). Không đóng reader (do caller mở/đóng). */
  public ParsedPriceSheet parseSheet(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File giá bán thiếu dữ liệu (cần > 4 dòng header).");
    }
    String[] group = ffill(rows.get(0));
    String[] sub = ffill(rows.get(1));
    String[] colName = rows.get(2);
    String[] colFill = ffill(colName); // zone ship chỉ ghi ở cột "1st", cột "Adding" trống → fill
    String[] sub2 = rows.get(3);
    int width = maxWidth(group, sub, colName, colFill, sub2);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    List<ColumnDef> columns = buildColumns(group, sub, colName, colFill, sub2, width, zoneDefs);

    // Năm của NGÀY IMPORT — fallback cuối cho cửa sổ "Apply from" khi ngày thiếu năm VÀ nhãn cột
    // note
    // cũng không có năm (vd note thường của Yose: "Apply from 18.6 to 16.7").
    int importYear = LocalDate.now().getYear();
    List<ParsedPriceRow> result = new ArrayList<>();
    for (int i = HEADER_ROWS; i < rows.size(); i++) {
      ParsedPriceRow row = parseRow(rows.get(i), columns, i + 1, importYear);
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
      throw new PriceImportException("Không đọc được file giá bán.", e);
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
      Map<String, ZoneDef> zoneDefs) {
    List<ColumnDef> defs = new ArrayList<>(width);
    for (int i = 0; i < width; i++) {
      defs.add(
          classify(
              i, at(group, i), at(sub, i), at(colName, i), at(colFill, i), at(sub2, i), zoneDefs));
    }
    return defs;
  }

  /**
   * @param c tên cột thô (cho meta/tier/side/addon).
   * @param cFill tên cột đã forward-fill (chỉ cho zone shipping vì cột "Adding" để trống).
   */
  private ColumnDef classify(
      int i, String g, String s, String c, String cFill, String s2, Map<String, ZoneDef> zoneDefs) {
    // Cột Note có thể nằm ở BẤT KỲ tầng header nào: group (vd Vini "Note 17.10.25"), sub (file CTKM
    // "Note 3.6.26" ở hàng 2), hay colName. Dò cả 3 + lấy nhãn CÓ NĂM để suy năm cho "Apply from".
    String noteLabel = noteLabelOf(g, s, c);
    if (noteLabel != null) {
      return ColumnDef.note(i, yearOf(noteLabel));
    }
    ColumnDef meta = classifyMeta(i, s, c);
    return meta != null ? meta : classifyPricing(i, g, s, c, cFill, s2, zoneDefs);
  }

  /**
   * Nhãn note (group/sub/colName) bắt đầu bằng "note"; ưu tiên nhãn CÓ năm để suy năm cho apply.
   */
  private static String noteLabelOf(String g, String s, String c) {
    String withYear = null;
    String any = null;
    for (String label : new String[] {c, s, g}) {
      String cl = clean(label);
      if (cl.toLowerCase(Locale.ROOT).startsWith("note")) {
        any = any == null ? cl : any;
        if (LABEL_YEAR.matcher(cl).find()) {
          withYear = cl;
        }
      }
    }
    return withYear != null ? withYear : any;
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
    // Cột Note → đọc để bóc cửa sổ "Apply from" (KM); năm suy từ nhãn cột (vd "Note 3.6.26" →
    // 2026).
    if (cl.startsWith("note")) {
      return ColumnDef.note(i, yearOf(c));
    }
    // Tax / Shipping Group nằm sau các cột shipping → KHÔNG quan tâm, bỏ qua.
    if (cl.equals("tax") || "Shipping Group".equalsIgnoreCase(s)) {
      return ColumnDef.of(i, Kind.IGNORE);
    }
    return null;
  }

  private ColumnDef classifyPricing(
      int i, String g, String s, String c, String cFill, String s2, Map<String, ZoneDef> zoneDefs) {
    // Cột chú thích cuối bảng có group "Note …" (vd Vini "Note 17.10.25"). Sub của chúng bị
    // forward-fill thành method cũ ("Priority Express") nên nếu không chặn theo group sẽ bị nhận
    // nhầm thành addon PRIORITY → parseDecimal trên text ghi chú → WARN rác. Không cột giá nào
    // có group "Note" → chặn an toàn (Grand vốn IGNORE qua sub="Shipping Group", kết quả không
    // đổi).
    if (clean(g).toLowerCase(Locale.ROOT).startsWith("note")) {
      return ColumnDef.note(i, yearOf(g));
    }
    String sc = clean(s);
    // Cột shipping: factory để group="Shipping service"; CTKM để sub="Standard shipping fee" (group
    // "Production Service"). Nhận cả 2 → CTKM mới parse được ship. Các sub khác (Standard Price,
    // Priority, Second side price...) không chứa "shipping" nên không bị nhận nhầm.
    boolean shipping =
        "Shipping service".equalsIgnoreCase(clean(g))
            || sc.toLowerCase(Locale.ROOT).contains("shipping");
    if (!shipping) {
      // Tier: nhận CẢ "Standard Price" lẫn "Standard Price (Update)" (startsWith) → file có khối
      // Update vẫn parse được. Khối Update nằm bên PHẢI nên ghi đè khối gốc (xem putTier: cột
      // phải-nhất non-null thắng), nhất quán với cách ship ưu tiên hậu tố "… Update". File CHỈ có
      // "Standard Price" (không có khối Update) → chạy y như cũ.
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
        // Cột "Second side price" 1 cột KHÔNG có tên cột con (vd Barnett: base chỉ in 2 mặt) →
        // mặc định FRONT_BACK (phí in mặt thứ 2 chung). Tránh feeType rỗng làm FE mất tên cột và
        // đối soát (dùng FRONT_BACK) không cộng được mặt 2. File có tên con (Front/Back, Sleeve,
        // Neck Label...) giữ nguyên tên đó.
        String feeType = normalizeFeeType(c);
        return ColumnDef.sideFee(i, feeType.isEmpty() ? "FRONT_BACK" : feeType);
      }
      // ProActive Tracking (Scan label) → contains để khớp mọi biến thể nhãn: "ProActive Tracking",
      // "ProActive Tracking (Scan label)" VÀ có tiền tố vùng "US ProActive Tracking" (file Sierra).
      if (sc.toLowerCase(Locale.ROOT).contains("proactive tracking")) {
        return ColumnDef.addon(i, AddonType.PROACTIVE_TRACKING, isAdding(c));
      }
      // Catch-all group "Additional Service": key suy ĐỘNG từ nhãn tầng 2 qua normalizeFeeType
      // (giống cách side fee suy từ tên cột) → xưởng bật dịch vụ mới (Packing Slip, Gift Message,
      // Sticker 2x2/3x3/3x4, On-demand Insert…) là tự lưu, KHÔNG phải sửa code + deploy. Đặt SAU
      // 4 nhánh trên nên PRIORITY / ORDER_WITH_LABEL / PROACTIVE_TRACKING giữ nguyên key cũ. Ở mọi
      // file đã import, group này CHỈ có cột ProActive Tracking (đã khớp nhánh trên) → nhánh này
      // không đổi kết quả của file cũ.
      if (ADDITIONAL_SERVICE_GROUP.equalsIgnoreCase(clean(g))) {
        String key = normalizeFeeType(sc);
        if (!key.isEmpty()) {
          return ColumnDef.addon(i, key, isAdding(c));
        }
      }
    } else {
      ShippingMethod m = methodOf(sc);
      ZoneParse z = parseZone(cFill);
      if (m != null && z != null) {
        if (z.def() != null && !z.def().members().isEmpty()) {
          // put (đè) chứ không putIfAbsent: khối "… Update" ở bên phải → membership mới nhất thắng,
          // nhất quán với giá ship (Denali Update = 8 mã thay cho 11 mã gốc).
          zoneDefs.put(z.zoneKey(), z.def());
        }
        return ColumnDef.shipping(i, m, z.zoneKey(), "adding".equalsIgnoreCase(clean(s2)));
      }
    }
    return ColumnDef.of(i, Kind.IGNORE);
  }

  // ----- Data row → ParsedPriceRow -----

  private ParsedPriceRow parseRow(
      String[] rec, List<ColumnDef> columns, int rowNumber, int importYear) {
    RowAccumulator acc = new RowAccumulator();
    for (ColumnDef def : columns) {
      apply(def, at(rec, def.index()), acc);
    }
    if (clean(acc.shortcode).isEmpty() || acc.sizeNames().isEmpty()) {
      return null; // dòng trống / không có shortcode hoặc size → bỏ
    }
    return acc.toRow(rowNumber, importYear);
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
      case TIER -> acc.putTier(def.tier(), parseDecimal(raw));
      case SIDE_FEE -> acc.sideFees.put(def.sideFeeType(), parseDecimal(raw));
      case ADDON -> acc.putAddon(def.addon(), def.adding(), parseDecimal(raw));
      case SHIPPING -> acc.putShipping(def.method(), def.zone(), def.adding(), parseDecimal(raw));
      case NOTE -> acc.addNote(def.noteYear(), clean(raw));
      case IGNORE -> {
        /* bỏ qua */
      }
    }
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

  /** Bỏ BOM + trim. */
  private static String clean(String s) {
    return s == null ? "" : s.replace("﻿", "").trim();
  }

  private static String emptyToNull(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  private static boolean isAdding(String colName) {
    return clean(colName).toLowerCase(Locale.ROOT).contains("adding");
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
    // Markup/rate dạng phần trăm ("10%", "7%") → phân số (0.10, 0.07), đồng nhất với file ghi sẵn
    // phân số (Matterhorn "0.1"). Handbook §1.8: rate lưu phân số 4 chữ số thập phân.
    boolean percent = t.endsWith("%");
    if (percent) {
      t = t.substring(0, t.length() - 1).trim();
    }
    try {
      BigDecimal v = new BigDecimal(t);
      return percent ? v.movePointLeft(2) : v;
    } catch (NumberFormatException e) {
      log.warn("Giá trị số không hợp lệ, bỏ qua: '{}'", raw);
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

  // ----- Note "Apply from" → cửa sổ hiệu lực KM -----

  private static final String DATE = "\\d{1,2}\\.\\d{1,2}(?:\\.\\d{2,4})?";
  // CHỈ bắt ngày trong đúng mệnh đề "Apply from <từ> [to|-] <đến>". Hạn cuối chỉ nhận khi nối bởi
  // "to"/"-" NGAY SAU ngày bắt đầu → văn bản rác phía sau (vd ". Update product cost ... 8.10.25")
  // KHÔNG bị nhầm thành hạn cuối.
  private static final Pattern APPLY_WINDOW =
      Pattern.compile("(?i)apply\\s*from\\s*(" + DATE + ")(?:\\s*(?:to|-)\\s*(" + DATE + "))?");
  private static final Pattern DATE_PARTS =
      Pattern.compile("(\\d{1,2})\\.(\\d{1,2})(?:\\.(\\d{2,4}))?");
  private static final Pattern LABEL_YEAR = Pattern.compile("\\d{1,2}\\.\\d{1,2}\\.(\\d{2,4})");

  /** Năm suy từ nhãn cột note (vd "Note 3.6.26" → 2026; "Note" trần → null). */
  private static Integer yearOf(String label) {
    Matcher m = LABEL_YEAR.matcher(clean(label));
    if (!m.find()) {
      return null;
    }
    int y = Integer.parseInt(m.group(1));
    return y < 100 ? 2000 + y : y;
  }

  /**
   * Bóc cửa sổ "Apply from &lt;từ&gt; [to|-] &lt;đến&gt;" từ 1 note. Token ngày đầu = từ, token
   * cuối = đến (chỉ 1 token → from, to=null). Năm thiếu (vd "11.6 to 9.7") → dùng {@code
   * fallbackYear} (năm nhãn cột). Note không có "apply from" hoặc không có ngày ("Apply from to") →
   * null.
   */
  static LocalDate[] parseApplyWindow(String text, Integer fallbackYear) {
    return parseApplyWindow(text, fallbackYear, null);
  }

  /**
   * Như {@link #parseApplyWindow(String, Integer)} nhưng có thêm {@code importYear} = năm ngày
   * import, dùng làm fallback CUỐI khi ngày thiếu năm VÀ {@code fallbackYear} (năm nhãn cột) cũng
   * null. Không đổi rule cũ: vẫn ưu tiên năm trong ngày → năm nhãn cột → mới tới năm import.
   */
  static LocalDate[] parseApplyWindow(String text, Integer fallbackYear, Integer importYear) {
    if (text == null) {
      return null;
    }
    Matcher m = APPLY_WINDOW.matcher(text);
    if (!m.find()) {
      return null;
    }
    LocalDate from = toDate(m.group(1), fallbackYear, importYear);
    if (from == null) {
      return null;
    }
    // group(2) chỉ có khi có "to"/"-" + ngày NGAY SAU ngày bắt đầu (mệnh đề thật) → mới là hạn
    // cuối.
    LocalDate to = m.group(2) != null ? toDate(m.group(2), fallbackYear, importYear) : null;
    return new LocalDate[] {from, to};
  }

  /**
   * 1 token ngày d.m[.yy] → LocalDate (d trước, m sau — định dạng VN). Năm thiếu: dùng {@code
   * fallbackYear} (năm nhãn cột), nếu vẫn null thì dùng {@code importYear} (năm ngày import).
   */
  private static LocalDate toDate(String token, Integer fallbackYear, Integer importYear) {
    Matcher m = DATE_PARTS.matcher(token);
    if (!m.matches()) {
      return null;
    }
    Integer yy = m.group(3) != null ? Integer.valueOf(m.group(3)) : fallbackYear;
    if (yy == null) {
      yy = importYear;
    }
    if (yy == null) {
      return null;
    }
    int year = yy < 100 ? 2000 + yy : yy;
    try {
      return LocalDate.of(year, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
    } catch (DateTimeException | NumberFormatException e) {
      return null;
    }
  }

  /**
   * Cửa sổ apply hiệu lực = note "Apply from" ở cột PHẢI NHẤT (mới nhất) bóc được; null = không có.
   */
  private static LocalDate[] resolveApplyWindow(List<NoteCell> notes, Integer importYear) {
    LocalDate[] win = null;
    for (NoteCell n : notes) {
      LocalDate[] w = parseApplyWindow(n.text(), n.year(), importYear);
      if (w != null) {
        win = w; // cột sau (bên phải) đè cột trước → giữ cái cuối cùng tìm được
      }
    }
    return win;
  }

  /** 1 ô note (kèm năm suy từ nhãn cột) để bóc cửa sổ apply. */
  private record NoteCell(Integer year, String text) {}

  private static TierCode tierOf(String c) {
    return switch (clean(c).toLowerCase(Locale.ROOT)) {
      case "starter" -> TierCode.STARTER;
      case "bronze" -> TierCode.BRONZE;
      case "silver" -> TierCode.SILVER;
      case "gold" -> TierCode.GOLD;
      case "platium", "platinum" -> TierCode.PLATINUM; // file viết "Platium"
      case "diamond" -> TierCode.DIAMOND;
      default -> null;
    };
  }

  /**
   * Map tên sub → ShippingMethod. Bỏ hậu tố " Update" (vd "Standard Update") để khối giá ship mới
   * gộp chung method với khối gốc; vì khối Update nằm bên phải, setPair giữ giá trị phải-nhất → giá
   * ship mới nhất override giá cũ (tương tự cách Matterhorn để version trong tên cột zone).
   */
  static ShippingMethod methodOf(String sub) {
    String s = clean(sub).toLowerCase(Locale.ROOT);
    s = s.replaceAll("(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
    s = s.replaceAll("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$", "");
    s = s.trim();
    // Khoan dung (contains) để nhận cả tên gọn của factory ("Standard") lẫn tên dài của CTKM
    // ("Standard shipping fee"). Phải xét "priority express" trước "express".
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

  /**
   * Header cột zone → key + (định nghĩa membership nếu là US_STATE/COUNTRY). null = không phải
   * zone.
   */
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
   * Bỏ hậu tố version: hậu tố "Update" mọi biến thể — "US - Update" (Matterhorn), "US (Update)" /
   * "- (Update)" (Zion), "US update" trần (Vini Economy) — cùng " (20.1.26)", " - 20.1.26". Giữ
   * nguyên "(...)" chứa chữ KHÁC (vd "US State (AA, AE, ...)") — regex chỉ khớp đúng chữ "update".
   */
  private static String stripVersion(String s) {
    String r = s;
    r = r.replaceAll("(?i)\\s*[-/]?\\s*\\(?\\s*\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?\\s*\\)?\\s*$", "");
    r = r.replaceAll("\\s*\\([\\d.\\s]+\\)\\s*$", "");
    r = r.replaceAll("\\s*-\\s*[\\d.]+\\s*$", "");
    r = r.replaceAll("(?i)\\s*-?\\s*\\(?\\s*update\\s*\\)?\\s*$", "");
    return r.trim();
  }

  /** Mã trong "(...)" — vd "US State (AA, AE, US-AK)" → [AA, AE, AK]. Bỏ prefix "US-". */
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

  /** Kết quả parse 1 header zone: zoneKey (luôn có) + def membership (null nếu US/WW). */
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
    NOTE,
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
      Integer noteYear) {

    static ColumnDef of(int i, Kind k) {
      return new ColumnDef(i, k, null, null, null, false, null, null, null);
    }

    static ColumnDef tier(int i, TierCode t) {
      return new ColumnDef(i, Kind.TIER, t, null, null, false, null, null, null);
    }

    static ColumnDef sideFee(int i, String type) {
      return new ColumnDef(i, Kind.SIDE_FEE, null, type, null, false, null, null, null);
    }

    static ColumnDef addon(int i, String a, boolean adding) {
      return new ColumnDef(i, Kind.ADDON, null, null, a, adding, null, null, null);
    }

    static ColumnDef shipping(int i, ShippingMethod m, String zoneKey, boolean adding) {
      return new ColumnDef(i, Kind.SHIPPING, null, null, null, adding, m, zoneKey, null);
    }

    static ColumnDef note(int i, Integer year) {
      return new ColumnDef(i, Kind.NOTE, null, null, null, false, null, null, year);
    }
  }

  /** Tích luỹ giá trị 1 dòng (mutable nội bộ) rồi xuất ra {@link ParsedPriceRow} bất biến. */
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
    private final List<NoteCell> notes = new ArrayList<>();

    void addNote(Integer year, String text) {
      if (text != null && !text.isEmpty()) {
        notes.add(new NoteCell(year, text));
      }
    }

    void putShippingGroup(String v) {
      if (v != null) {
        shippingGroup = v; // giữ giá trị non-null (cột group có thể lặp)
      }
    }

    /**
     * Tier có thể có 2 khối ("Standard Price" + "Standard Price (Update)"). Chỉ ghi đè khi giá trị
     * mới non-null → khối Update (bên phải) thắng; ô Update trống thì giữ giá khối gốc làm
     * fallback.
     */
    void putTier(TierCode tier, BigDecimal value) {
      if (value != null) {
        tiers.put(tier, value);
      }
    }

    void putAddon(String type, boolean adding, BigDecimal value) {
      BigDecimal[] pair = addons.computeIfAbsent(type, k -> new BigDecimal[2]);
      setPair(pair, adding, value);
    }

    void putShipping(ShippingMethod m, String zoneKey, boolean adding, BigDecimal value) {
      BigDecimal[] pair = shipping.computeIfAbsent(m + "|" + zoneKey, k -> new BigDecimal[2]);
      setPair(pair, adding, value);
    }

    /**
     * Cột trùng (method,zone) theo ngày → chỉ ghi đè khi giá trị mới non-null (phải nhất thắng).
     */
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

    ParsedPriceRow toRow(int rowNumber, Integer importYear) {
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
      LocalDate[] win = resolveApplyWindow(notes, importYear);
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
          shipList,
          win == null ? null : win[0],
          win == null ? null : win[1]);
    }
  }
}
