package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import com.leadsgen.accounting.pricing.supplier.parse.SupplierColumnDef.Kind;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * Đọc file "Bảng giá Dev Vận hành 2026 - &lt;xưởng&gt;" (CSV, header 4 tầng như file giá bán: tầng
 * 1 group, tầng 2 sub, tầng 3 tên cột, tầng 4 "1st/Adding"). Phân loại cột theo NHÃN nên bộ cột
 * khác nhau giữa các xưởng vẫn đọc được: TSC không có ProActive Tracking và không có cột ship,
 * xưởng khác có.
 *
 * <p>Khác file giá bán: thêm "Mã Sup base" + Weight (oz/gram); "Blank Price" thay 6 bậc tier; mặt
 * in tách cột riêng (Front/Back/Sleeve Print Price, Inside Neck Label); cột "Label" thay "Order
 * with Label". Ô "Na"/rỗng → null. Khối cột "… Update" nằm bên phải nên ghi đè khối gốc.
 */
@Component
public class SupplierPriceSheetParser {

  private static final int HEADER_ROWS = 4;
  private static final String ADDITIONAL_SERVICE = "additional service";
  private static final String PRODUCTION_SERVICE = "production service";

  /** Đọc toàn bộ dòng giá + định nghĩa zone. Không đóng reader (caller mở/đóng). */
  public ParsedSupplierSheet parseSheet(Reader reader) {
    List<String[]> rows = readAll(reader);
    if (rows.size() <= HEADER_ROWS) {
      throw new PriceImportException("File bảng giá trả sup thiếu dữ liệu (cần > 4 dòng header).");
    }
    String[] group = ffill(rows.get(0));
    String[] sub = ffill(rows.get(1));
    String[] colName = rows.get(2);
    String[] colFill = ffill(colName); // zone ship chỉ ghi ở cột "1st", cột "Adding" trống → fill
    String[] sub2 = rows.get(3);
    Map<String, ZoneDef> zoneDefs = new LinkedHashMap<>();
    List<SupplierColumnDef> columns = buildColumns(group, sub, colName, colFill, sub2, zoneDefs);

    List<ParsedSupplierRow> result = new ArrayList<>();
    for (int i = HEADER_ROWS; i < rows.size(); i++) {
      ParsedSupplierRow row = parseRow(rows.get(i), columns, i + 1);
      if (row != null) {
        result.add(row);
      }
    }
    return new ParsedSupplierSheet(result, new ArrayList<>(zoneDefs.values()));
  }

  private List<String[]> readAll(Reader reader) {
    List<String[]> rows = new ArrayList<>();
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setIgnoreSurroundingSpaces(true).build();
    try (CSVParser parser = CSVParser.parse(reader, fmt)) {
      for (CSVRecord rec : parser) {
        rows.add(rec.values());
      }
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file bảng giá trả sup.", e);
    }
    return rows;
  }

  // ----- Header → column definitions -----

  private List<SupplierColumnDef> buildColumns(
      String[] group,
      String[] sub,
      String[] colName,
      String[] colFill,
      String[] sub2,
      Map<String, ZoneDef> zoneDefs) {
    int width = maxWidth(group, sub, colName, colFill, sub2);
    List<SupplierColumnDef> defs = new ArrayList<>(width);
    for (int i = 0; i < width; i++) {
      defs.add(
          classify(
              i, at(group, i), at(sub, i), at(colName, i), at(colFill, i), at(sub2, i), zoneDefs));
    }
    return defs;
  }

  private SupplierColumnDef classify(
      int i, String g, String s, String c, String cFill, String s2, Map<String, ZoneDef> zoneDefs) {
    SupplierColumnDef meta = classifyMeta(i, c);
    if (meta != null) {
      return meta;
    }
    if (isShipping(g, s) || looksLikeShipping(s, cFill, s2)) {
      return classifyShipping(i, s, c, cFill, s2, zoneDefs);
    }
    // Dịch vụ thêm dùng TÊN CỘT ĐÃ FORWARD-FILL: file để trống tên cột ở các dịch vụ cuối bảng
    // (Sticker 3x3/3x4, On-demand Insert) và chỉ ghi nhãn ở tầng 2 → không fill sẽ mất giá.
    if (isAddon(g, cFill)) {
      return classifyAddon(i, s, cFill);
    }
    return classifyProduction(i, c, g);
  }

