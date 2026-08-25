package com.leadsgen.accounting.costreport.calc;

import java.math.BigDecimal;

/**
 * Giá vốn TỰ TÍNH của 1 dòng. {@code priced=false} → dòng không tra được giá ({@code missingReason}
 * nói vì sao), mọi khoản tiền = 0 để caller quyết định cách xử lý cả package.
 *
 * @param baseCost đã gồm phí in: {@code (blank + print) × qty + priority} — priority chỉ nằm ở đây
 *     với xưởng tính theo công thức chuẩn; xưởng xếp priority sang cột label (vd Swift POD) thì base
 *     KHÔNG có khoản đó
 * @param printFee phần phí in trong base (1 sản phẩm, chưa nhân qty) — tách ra để soi chênh lệch
 * @param priorityFee khoản priority của dòng, báo riêng để soi dù nó được cộng vào base hay label
 * @param labelFee phí label của dòng, ĐÃ cộng ProActive (xưởng nào có giá thì cộng vào đây)
 * @param total {@code base + ship + label + tax}
 */
public record SupplierCostLineResult(
    String lineKey,
    boolean priced,
    String missingReason,
    BigDecimal baseCost,
    BigDecimal printFee,
    BigDecimal priorityFee,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal proactiveFee,
    BigDecimal taxCost,
    BigDecimal total) {

  public static SupplierCostLineResult missing(String lineKey, String reason) {
    BigDecimal zero = BigDecimal.ZERO;
    return new SupplierCostLineResult(
        lineKey, false, reason, zero, zero, zero, zero, zero, zero, zero, zero);
  }
}
