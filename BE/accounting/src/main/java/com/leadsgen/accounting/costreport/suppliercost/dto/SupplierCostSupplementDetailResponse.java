package com.leadsgen.accounting.costreport.suppliercost.dto;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.math.BigDecimal;

/**
 * 1 dòng trong dropdown lịch sử: khoá đơn + cặp số cũ/mới + trạng thái sau update. KHÔNG có cột
 * chênh lệch — đây là nhật ký thay đổi, không phải bảng đối soát.
 *
 * <p>Ý nghĩa 5 cặp số phụ thuộc {@code kind} của batch: WORKSHOP là số xưởng (base_cost/…); REPORT
 * là dòng MỚI thêm nên 5 cặp đều null (tiền do hệ thống tự tính, không có "số cũ" để so). Invoice
 * no. chỉ lưu để thu hồi nên không trả ra đây.
 */
public record SupplierCostSupplementDetailResponse(
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    CostSupplementChangeType changeType,
    BigDecimal oldBase,
    BigDecimal newBase,
    BigDecimal oldShip,
    BigDecimal newShip,
    BigDecimal oldLabel,
    BigDecimal newLabel,
    BigDecimal oldTax,
    BigDecimal newTax,
    BigDecimal oldTotal,
    BigDecimal newTotal,
    SupplierReconStatus reconStatusAfter) {

  public static SupplierCostSupplementDetailResponse from(SupplierCostSupplementDetail d) {
    return new SupplierCostSupplementDetailResponse(
        d.getOrderId(),
        d.getPackageId(),
        d.getBurgerSku(),
        d.getSupSku(),
        d.getChangeType(),
        d.getOldBase(),
        d.getNewBase(),
        d.getOldShip(),
        d.getNewShip(),
        d.getOldLabel(),
        d.getNewLabel(),
        d.getOldTax(),
        d.getNewTax(),
        d.getOldTotal(),
        d.getNewTotal(),
        d.getReconStatusAfter());
  }
}