  /**
   * Cột định danh + thuộc tính base (mã sup, weight). Tên cột file trả sup viết hoa/khác giá bán.
   */
  private SupplierColumnDef classifyMeta(int i, String c) {
    String cl = SupplierLabels.lower(c);
    Kind kind =
        switch (cl) {
          case "category" -> Kind.CATEGORY;
          case "product", "product name" -> Kind.PRODUCT;
          case "size", "size name" -> Kind.SIZE;
          case "color" -> Kind.COLOR;
          case "short code", "shortcode" -> Kind.SHORTCODE;
          case "location" -> Kind.LOCATION;
          default -> null;
        };
    if (kind != null) {
      return SupplierColumnDef.of(i, kind);
    }
    if (cl.contains("sup base")) {
      return SupplierColumnDef.of(i, Kind.SUP_BASE_CODE);
    }
    if (cl.startsWith("weight")) {
      return SupplierColumnDef.of(i, cl.contains("gram") ? Kind.WEIGHT_GRAM : Kind.WEIGHT_OZ);
    }
    return null;
  }

  /**
   * Cột dịch vụ thêm nhận theo TÊN CỘT ("Surcharge 1st Item", "Surcharge adding Item",
   * "Surcharge/Pack") chứ không chỉ theo group: file TSC gộp Priority và Label vào ô merge
   * "Production service", chỉ mấy dịch vụ cuối mới nằm dưới "Additional Service". Group vẫn được
   * nhận thêm để xưởng đặt tên cột khác vẫn vào đúng nhánh (bỏ cột trống ở đuôi bảng).
   */
  private static boolean isAddon(String g, String c) {
    String cl = SupplierLabels.lower(c);
    return isGenericSurcharge(cl)
        || (!cl.isEmpty() && SupplierLabels.lower(g).startsWith(ADDITIONAL_SERVICE));
  }

  /**
   * Tên cột "Surcharge …" dạng CHUNG: tên dịch vụ thật nằm ở tầng 2 ("Surcharge 1st Item" dưới
   * "Priority"/"Label", "Surcharge/Pack" dưới "Packing Slip"…).
   *
   * <p>Ngược lại, cột "Surcharge" có tên RIÊNG (Snapfox: "Surcharge Front Oversize"/"Surcharge Back
   * Oversize") là phụ phí của một VÙNG IN, không phải dịch vụ thêm theo đơn/package: để nó rơi
   * xuống nhánh Production để lưu vào phí mặt in theo đúng tên cột. Nếu vào nhánh addon thì key suy
   * từ tầng 2 ("Standard") nên cả 2 cột đè nhau thành một dịch vụ tên "STANDARD".
   */
  private static boolean isGenericSurcharge(String cl) {
    if (!cl.startsWith("surcharge")) {
      return false;
    }
    return cl.equals("surcharge") || cl.startsWith("surcharge/") || cl.contains("item");
  }

  private static boolean isShipping(String g, String s) {
    return SupplierLabels.lower(g).contains("shipping")
        || SupplierLabels.lower(s).contains("shipping");
  }

  /**
   * Nhận diện cột ship khi header TẦNG 1 không dùng được: file Rocky ghi ô đó bằng đuôi công thức
   * Excel (",15,0)") nên không có chữ "shipping" ở đâu cả.
   *
   * <p>Điều kiện chặt để không bắt lầm cột khác: tầng 2 phải là TÊN METHOD (Economy / Standard /
   * Express / Priority Express), tầng 3 phải parse ra ZONE, và tầng 4 phải có ghi gì. Tầng 4 rỗng
   * loại được đúng các cột Note nằm sau khối ship — chúng bị forward-fill tên zone của cột cuối nên
   * chỉ 2 điều kiện đầu là chưa đủ.
   */
  private static boolean looksLikeShipping(String s, String cFill, String s2) {
    return SupplierZoneParser.methodOf(s) != null
        && !SupplierLabels.clean(s2).isEmpty()
        && !SupplierZoneParser.parseZones(cFill).isEmpty();
  }

