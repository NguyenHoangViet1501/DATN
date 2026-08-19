package com.leadsgen.accounting.salereport.parse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tách cột {@code S_ADDITIONAL_SERVICE} của Sale report (danh sách tên dịch vụ ngăn bởi dấu phẩy,
 * vd {@code "Gift Message,ProActive Tracking"}) thành các KEY addon dùng để tra bảng giá — trùng
 * đúng key mà {@code PriceSheetParser} sinh ra cho nhóm cột "Additional Service" (PACKING_SLIP,
 * GIFT_MESSAGE, STICKER_2X2/3X3/3X4, ON_DEMAND_INSERT_PACK…).
 *
 * <p><b>ProActive Tracking KHÔNG sinh key ở đây</b>: nó đã được cờ {@code SCAN_LABEL} gánh (cột
 * {@code SCANLABEL} đọc trước, thiếu thì lấy chính cột này — xem {@code
 * SaleReportParser.buildAddonsJson}). Cả 2 cột cùng ghi ProActive vẫn chỉ là 1 cờ → phí thu ĐÚNG 1
 * LẦN; nếu tách thêm key ở đây thì đơn ghi cả 2 cột sẽ bị thu 2 lần. Ba addon có luật riêng khác
 * (PRIORITY / SCAN_LABEL / ORDER_WITH_LABEL) cũng bị loại để không ghi trùng key.
 *
 * <p>Danh sách dịch vụ là ĐỘNG: xưởng bật thêm dịch vụ mới thì key tự sinh, không phải sửa code.
 * Key không có giá trong bảng giá → đối soát bỏ qua (xem RevenueReconciliationServiceImpl).
 */
public final class AdditionalServiceParser {

  /** Bỏ phần trong ngoặc rồi mọi ký tự lạ → {@code _} (giống normalizeFeeType của bảng giá). */
  private static final Pattern PARENTHESES = Pattern.compile("\\(.*?\\)");

  private static final Pattern NON_ALNUM = Pattern.compile("[^A-Z0-9]+");
  private static final Pattern EDGE_UNDERSCORE = Pattern.compile("^_+|_+$");

  /** Addon đã có luật riêng ở {@code buildAddonsJson} → không lấy lại từ cột này. */
  private static final Set<String> RESERVED =
      Set.of("PRIORITY", "SCAN_LABEL", "ORDER_WITH_LABEL", "PROACTIVE_TRACKING");

  /**
   * Nhãn ở Sale report ngắn hơn nhãn cột bảng giá → quy về đúng key đã lưu. Chỉ dùng cho chênh lệch
   * tên đã biết; dịch vụ mới trùng tên thì không cần khai gì thêm.
   */
  private static final Map<String, String> ALIASES =
      Map.of("ON_DEMAND_INSERT", "ON_DEMAND_INSERT_PACK");

  private AdditionalServiceParser() {}

  /**
   * @param rawColumn giá trị cột {@code S_ADDITIONAL_SERVICE} (có thể null/rỗng)
   * @return key addon theo đúng thứ tự xuất hiện, đã bỏ trùng và bỏ các addon có luật riêng
   */
  public static List<String> parseKeys(String rawColumn) {
    if (rawColumn == null || rawColumn.isBlank()) {
      return List.of();
    }
    Set<String> keys = new LinkedHashSet<>();
    for (String token : rawColumn.split(",")) {
      String key = normalize(token);
      if (!key.isEmpty() && !RESERVED.contains(key)) {
        keys.add(ALIASES.getOrDefault(key, key));
      }
    }
    return new ArrayList<>(keys);
  }

  private static String normalize(String token) {
    String s = PARENTHESES.matcher(token.trim()).replaceAll(" ").toUpperCase(Locale.ROOT);
    s = NON_ALNUM.matcher(s).replaceAll("_");
    return EDGE_UNDERSCORE.matcher(s).replaceAll("");
  }
}
