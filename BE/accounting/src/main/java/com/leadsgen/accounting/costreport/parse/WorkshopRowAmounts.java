package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bộ số tiền của 1 DÒNG file xưởng sau khi đã xác định DẤU cho các ô ghi trong ngoặc.
 *
 * <p>Ô kiểu kế toán ra chuỗi {@code "($0.50)"} chỉ cho biết độ lớn; thấy ngoặc mà mặc định là âm
 * thì sai. Mốc để biết âm hay dương là {@code Total amount} của CHÍNH DÒNG ĐÓ, vì template xưởng
 * luôn có {@code Total amount = Base cost + Shipping fee + Label fee + Tax}. Thuật toán: thử mọi tổ
 * hợp dấu của các ô chưa rõ (tối đa 4 ô → 16 tổ hợp, thử "tất cả dương" trước), lấy tổ hợp đầu tiên
 * cho tổng ĐÚNG BẰNG Total amount.
 *
 * <p>Không có mốc (dòng thiếu Total amount, hoặc chính Total amount cũng ghi trong ngoặc) hoặc
 * không tổ hợp nào khớp → lùi về quy ước kế toán (ngoặc = âm) và ghi WARN để còn soát lại dữ liệu.
 */
record WorkshopRowAmounts(
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxCost,
    BigDecimal totalAmount) {

  private static final Logger log = LoggerFactory.getLogger(WorkshopRowAmounts.class);

  /** Số ô chi phí của 1 dòng (base/ship/label/tax) — quyết định số tổ hợp dấu phải thử. */
  private static final int COST_CELLS = 4;

  /**
   * Xác định dấu cho các ô chưa rõ của 1 dòng bằng cách đối chiếu với {@code total}.
   *
   * @param packageId chỉ dùng cho log cảnh báo khi không suy được dấu
   */
  static WorkshopRowAmounts resolve(
      String packageId,
      CostAmount base,
      CostAmount ship,
      CostAmount label,
      CostAmount tax,
      CostAmount total) {
    List<CostAmount> costs = List.of(base, ship, label, tax);
    int unknownSignBits = unknownSignBits(costs);
    // Total amount cũng ghi trong ngoặc → không dùng làm mốc được.
    BigDecimal anchor = total.signAmbiguous() ? null : total.value();
    if (unknownSignBits == 0 || anchor == null) {
      return defaults(costs, total);
    }
    int matching = matchingSigns(costs, unknownSignBits, anchor);
    if (matching < 0) {
      log.warn(
          "Package {}: không tổ hợp dấu nào của base/ship/label/tax khớp Total amount {} — tạm hiểu"
              + " ô trong ngoặc là số âm, cần kiểm tra lại file xưởng.",
          packageId,
          anchor);
      return defaults(costs, total);
    }
    return of(costs, matching, anchor);
  }

  /**
   * Bitmask các ô chưa rõ dấu: bit i = ô thứ i (0 base, 1 ship, 2 label, 3 tax) ghi trong ngoặc.
   */
  private static int unknownSignBits(List<CostAmount> costs) {
    int bits = 0;
    for (int i = 0; i < COST_CELLS; i++) {
      if (costs.get(i).signAmbiguous()) {
        bits |= 1 << i;
      }
    }
    return bits;
  }

  /**
   * Tổ hợp dấu (bit bật = ô đó ÂM) đầu tiên cho {@code Σ base/ship/label/tax == anchor}; -1 nếu
   * không có. Duyệt từ 0 nên "tất cả dương" được ưu tiên; chỉ lật dấu những ô thật sự chưa rõ.
   */
  private static int matchingSigns(List<CostAmount> costs, int unknownSignBits, BigDecimal anchor) {
    for (int signs = 0; signs <= unknownSignBits; signs++) {
      if ((signs & ~unknownSignBits) != 0) {
        continue; // không được đổi dấu ô đã biết chắc dấu
      }
      if (sum(costs, signs).compareTo(anchor) == 0) {
        return signs;
      }
    }
    return -1;
  }

  private static BigDecimal sum(List<CostAmount> costs, int signs) {
    BigDecimal sum = BigDecimal.ZERO;
    for (int i = 0; i < COST_CELLS; i++) {
      sum = sum.add(costs.get(i).addend(isNegative(signs, i)));
    }
    return sum;
  }

  private static boolean isNegative(int signs, int index) {
    return (signs & (1 << index)) != 0;
  }

  private static WorkshopRowAmounts of(List<CostAmount> costs, int signs, BigDecimal total) {
    return new WorkshopRowAmounts(
        costs.get(0).signed(isNegative(signs, 0)),
        costs.get(1).signed(isNegative(signs, 1)),
        costs.get(2).signed(isNegative(signs, 2)),
        costs.get(3).signed(isNegative(signs, 3)),
        total);
  }

  /** Không suy được dấu → quy ước kế toán: ô trong ngoặc là âm. */
  private static WorkshopRowAmounts defaults(List<CostAmount> costs, CostAmount total) {
    return new WorkshopRowAmounts(
        costs.get(0).defaultSigned(),
        costs.get(1).defaultSigned(),
        costs.get(2).defaultSigned(),
        costs.get(3).defaultSigned(),
        total.defaultSigned());
  }
}
