package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Header cột shipping của file trả sup → (method, zone key, membership). Quy ước zone giống hệt
 * bảng giá bán để sau này đối soát tra cùng một kiểu key: {@code US}, {@code US_STATE}, {@code WW},
 * nhóm country {@code C_<codes>} (mã đã sort).
 */
final class SupplierZoneParser {

  private static final Pattern COUNTRY_CODE = Pattern.compile("[A-Za-z]{2}");

  /**
   * Mã nước xưởng hay ghi ở header NHƯNG không phải ISO-2 → mã ISO-2 thật. Bảng giá Snowdon ghi cột
   * ship là "UK", trong khi ISO-2 của Vương quốc Anh là "GB" — xem {@link #toIso2}.
   */
  private static final Map<String, String> CODE_ALIASES = Map.of("UK", "GB");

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

  /**
   * Tên cột zone → các zone mà cột đó áp giá (rỗng = không phải cột zone). Thường 1 zone; nhãn trộn
   * các zone CỐ ĐỊNH ("US,WW") ra NHIỀU zone vì xưởng dùng một giá cho cả hai.
   *
   * <p>{@code def} null với US/WW vì resolver đã fallback sẵn, không cần lưu membership.
   */
  static List<ZoneParse> parseZones(String colName) {
    String base = SupplierLabels.stripVersion(colName);
    if (base.isEmpty()) {
      return List.of();
    }
    String low = base.toLowerCase(Locale.ROOT);
    if (low.startsWith("us state")) {
      return List.of(usState(extractParenCodes(base)));
    }
    // Xưởng ghi gọn "US (AK,HI,PR,GU)" thay cho "US State (…)" — vẫn là nhóm BANG XA của Mỹ, giá
    // khác US đất liền. Phải bắt Ở ĐÂY: nhánh cắt-chú-thích ở cuối hàm sẽ biến nhãn này thành zone
    // "US" và ĐÈ giá US đất liền khai ở cột khác (cột phải nhất thắng).
    List<String> parenCodes = low.startsWith("us") ? extractParenCodes(base) : List.of();
    if (isStateCodeList(parenCodes)) {
      return List.of(usState(parenCodes));
    }
    if (low.startsWith("ww")) {
      return List.of(new ZoneParse(ShippingZones.WW, null));
    }
    List<ZoneParse> byTokens = parseTokens(splitCsv(base));
    if (!byTokens.isEmpty()) {
      return byTokens;
    }
    // Nhãn "chữ mô tả + ngoặc chứa DANH SÁCH MÃ NƯỚC" — bảng giá OnePrint ghi "Rest of EU
    // (PL,NL,FI,…,BG)". Lấy chính danh sách trong ngoặc làm nhóm country, bỏ phần chữ. Không nhận
    // thì cột này rơi xuống nhánh Production và giá ship bị lưu thành PHÍ MẶT IN (cộng vào base).
    List<ZoneParse> byParen = parseTokens(extractParenCodes(base));
    if (!byParen.isEmpty()) {
      return byParen;
    }
    // Nhãn có CHÚ THÍCH trong ngoặc (vd "PL (Kế toán 13.4.26)", "GB (kế toán)") → thử lại phần
    // TRƯỚC ngoặc. Đặt ở cuối để không đụng "US State (AA, US-AK)" — nhánh trên cần chính ngoặc đó
    // để lấy danh sách bang.
    int paren = base.indexOf('(');
    return paren > 0 ? parseZones(base.substring(0, paren)) : List.of();
  }

  /** Nhãn đã tách token theo dấu phẩy → zone; rỗng = không nhận ra kiểu nào. */
  private static List<ZoneParse> parseTokens(List<String> tokens) {
    if (tokens.isEmpty()) {
      return List.of();
    }
    // "US", "WW", "US,WW" — zone cố định, một giá dùng cho mọi zone khai trong cột.
    if (tokens.stream().allMatch(SupplierZoneParser::isFixedZone)) {
      return tokens.stream()
          .map(t -> t.toUpperCase(Locale.ROOT))
          .distinct()
          .map(z -> new ZoneParse(z, null))
          .toList();
    }
    if (tokens.stream().allMatch(t -> t.toLowerCase(Locale.ROOT).startsWith("us-"))) {
      return List.of(
          usState(tokens.stream().map(t -> t.substring(3).toUpperCase(Locale.ROOT)).toList()));
    }
    if (tokens.stream().allMatch(t -> COUNTRY_CODE.matcher(t).matches())) {
      List<String> members = tokens.stream().map(SupplierZoneParser::toIso2).sorted().toList();
      String key = "C_" + String.join("_", members);
      return List.of(new ZoneParse(key, new ZoneDef(key, ZoneKind.COUNTRY, members)));
    }
    return List.of();
  }

  /**
   * Mã nước ở header về ĐÚNG ISO-2. Cột COUNTRY của Sale report được chuẩn hoá qua {@code
   * country_aliases} nên luôn ra ISO-2 ("United Kingdom" → {@code GB}); header bảng giá thì xưởng
   * ghi tay nên có mã không theo ISO-2. Không quy đổi thì zone lưu lệch mã và đơn của nước đó tra
   * không ra giá ship (ra 0).
   *
   * <p>Xưởng ghi mã lạ khác thì thêm vào map này — cố ý KHÔNG tra {@code country_aliases} vì tầng
   * parse không đụng DB (§1.5.1) và bảng alias map TÊN nước, không map mã sang mã.
   */
  private static String toIso2(String token) {
    String code = token.toUpperCase(Locale.ROOT);
    return CODE_ALIASES.getOrDefault(code, code);
  }

  /**
   * Các mã trong ngoặc có phải DANH SÁCH BANG Mỹ (AK, HI, PR, GU, AA/AE/AP…) hay không — mã bang
   * đều đúng 2 chữ cái.
   *
   * <p>Dùng để phân biệt "US (AK,HI,PR,GU)" (nhóm bang) với nhãn có CHÚ THÍCH trong ngoặc ("PL (Kế
   * toán 13.4.26)"): chú thích sau khi bỏ ký tự không phải chữ/số không ra đúng 2 chữ cái nên rơi
   * về nhánh cắt-chú-thích như trước.
   */
  private static boolean isStateCodeList(List<String> codes) {
    return !codes.isEmpty() && codes.stream().allMatch(c -> COUNTRY_CODE.matcher(c).matches());
  }

  private static boolean isFixedZone(String token) {
    String t = token.toUpperCase(Locale.ROOT);
    return ShippingZones.US.equals(t) || ShippingZones.WW.equals(t);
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
