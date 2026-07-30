package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Đọc số tiền từ 1 ô của file đối soát giá vốn — dùng chung cho file report và file xưởng.
 *
 * <p>Ô rỗng / {@code "Na"} / không phải số → null (FE hiện "—"). Bỏ ký hiệu {$, dấu phẩy nghìn,
 * khoảng trắng không ngắt} trước khi parse.
 *
 * <p><b>Ô trong ngoặc</b>: XLSX đọc qua {@code DataFormatter} nên giá trị ra chuỗi THEO ĐỊNH DẠNG
 * Ô. Ô kiểu kế toán ({@code $#,##0.00;[Red]($#,##0.00)}) có thể ra chuỗi {@code "($0.50)"}. Chuỗi
 * đó chỉ nói ĐỘ LỚN là 0.50, KHÔNG tự nó khẳng định số âm — dấu phải suy từ {@code Total amount}
 * của cùng dòng (xem {@link WorkshopRowAmounts}). Vì vậy {@link #read} trả {@link CostAmount} (độ
 * lớn + cờ chưa rõ dấu); {@link #parse} chỉ dành cho file KHÔNG có cột tổng để đối chiếu.
 */
final class CostAmounts {

  private static final Logger log = LoggerFactory.getLogger(CostAmounts.class);
  private static final String NA = "na";

  private CostAmounts() {}

  /**
   * Đọc ô → độ lớn + cờ "chưa rõ dấu" (ô ghi trong ngoặc). Ô trống/không hợp lệ → {@code EMPTY}.
   */
  static CostAmount read(String raw) {
    String t = raw == null ? "" : raw.trim();
    if (t.isEmpty() || t.equalsIgnoreCase(NA)) {
      return CostAmount.EMPTY;
    }
    boolean inParentheses = t.startsWith("(") && t.endsWith(")");
    if (inParentheses) {
      t = t.substring(1, t.length() - 1).trim();
    }
    //   = khoang trang khong ngat (non-breaking space), hay lan vao khi copy so tu Excel.
    t = t.replace("$", "").replace(",", "").replace(" ", "").trim();
    // "-" là cách định dạng kế toán ghi số 0 → coi như trống, không log cảnh báo.
    if (t.isEmpty() || t.equals("-")) {
      return CostAmount.EMPTY;
    }
    try {
      return new CostAmount(new BigDecimal(t), inParentheses);
    } catch (NumberFormatException e) {
      log.warn("Giá trị số không hợp lệ, bỏ qua: '{}'", raw);
      return CostAmount.EMPTY;
    }
  }

  /**
   * Đọc ô khi dòng KHÔNG có cột tổng để đối chiếu dấu (file report chỉ có các cột chi phí rời). Ô
   * trong ngoặc lúc đó đành theo quy ước kế toán = âm.
   */
  static BigDecimal parse(String raw) {
    return read(raw).defaultSigned();
  }
}
