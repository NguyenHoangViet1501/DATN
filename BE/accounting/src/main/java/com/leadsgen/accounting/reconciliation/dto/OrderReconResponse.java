package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Kết quả đối soát 1 order: tổng tự tính (B1: base+ship+scan) vs seller_paid hệ thống. {@code
 * status} = MATCHED | MISMATCH | MISSING_PRICE.
 */
public record OrderReconResponse(
    String orderId,
    String sellerId,
    Integer sellerTier,
    String partnerName,
    LocalDateTime paymentDate,
    BigDecimal sellerPaidSystem,
    BigDecimal selfTotal,
    BigDecimal baseSelf,
    BigDecimal shipSelf,
    BigDecimal scanSelf,
    BigDecimal taxSelf,
    // Tổng report cấp order theo từng phần (để so RIÊNG base/ship/tax). diff = *Self − *System.
    BigDecimal baseSystem,
    BigDecimal shipSystem,
    BigDecimal taxSystem,
    // Tổng discount của order (Σ DISCOUNT các dòng) — đã trừ vào buyerPaidSelf.
    BigDecimal discount,
    BigDecimal buyerPaidSelf,
    BigDecimal buyerPaidActual,
    BigDecimal diff,
    String status,
    String note,
    boolean sellerPaidOnly,
    /**
     * Đơn refund (report điền {@code refund_amount}). KHÔNG lưu DB — chỉ dùng trong luồng tính để
     * biết phải so TỔNG thay vì so từng thành phần (report ZERO base/ship/tax khi refund) và để cho
     * phép tính lại từ dòng khi sửa tier. Cờ persist là {@code seller_paid_only}.
     */
    boolean refunded,
    // Rule tier6: tổng chênh T6→T0 của order (Σ (giá tier0 − giá tier6) × qty). null nếu không phải
    // tier6.
    BigDecimal tierDiffT6T0,
    // Seller tier đã được sửa tay (import file sửa đối soát, đổi cột Seller tier) → FE hiện icon ✎.
    boolean tierEdited,
    List<LineReconResponse> lines) {}
