package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng đối soát giá vốn đã lưu. supCost/supShippingFee là số CMS (từ report);
 * base_cost/shipping_fee là số xưởng (file template), kèm chênh lệch. JSON key → snake_case.
 */
public record CostRecordResponse(
    LocalDateTime paymentDate,
    /**
     * Ngày đơn được DUYỆT (report {@code D_ACCEPTED} / {@code "Date Accepted"}) — kỳ invoice theo
     * tháng lọc theo cột này; chỉ hiển thị, không vào phép tính.
     */
    LocalDateTime acceptedDate,
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    /**
     * Trạng thái đơn BÊN REPORT (cột STATE), nguyên văn — KHÁC {@code reconStatus} là trạng thái
     * đối soát do mình suy ra.
     */
    String state,
    /** Số lượng + số mặt in lấy nguyên từ report — CHỈ hiển thị/xuất file, không vào phép tính. */
    Integer quantity,
    Integer side,
    Integer front,
    Integer back,
    Integer otherSides,
    String country,
    String shippingMethod,
    /**
     * Bên trả phí ship (report) — giải thích vì sao dòng/package có hoặc không đối soát phí ship.
     */
    String shippingPaidBy,
    String shippingSeq,
    String partner,
    BigDecimal supCost,
    BigDecimal supShippingFee,
    BigDecimal supLabelCost,
    BigDecimal supTaxCost,
    BigDecimal baseCost,
    BigDecimal shippingFee,
    BigDecimal labelFee,
    BigDecimal taxCost,
    BigDecimal totalAmount,
    BigDecimal pkgBaseCms,
    BigDecimal pkgShipCms,
    BigDecimal pkgLabelCms,
    BigDecimal pkgTaxCms,
    BigDecimal baseDiff,
    BigDecimal shipDiff,
    BigDecimal labelDiff,
    BigDecimal taxDiff,
    BigDecimal totalCms,
    BigDecimal totalDiff,
    ReconStatus reconStatus,
    String invoiceNo,
    String note) {

  /** Không kèm note (dùng nơi chưa cần ghi chú). */
  public static CostRecordResponse from(CostRecord r) {
    return from(r, null);
  }

  /** Kèm note theo package (map từ bảng cost_record_notes ở service). */
  public static CostRecordResponse from(CostRecord r, String note) {
    return new CostRecordResponse(
        r.getPaymentDate(),
        r.getAcceptedDate(),
        r.getOrderId(),
        r.getPackageId(),
        r.getBurgerSku(),
        r.getSupSku(),
        r.getState(),
        r.getQuantity(),
        r.getSide(),
        r.getFront(),
        r.getBack(),
        r.getOtherSides(),
        r.getCountry(),
        r.getShippingMethod(),
        r.getShippingPaidBy(),
        r.getShippingSeq(),
        r.getPartner(),
        r.getSupCost(),
        r.getSupShippingFee(),
        r.getSupLabelCost(),
        r.getSupTaxCost(),
        r.getBaseCost(),
        r.getShippingFee(),
        r.getLabelFee(),
        r.getTaxCost(),
        r.getTotalAmount(),
        r.getPkgBaseCms(),
        r.getPkgShipCms(),
        r.getPkgLabelCms(),
        r.getPkgTaxCms(),
        r.getBaseDiff(),
        r.getShipDiff(),
        r.getLabelDiff(),
        r.getTaxDiff(),
        r.getTotalCms(),
        r.getTotalDiff(),
        r.getReconStatus(),
        r.getInvoiceNo(),
        note);
  }
}
