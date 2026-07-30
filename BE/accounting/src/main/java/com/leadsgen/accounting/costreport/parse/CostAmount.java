package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;

/**
 * 1 ô số tiền đã đọc từ file bảng tính, TÁCH RIÊNG giá trị và độ chắc chắn của dấu.
 *
 * <p>Ô ghi kiểu kế toán {@code "($0.50)"} chỉ cho biết ĐỘ LỚN là 0.50, còn dấu thì CHƯA chắc: có
 * thể là số âm thật, cũng có thể chỉ là cách trình bày. Vì vậy đánh dấu {@code signAmbiguous} và để
 * nơi gọi đối chiếu với {@code Total amount} của cùng dòng rồi mới kết luận (xem {@link
 * WorkshopRowAmounts}).
 *
 * @param value giá trị đọc được — đã mang dấu nếu ô ghi rõ (vd {@code "-0.5"}); là ĐỘ LỚN (không
 *     dấu) nếu ô ghi trong ngoặc. null = ô trống / không phải số
 * @param signAmbiguous ô ghi trong ngoặc nên chưa xác định được dấu
 */
record CostAmount(BigDecimal value, boolean signAmbiguous) {

  static final CostAmount EMPTY = new CostAmount(null, false);

  /** Giá trị với dấu đã chốt: âm nếu {@code negative}. Ô trống → null. */
  BigDecimal signed(boolean negative) {
    if (value == null) {
      return null;
    }
    return negative ? value.negate() : value;
  }

  /**
   * Giá trị theo QUY ƯỚC KẾ TOÁN (trong ngoặc = âm). Chỉ dùng khi dòng KHÔNG có mốc đối chiếu —
   * phương án dự phòng, không phải luật chính.
   */
  BigDecimal defaultSigned() {
    return signed(signAmbiguous);
  }

  /** Giá trị dùng trong phép cộng kiểm tra tổng: ô trống = 0. */
  BigDecimal addend(boolean negative) {
    BigDecimal v = signed(negative);
    return v == null ? BigDecimal.ZERO : v;
  }
}