  private SupplierColumnDef classifyShipping(
      int i, String s, String c, String cFill, String s2, Map<String, ZoneDef> zoneDefs) {
    ShippingMethod method = SupplierZoneParser.methodOf(s);
    List<SupplierZoneParser.ZoneParse> zones = SupplierZoneParser.parseZones(cFill);
    if (method == null || zones.isEmpty()) {
      return SupplierColumnDef.of(i, Kind.IGNORE);
    }
    for (SupplierZoneParser.ZoneParse zone : zones) {
      if (zone.def() != null && !zone.def().members().isEmpty()) {
        zoneDefs.put(zone.zoneKey(), zone.def()); // khối bên phải (mới hơn) đè membership cũ
      }
    }
    List<String> zoneKeys =
        zones.stream().map(SupplierZoneParser.ZoneParse::zoneKey).distinct().toList();
    return SupplierColumnDef.shipping(i, method, zoneKeys, isAddingColumn(c, s2));
  }

  /**
   * Cột này là phần "Adding" của cặp giá? Ưu tiên nhãn tầng 4 ("1st" / "Adding").
   *
   * <p>File ghi thứ khác ở tầng 4 thì suy theo tầng 3: cột "1st" mang TÊN zone, cột "Adding" để
   * TRỐNG (chỉ có sau khi forward-fill) → tầng 3 rỗng = Adding. Cần cho file Rocky: tầng 4 của cặp
   * giá ghi MÃ NƯỚC ở cả hai cột ("PL","PL"), dựa vào tầng 4 thì cả hai thành "1st" và cột Adding
   * ghi đè mất giá first.
   */
  private static boolean isAddingColumn(String rawColName, String s2) {
    String tier4 = SupplierLabels.clean(s2);
    if (tier4.equalsIgnoreCase("adding")) {
      return true;
    }
    if (tier4.equalsIgnoreCase("1st")) {
      return false;
    }
    return SupplierLabels.clean(rawColName).isEmpty();
  }

  /**
   * Dịch vụ thêm: key suy từ nhãn tầng 2 → xưởng bật dịch vụ mới (Packing Slip, Gift Message,
   * Sticker…) là tự lưu được. Giữ tên chuẩn cho 3 dịch vụ mà chỗ khác tham chiếu trực tiếp.
   */
  private SupplierColumnDef classifyAddon(int i, String s, String c) {
    String sl = SupplierLabels.lower(s);
    boolean adding = SupplierLabels.isAdding(c);
    if (sl.startsWith("priority")) {
      return SupplierColumnDef.addon(i, SupplierFeeTypes.PRIORITY, adding);
    }
    if (sl.startsWith("label") || sl.contains("order with label")) {
      return SupplierColumnDef.addon(i, SupplierFeeTypes.ORDER_WITH_LABEL, adding);
    }
    if (sl.contains("proactive tracking")) {
      return SupplierColumnDef.addon(i, SupplierFeeTypes.PROACTIVE_TRACKING, adding);
    }
    String key = SupplierLabels.toKey(s);
    return key.isEmpty()
        ? SupplierColumnDef.of(i, Kind.IGNORE)
        : SupplierColumnDef.addon(i, key, adding);
  }

  /**
   * Khối Production service: Blank Price + các cột mặt in.
   *
   * <p>Nhận cột mặt in theo 2 vòng. Vòng 1 là các nhãn ĐÃ BIẾT (Front/Back/Sleeve Print Price, Neck
   * Label) — giữ nguyên key cũ để dữ liệu đã import không lệch. Vòng 2 là <b>mọi cột còn lại trong
   * khối Production</b>: coi là một VÙNG IN nữa, key suy từ nhãn (vd "Pouch Pocket" → {@code
   * POUCH_POCKET}). Nhờ vậy xưởng khai thêm vùng in là lưu được ngay, không phải sửa code + deploy
   * — giống cách bảng giá BÁN xử lý dịch vụ thêm ({@code AddonType} long-format).
   *
   * <p>Chỉ mở rộng TRONG khối Production: cột Note / cột bảng phụ dán bên phải file vẫn bị bỏ như
   * trước. Cột "Surcharge …" tên chung ("1st Item", "/Pack") cũng không vào đây — nhánh addon đã
   * bắt trước đó; chỉ loại có tên riêng (phụ phí vùng in) mới rơi xuống vòng 2.
   */
  private SupplierColumnDef classifyProduction(int i, String c, String g) {
    String cl = SupplierLabels.lower(c);
    if (cl.startsWith("blank price")) {
      return SupplierColumnDef.of(i, Kind.BLANK_PRICE);
    }
    // Nhãn cổ: TSC ghi "Inside Neck Label/Item", Breva chỉ ghi "Neck Label" → nhận cả hai về CÙNG
    // một key để dữ liệu của mọi xưởng nằm chung một chỗ.
    if (cl.contains("neck label")) {
      return SupplierColumnDef.printFee(i, SupplierFeeTypes.INSIDE_NECK_LABEL);
    }
    if (cl.contains("print price")) {
      // "Front Print Price" → FRONT_PRINT (bỏ đuôi _PRICE cho gọn, đồng nhất mọi xưởng).
      String key = SupplierLabels.toKey(c).replaceAll("_PRICE$", "");
      return key.isEmpty()
          ? SupplierColumnDef.of(i, Kind.IGNORE)
          : SupplierColumnDef.printFee(i, key);
    }
    // Vùng in xưởng tự khai thêm (Hood, Yoke, Pouch Pocket, Left hem/Right hem…).
    if (SupplierLabels.lower(g).startsWith(PRODUCTION_SERVICE)) {
      String key = SupplierLabels.toKey(c);
      if (!key.isEmpty()) {
        return SupplierColumnDef.printFee(i, key);
      }
    }
    return SupplierColumnDef.of(i, Kind.IGNORE);
  }

