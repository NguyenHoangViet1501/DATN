package com.leadsgen.accounting.reconciliation.calc;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc các key dịch vụ cộng thêm (Additional Service) đang bật trong cột {@code addons} của Sale
 * report record — chuỗi JSON dạng {@code {"PRIORITY":false,"SCAN_LABEL":true,"GIFT_MESSAGE":true}}
 * do {@code SaleReportParser} dựng.
 *
 * <p>Ba addon có luật tính riêng (PRIORITY per-item, SCAN_LABEL và ORDER_WITH_LABEL per-shipment)
 * bị loại ra: chúng được tính ở nhánh cũ, không đi qua đây. Phần còn lại là danh sách ĐỘNG — thêm
 * dịch vụ ở bảng giá và ở Sale report là tự chạy, không phải sửa code.
 */
public final class AdditionalServiceFlags {

  private static final Pattern TRUE_KEY = Pattern.compile("\"([A-Za-z0-9_]+)\"\\s*:\\s*true");

  private static final Set<String> HANDLED_ELSEWHERE =
      Set.of("PRIORITY", "SCAN_LABEL", "ORDER_WITH_LABEL");

  private AdditionalServiceFlags() {}

  /**
   * @param addonsJson cột {@code addons} của record (có thể null)
   * @return key addon đang bật, đã bỏ 3 addon có luật riêng; giữ thứ tự xuất hiện
   */
  public static List<String> keysOf(String addonsJson) {
    if (addonsJson == null || addonsJson.isBlank()) {
      return List.of();
    }
    List<String> keys = new ArrayList<>();
    Matcher m = TRUE_KEY.matcher(addonsJson);
    while (m.find()) {
      String key = m.group(1);
      if (!HANDLED_ELSEWHERE.contains(key) && !keys.contains(key)) {
        keys.add(key);
      }
    }
    return keys;
  }
}
