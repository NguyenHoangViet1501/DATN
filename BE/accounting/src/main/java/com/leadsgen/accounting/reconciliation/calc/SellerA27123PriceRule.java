package com.leadsgen.accounting.reconciliation.calc;

import com.leadsgen.accounting.pricing.domain.TierCode;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

/**
 * Luật giá RIÊNG của seller {@code A27123} trong kỳ đối soát doanh thu tháng 9/2026 — chốt với kế
 * toán 09/2026.
 *
 * <p><b>Vì sao phải có class này.</b> Seller A27123 được đẩy lên {@code tier = 15} từ 01/09/2026
 * (xem {@code seller_tier_history}). Bậc 15 KHÔNG có bảng giá và KHÔNG có chính sách chung: nó chỉ
 * là bậc đánh dấu, giá thực tế thoả thuận riêng. Thoả thuận: giữ giá theo bậc seller đang hưởng
 * tháng 8 ({@link TierCode#DIAMOND}), cộng thêm {@code $0.50} mỗi sản phẩm cho 4 short code trong
 * {@link #SURCHARGE_SHORTCODES}.
 *
 * <p><b>Vì sao khoá cứng vào 1 seller.</b> "Tier 15 = Diamond" KHÔNG phải luật của bậc 15 mà là hệ
 * quả bậc CŨ của riêng seller này. Seller khác lên tier 15 mà bậc cũ không phải Diamond thì áp luật
 * này là SAI — nên điều kiện gồm cả {@code seller_id} lẫn {@code tier == 15}: seller được đưa về
 * bậc thường là luật tự tắt, không phải nhớ đi xoá code.
 *
 * <p><b>Vì sao có mốc kết thúc.</b> Chỉ chốt cho kỳ tháng 9; tháng 10 xem lại bậc thật của seller
 * rồi quyết. Ngoài cửa sổ, tier 15 rơi về nhánh mặc định của {@code tierCodeOf} (STARTER + log
 * WARN) — cố ý để lệch RÕ RÀNG thay vì âm thầm tính theo một chính sách đã hết hạn.
 *
 * <p>Cửa sổ tính theo {@code payment_date} (kế toán chốt), KHÔNG theo ngày giá của dòng: dòng rơi
 * vào nhánh fallback {@code order_date} vẫn ăn phụ phí theo ngày thanh toán.
 */
public final class SellerA27123PriceRule {

  private static final String SELLER_ID = "A27123";

  /** Bậc đánh dấu trong {@code seller_tier_history}; không có bảng giá. */
  private static final int MARKER_TIER = 15;

  /** Bậc giá thực dùng = bậc seller hưởng tháng 8/2026. */
  private static final TierCode PRICE_TIER = TierCode.DIAMOND;

  private static final BigDecimal SURCHARGE_PER_ITEM = new BigDecimal("0.50");

  private static final Set<String> SURCHARGE_SHORTCODES =
      Set.of("USG5000", "USMG5000UL", "USCC1717", "USMCC1717UL");

  /** Luật riêng có hiệu lực từ (bao gồm) — trùng ngày seller lên tier 15. */
  private static final LocalDateTime RULE_FROM = LocalDateTime.of(2026, 9, 1, 0, 0);

  /** Luật riêng hết hiệu lực từ (LOẠI TRỪ) — tức áp đến hết 30/09/2026. */
  private static final LocalDateTime RULE_UNTIL = LocalDateTime.of(2026, 10, 1, 0, 0);

  /** Phụ phí áp từ (bao gồm); trước mốc này chỉ đổi bậc giá, KHÔNG cộng phụ phí. */
  private static final LocalDateTime SURCHARGE_FROM = LocalDateTime.of(2026, 9, 5, 0, 0);

  private SellerA27123PriceRule() {}

  /**
   * Bậc giá thay thế cho đơn thuộc luật riêng.
   *
   * @return {@link TierCode#DIAMOND} nếu đơn thuộc luật riêng; {@code null} = không áp, caller giữ
   *     nguyên bậc suy theo lịch sử tier.
   */
  public static TierCode priceTierOrNull(String sellerId, int tier, LocalDateTime paymentDate) {
    return inRule(sellerId, tier, paymentDate) ? PRICE_TIER : null;
  }

  /**
   * Phụ phí cộng vào giá base của MỘT sản phẩm (đơn giá, chưa nhân {@code qty}).
   *
   * @return {@code 0.50} với short code thuộc thoả thuận và {@code payment_date} từ 05/09/2026 đến
   *     hết 30/09/2026; {@link BigDecimal#ZERO} cho mọi trường hợp còn lại.
   */
  public static BigDecimal perItemSurcharge(
      String sellerId, int tier, String productShortcode, LocalDateTime paymentDate) {
    if (!inRule(sellerId, tier, paymentDate) || paymentDate.isBefore(SURCHARGE_FROM)) {
      return BigDecimal.ZERO;
    }
    if (productShortcode == null) {
      return BigDecimal.ZERO;
    }
    String code = productShortcode.trim().toUpperCase(Locale.ROOT);
    return SURCHARGE_SHORTCODES.contains(code) ? SURCHARGE_PER_ITEM : BigDecimal.ZERO;
  }

  /** Đơn nằm trong luật riêng: đúng seller, đúng bậc đánh dấu, ngày thanh toán trong cửa sổ. */
  private static boolean inRule(String sellerId, int tier, LocalDateTime paymentDate) {
    return SELLER_ID.equals(sellerId)
        && tier == MARKER_TIER
        && paymentDate != null
        && !paymentDate.isBefore(RULE_FROM)
        && paymentDate.isBefore(RULE_UNTIL);
  }
}
