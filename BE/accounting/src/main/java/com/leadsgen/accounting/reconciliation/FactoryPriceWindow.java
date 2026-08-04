package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 1 CỬA SỔ giá XƯỞNG của 1 variant: [applyFrom, applyTo] + batch + bộ giá (tier/side/addon/ship).
 * Nhiều window cùng tồn tại/variant; đối soát chọn theo payment_date qua {@link #resolve}. Vừa là
 * accumulator lúc load (map mutable), vừa là bản đọc lúc đối soát — không chia sẻ ra ngoài package.
 *
 * <p>Tách thành class riêng (package-private) để TEST được thuật toán chọn window độc lập.
 */
final class FactoryPriceWindow {

  final LocalDateTime applyFrom;
  LocalDateTime applyTo;
  UUID batchId;
  final Map<TierCode, BigDecimal> tier = new HashMap<>();
  final Map<String, BigDecimal> side = new HashMap<>();
  final Map<AddonType, BigDecimal[]> addon = new HashMap<>();
  final Map<String, BigDecimal[]> ship = new HashMap<>();

  FactoryPriceWindow(LocalDateTime applyFrom) {
    this.applyFrom = applyFrom;
  }

  /**
   * Chọn window cho {@code paymentDate}: window có applyFrom LỚN NHẤT mà {@code applyFrom <=
   * paymentDate} VÀ ({@code applyTo == null} hoặc {@code paymentDate <= applyTo}) — bao gồm 2 mốc.
   * Không khớp cận dưới (paymentDate trước mọi start, vd đơn cũ trước 1/6) → window applyFrom NHỎ
   * NHẤT (bản gốc) để không mất giá. Thiếu paymentDate → cũng dùng bản gốc. Rỗng/null → null.
   */
  static FactoryPriceWindow resolve(List<FactoryPriceWindow> windows, LocalDateTime paymentDate) {
    if (windows == null || windows.isEmpty()) {
      return null;
    }
    // Dùng chung thuật toán chọn window với trang quản lý sản phẩm (PriceWindowResolver).
    Map<LocalDateTime, LocalDateTime> ends = new HashMap<>();
    Map<LocalDateTime, FactoryPriceWindow> byFrom = new HashMap<>();
    for (FactoryPriceWindow w : windows) {
      ends.put(w.applyFrom, w.applyTo);
      byFrom.put(w.applyFrom, w);
    }
    LocalDateTime chosen = PriceWindowResolver.resolveStart(ends, paymentDate);
    return chosen == null ? null : byFrom.get(chosen);
  }
}
