package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Thuật toán chọn ĐỢT giá — nguồn duy nhất dùng chung giữa đối soát (theo payment_date) và trang
 * quản lý sản phẩm (xem bảng giá theo 1 ngày).
 *
 * <p>Hai nguồn hai luật: giá XƯỞNG không được mất giá (ngày xem cũ hơn mọi đợt → lấy đợt sớm nhất);
 * giá KM thì đợt mới CHẶN đợt cũ, và hết {@code apply_to} là hết — KHÔNG quay lại đợt cũ.
 */
class PriceWindowResolverTest {

  private static final LocalDateTime MAY = LocalDateTime.of(2026, 5, 1, 0, 0);
  private static final LocalDateTime SEP = LocalDateTime.of(2026, 9, 1, 0, 0);
  private static final LocalDateTime SEP_END = LocalDateTime.of(2026, 9, 30, 0, 0);

  private static LocalDateTime at(int month, int day) {
    return LocalDate.of(2026, month, day).atStartOfDay().plusHours(10);
  }

  /** Hai đợt KM: đợt tháng 5 chưa có ngày kết thúc, đợt tháng 9 hết 30/09. */
  private static Map<LocalDateTime, LocalDateTime> twoPromoWindows() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(MAY, null);
    windows.put(SEP, SEP_END);
    return windows;
  }

  // ----- Giá KM -----

  @Test
  void trướcNgàyBắtĐầuĐợtMới_vẫnDùngĐợtCũ() {
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(6, 15))).isEqualTo(MAY);
    // Sát 00h ngày đợt mới bắt đầu: 31/08 vẫn là đợt cũ.
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(8, 31))).isEqualTo(MAY);
  }

  @Test
  void trongĐợtMới_dùngĐợtMới_gồmCảNgàyĐầuVàNgàyCuối() {
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(9, 1))).isEqualTo(SEP);
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(9, 15))).isEqualTo(SEP);
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(9, 30))).isEqualTo(SEP);
  }

  /** Hết đợt mới thì HẾT KM — không sống lại đợt cũ (muốn dùng lại giá cũ phải import đợt mới). */
  @Test
  void sauNgàyKếtThúcĐợtCuối_khôngCóKmChứKhôngQuayLạiĐợtCũ() {
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(10, 1))).isNull();
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(12, 31))).isNull();
  }

  @Test
  void trướcMọiĐợt_khôngCóKm() {
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), at(4, 20))).isNull();
  }

  /** Dữ liệu KM cũ chưa có mốc bắt đầu → ĐỢT NỀN, không có cận dưới nên đơn cũ vẫn ăn KM. */
  @Test
  void đợtNền_khôngCóCậnDưới() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(PriceWindowResolver.PROMO_BASE_START, null);

    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(1, 1)))
        .isEqualTo(PriceWindowResolver.PROMO_BASE_START);
    assertThat(PriceWindowResolver.resolvePromoStart(windows, null))
        .isEqualTo(PriceWindowResolver.PROMO_BASE_START);
  }

  /** Đợt nền có ngày kết thúc (ca Zion/Snapfox: file khai cửa sổ) → hết hạn là hết. */
  @Test
  void đợtNềnCóNgàyKếtThúc_hếtHạnThìHếtKm() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(PriceWindowResolver.PROMO_BASE_START, LocalDateTime.of(2026, 4, 30, 0, 0));

    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(4, 20)))
        .isEqualTo(PriceWindowResolver.PROMO_BASE_START);
    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(5, 1))).isNull();
  }

  /** Thiếu ngày xem: chỉ đợt không giới hạn hai đầu mới dám áp. */
  @Test
  void thiếuNgàyXem_chỉĐợtKhôngGiớiHạnMớiÁp() {
    assertThat(PriceWindowResolver.resolvePromoStart(twoPromoWindows(), null)).isNull();
  }

  @Test
  void khôngCóĐợtNào_trảNull() {
    assertThat(PriceWindowResolver.resolvePromoStart(Map.of(), at(9, 1))).isNull();
    assertThat(PriceWindowResolver.resolvePromoStart(null, at(9, 1))).isNull();
  }

  /**
   * Đúng dữ liệu Matterhorn thật: đợt NỀN (dữ liệu KM cũ, không mốc, không hạn) + đợt import mới
   * 25/08 → 30/09. Đây là ca sẽ chạy khi có đơn từ 25/08 trở đi.
   */
  @Test
  void đợtNềnCộngĐợtMới_ănĐúngGiáTheoNgàyĐơn() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(PriceWindowResolver.PROMO_BASE_START, null);
    windows.put(LocalDateTime.of(2026, 8, 25, 0, 0), LocalDateTime.of(2026, 9, 30, 0, 0));

    // Trước 25/08 → vẫn đợt nền (giá KM cũ).
    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(8, 24)))
        .isEqualTo(PriceWindowResolver.PROMO_BASE_START);
    // 25/08 → 30/09 → đợt mới.
    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(8, 25)))
        .isEqualTo(LocalDateTime.of(2026, 8, 25, 0, 0));
    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(9, 30)))
        .isEqualTo(LocalDateTime.of(2026, 8, 25, 0, 0));
    // Sau 30/09 → HẾT KM, không quay lại đợt nền → đối soát về giá xưởng.
    assertThat(PriceWindowResolver.resolvePromoStart(windows, at(10, 1))).isNull();
  }

  // ----- Giá xưởng: giữ nguyên luật cũ (không mất giá) -----

  @Test
  void giáXưởng_ngàyXemCũHơnMọiĐợt_lấyĐợtSớmNhấtChứKhôngMấtGiá() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(MAY, null);
    windows.put(SEP, SEP_END);

    assertThat(PriceWindowResolver.resolveStart(windows, at(1, 1))).isEqualTo(MAY);
    assertThat(PriceWindowResolver.resolveStart(windows, null)).isEqualTo(MAY);
  }

  @Test
  void giáXưởng_sauĐợtCuốiHếtHạn_lấyĐợtCònMở() {
    Map<LocalDateTime, LocalDateTime> windows = new HashMap<>();
    windows.put(MAY, null);
    windows.put(SEP, SEP_END);

    // Đợt tháng 9 hết hạn nhưng đợt tháng 5 còn mở → giá xưởng vẫn có giá (khác KM).
    assertThat(PriceWindowResolver.resolveStart(windows, at(10, 5))).isEqualTo(MAY);
  }
}
