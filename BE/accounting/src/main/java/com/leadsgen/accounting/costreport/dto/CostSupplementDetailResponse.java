package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import java.math.BigDecimal;

/**
 * 1 dòng đổi giá trong dropdown lịch sử: khoá đơn + cặp giá cũ/mới + trạng thái sau update. KHÔNG
 * có cột chênh lệch — đây là nhật ký thay đổi, không phải bảng đối soát.
 *
 * <p>Ý nghĩa 5 cặp giá phụ thuộc {@code kind} của batch: REPORT là số CMS (sup_cost/…), WORKSHOP là
 * số xưởng (base_cost/…). Partner / Invoice no. chỉ lưu để thu hồi nên không trả ra đây.
 */
public record CostSupplementDetailResponse(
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
    String oldShippingPaidBy,
    String newShippingPaidBy,
    ReconStatus reconStatusAfter) {

  public static CostSupplementDetailResponse from(CostSupplementDetail d) {
    return new CostSupplementDetailResponse(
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
        d.getOldShippingPaidBy(),
        d.getNewShippingPaidBy(),
        d.getReconStatusAfter());
  }
}
