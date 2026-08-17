package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng báo cáo "Check detail" (lấy từ kết quả đối soát theo order). Các cột chỉ dựng layout (Phí
 * cổng thanh toán, Trasaction fee, Seller Profit tự tính) KHÔNG nằm ở DTO — FE/Excel để trống.
 *
 * <ul>
 *   <li>{@code buyerPaidSelf} = buyer paid tự tính
 *   <li>{@code buyerPaidActual} = buyer paid thực tế (payment)
 *   <li>{@code cl} = thực tế − tự tính
 *   <li>{@code totalSelfWithFee} = tổng paid tự tính đã bao gồm fee (= buyerPaidSelf, 2 cột phí =
 *       0)
 *   <li>{@code buyerPaidCms} = CMS (= seller_paid_system + scan_self, theo định nghĩa CMS của báo
 *       cáo Seller hiện hành; đơn mà report đã gộp sẵn ProActive vào SELLER_PAID thì KHÔNG cộng
 *       scan lần nữa)
 *   <li>{@code diffSelfCms} = tự tính − CMS
 *   <li>{@code sup} = partner đã gom theo tag (TSC+TSC TTS→TSC, tag Grand→MadEngine)
 *   <li>{@code scanlabel} = scan tự tính (ProActive) của order
 * </ul>
 */
public record CheckDetailRow(
    String orderId,
    String sellerId,
    BigDecimal buyerPaidSelf,
    BigDecimal buyerPaidActual,
    BigDecimal cl,
    BigDecimal totalSelfWithFee,
    BigDecimal buyerPaidCms,
    BigDecimal diffSelfCms,
    String note,
    LocalDateTime paymentDate,
    String sup,
    BigDecimal scanlabel,
    BigDecimal discount,
    BigDecimal sellerPaidReport) {}
