package com.leadsgen.accounting.pricing;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Chọn CỬA SỔ giá xưởng thắng cho 1 mốc thời gian — dùng chung cho đối soát (theo payment_date) và
 * trang quản lý sản phẩm (xem bảng giá theo 1 ngày). Nguồn duy nhất của thuật toán chọn window.
 */
public final class PriceWindowResolver {

  private PriceWindowResolver() {}

  /**
   * Trả về {@code apply_from} THẮNG cho mốc {@code at} trong tập window (key = apply_from, value =
   * apply_to; value NULL = window mở): apply_from LỚN NHẤT mà {@code apply_from <= at} VÀ ({@code
   * apply_to == null} hoặc {@code at <= apply_to}) — bao gồm 2 mốc. Không khớp cận dưới ({@code at}
   * trước mọi apply_from) → apply_from NHỎ NHẤT (nền, để không mất giá). {@code at} null → cũng
   * dùng nền. Tập rỗng/null → null.
   */
  public static LocalDateTime resolveStart(
      Map<LocalDateTime, LocalDateTime> windows, LocalDateTime at) {
    if (windows == null || windows.isEmpty()) {
      return null;
    }
    LocalDateTime base = null; // apply_from nhỏ nhất
    LocalDateTime best = null; // apply_from lớn nhất trong các window khớp 'at'
    for (Map.Entry<LocalDateTime, LocalDateTime> e : windows.entrySet()) {
      LocalDateTime from = e.getKey();
      LocalDateTime to = e.getValue();
      if (base == null || from.isBefore(base)) {
        base = from;
      }
      if (at == null) {
        continue;
      }
      boolean afterStart = !from.isAfter(at);
      boolean beforeEnd = to == null || !to.isBefore(at);
      if (afterStart && beforeEnd && (best == null || from.isAfter(best))) {
        best = from;
      }
    }
    return best != null ? best : base;
  }
}