  // ----- Data row → ParsedSupplierRow -----

  private ParsedSupplierRow parseRow(String[] rec, List<SupplierColumnDef> columns, int rowNumber) {
    SupplierRowAccumulator acc = new SupplierRowAccumulator();
    for (SupplierColumnDef def : columns) {
      apply(def, at(rec, def.index()), acc);
    }
    if (SupplierLabels.clean(acc.shortcode()).isEmpty() || acc.sizeNames().isEmpty()) {
      return null; // dòng trống / thiếu shortcode hoặc size → bỏ
    }
    return acc.toRow(rowNumber);
  }

  private void apply(SupplierColumnDef def, String raw, SupplierRowAccumulator acc) {
    switch (def.kind()) {
      case CATEGORY -> acc.setCategory(SupplierLabels.clean(raw));
      case PRODUCT -> acc.setProduct(SupplierLabels.clean(raw));
      case SIZE -> acc.setSize(SupplierLabels.clean(raw));
      case COLOR -> acc.setColor(SupplierLabels.clean(raw));
      case SHORTCODE -> acc.setShortcode(SupplierLabels.clean(raw));
      case LOCATION -> acc.setLocation(SupplierLabels.clean(raw));
      case SUP_BASE_CODE -> acc.putSupBaseCode(SupplierLabels.textOrNull(raw));
      case WEIGHT_OZ -> acc.putWeightOz(SupplierLabels.parseDecimal(raw));
      case WEIGHT_GRAM -> acc.putWeightGram(SupplierLabels.parseDecimal(raw));
      case BLANK_PRICE -> acc.putBlankPrice(SupplierLabels.parseDecimal(raw));
      case PRINT_FEE -> acc.putPrintFee(def.feeKey(), SupplierLabels.parseDecimal(raw));
      case ADDON -> acc.putAddon(def.feeKey(), def.adding(), SupplierLabels.parseDecimal(raw));
      case SHIPPING -> putShipping(def, raw, acc);
      case IGNORE -> {
        /* bỏ qua */
      }
    }
  }

  /** Giá của 1 cột ship áp cho MỌI zone cột đó khai (nhãn "US,WW" → ghi cho cả US và WW). */
  private static void putShipping(SupplierColumnDef def, String raw, SupplierRowAccumulator acc) {
    BigDecimal value = SupplierLabels.parseDecimal(raw);
    if (value == null) {
      return;
    }
    for (String zone : def.zones()) {
      acc.putShipping(def.method(), zone, def.adding(), value);
    }
  }

  // ----- Static helpers -----

  /** Merged cell: ô trống lấy giá trị non-empty gần nhất bên trái. */
  private static String[] ffill(String[] row) {
    String[] out = new String[row.length];
    String last = "";
    for (int i = 0; i < row.length; i++) {
      String v = SupplierLabels.clean(row[i]);
      if (!v.isEmpty()) {
        last = v;
      }
      out[i] = last;
    }
    return out;
  }

  private static int maxWidth(String[]... rows) {
    int max = 0;
    for (String[] r : rows) {
      max = Math.max(max, r.length);
    }
    return max;
  }

  private static String at(String[] arr, int i) {
    return (arr != null && i >= 0 && i < arr.length) ? arr[i] : "";
  }
}
