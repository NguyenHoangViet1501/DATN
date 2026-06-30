package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Thuật toán chọn window giá xưởng theo payment_date — phủ đúng các ví dụ nghiệp vụ sếp nêu: base
 * 1/6 mở + overlay 5–10/6 (ngày 1–4 & 11+ về base, 5–10 dùng overlay), overlay mở start 20 thắng
 * theo start mới nhất, đơn trước 1/6 fallback về base, thiếu payment_date về base.
 */
class FactoryPriceWindowTest {

  private static FactoryPriceWindow win(LocalDateTime from, LocalDateTime to) {
    FactoryPriceWindow w = new FactoryPriceWindow(from);
    w.applyTo = to;
    return w;
  }

  private static LocalDateTime at(int day) {
    return LocalDateTime.of(2026, 6, day, 0, 0);
  }

  /** End "chỉ chọn ngày" được chuẩn hoá cuối ngày (như ImportWindow.of). */
  private static LocalDateTime endOfDay(int day) {
    return LocalDateTime.of(2026, 6, day, 23, 59, 59, 999_999_000);
  }

  @Test
  void overlayWithEnd_appliesInsideWindow_baseOutside() {
    FactoryPriceWindow base = win(at(1), null); // 1/6 mở
    FactoryPriceWindow overlay = win(at(5), endOfDay(10)); // 5–10/6
    List<FactoryPriceWindow> windows = List.of(base, overlay);

    assertThat(FactoryPriceWindow.resolve(windows, at(4))).isSameAs(base); // ngày 1–4 → base
    assertThat(FactoryPriceWindow.resolve(windows, at(5))).isSameAs(overlay); // đúng ngày start
    assertThat(FactoryPriceWindow.resolve(windows, LocalDateTime.of(2026, 6, 10, 12, 0)))
        .isSameAs(overlay); // trong ngày 10 vẫn overlay
    assertThat(FactoryPriceWindow.resolve(windows, at(11))).isSameAs(base); // ngày 11 → về base
    assertThat(FactoryPriceWindow.resolve(windows, at(29))).isSameAs(base); // hôm nay 29 → base
  }

  @Test
  void openOverlay_latestStartWins() {
    FactoryPriceWindow base = win(at(1), null); // 1/6 mở
    FactoryPriceWindow from20 = win(at(20), null); // 20/6 mở
    List<FactoryPriceWindow> windows = List.of(base, from20);

    assertThat(FactoryPriceWindow.resolve(windows, at(29)))
        .isSameAs(from20); // start mới nhất thắng
    assertThat(FactoryPriceWindow.resolve(windows, at(15))).isSameAs(base); // trước 20 → base
    assertThat(FactoryPriceWindow.resolve(windows, at(20))).isSameAs(from20); // đúng ngày 20
  }

  @Test
  void beforeAllStarts_fallsBackToEarliest() {
    FactoryPriceWindow base = win(at(1), null);
    FactoryPriceWindow overlay = win(at(5), endOfDay(10));
    List<FactoryPriceWindow> windows = List.of(overlay, base); // thứ tự bất kỳ

    // Đơn thanh toán tháng 5 (trước mọi start) → window start nhỏ nhất (base), không mất giá.
    assertThat(FactoryPriceWindow.resolve(windows, LocalDateTime.of(2026, 5, 15, 0, 0)))
        .isSameAs(base);
  }

  @Test
  void nullPaymentDate_usesEarliest() {
    FactoryPriceWindow base = win(at(1), null);
    FactoryPriceWindow from20 = win(at(20), null);
    assertThat(FactoryPriceWindow.resolve(List.of(from20, base), null)).isSameAs(base);
  }

  @Test
  void emptyOrNull_returnsNull() {
    assertThat(FactoryPriceWindow.resolve(null, at(7))).isNull();
    assertThat(FactoryPriceWindow.resolve(List.of(), at(7))).isNull();
  }
}
