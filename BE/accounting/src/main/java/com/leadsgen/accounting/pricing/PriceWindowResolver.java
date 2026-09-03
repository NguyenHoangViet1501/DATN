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
  /**
   * Mốc đại diện ĐỢT NỀN của giá KM: dòng KM import TRƯỚC khi bật multi-đợt không có {@code
   * apply_from}. Đợt nền coi như KHÔNG có cận dưới nên đơn/ngày xem cũ hơn vẫn ăn đúng giá KM đang
   * chạy — giữ nguyên hành vi trước đó.
   */
  public static final LocalDateTime PROMO_BASE_START = LocalDateTime.of(1970, 1, 1, 0, 0);

  /**
   * {@code apply_from} THẮNG cho giá KM tại mốc {@code at} — luật KHÁC giá xưởng, 2 bước:
   *
   * <ol>
   *   <li>Đợt có {@code apply_from} LỚN NHẤT mà {@code apply_from <= at} ({@link #PROMO_BASE_START}
   *       coi như không có cận dưới) — đợt mới CHẶN đợt cũ từ đúng 00h ngày nó bắt đầu.
   *   <li>Đợt đó phải còn hiệu lực: {@code apply_to} null hoặc {@code at <= apply_to}. Hết hạn →
   *       {@code null} = KHÔNG có KM, và KHÔNG quay lại đợt cũ hơn (muốn dùng lại giá cũ thì import
   *       thêm một đợt mới).
   * </ol>
   *
   * <p>So ở mức NGÀY, bao gồm cả hai mốc. {@code at} null: chỉ đợt không giới hạn hai đầu mới áp.
   *
   * <p>Dùng chung giữa đối soát doanh thu (theo payment_date) và trang quản lý sản phẩm (xem bảng
   * giá theo 1 ngày) để hai chỗ không bao giờ ra hai kết quả khác nhau.
   */
  public static LocalDateTime resolvePromoStart(
      Map<LocalDateTime, LocalDateTime> windows, LocalDateTime at) {
    if (windows == null || windows.isEmpty()) {
      return null;
    }
    LocalDateTime started = null;
    for (LocalDateTime from : windows.keySet()) {
      if (!promoStarted(from, at)) {
        continue;
      }
      if (started == null || from.isAfter(started)) {
        started = from;
      }
    }
    return started != null && promoNotEnded(windows.get(started), at) ? started : null;
  }

  /** Đợt đã BẮT ĐẦU tính tới mốc xem chưa (đợt nền không có cận dưới nên luôn đúng). */
  private static boolean promoStarted(LocalDateTime applyFrom, LocalDateTime at) {
    if (PROMO_BASE_START.equals(applyFrom)) {
      return true;
    }
    // Thiếu mốc xem: không dám coi là đã bắt đầu (đơn thiếu payment_date → về giá xưởng).
    return at != null && !at.toLocalDate().isBefore(applyFrom.toLocalDate());
  }

  /** Đợt còn hiệu lực tới mốc xem chưa — {@code apply_to} tính TRỌN ngày. */
  private static boolean promoNotEnded(LocalDateTime applyTo, LocalDateTime at) {
    if (applyTo == null) {
      return true;
    }
    return at != null && !at.toLocalDate().isAfter(applyTo.toLocalDate());
  }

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
