package com.leadsgen.accounting.costreport.parse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng giá vốn parse từ file Sale report (các cột phục vụ đối soát giá vốn).
 *
 * @param state cột STATE (cả 2 định dạng đặt tên như nhau) — trạng thái đơn của report, giữ nguyên
 *     văn; CHỈ hiển thị, không tham gia tính toán; null nếu file không có cột hoặc ô trống
 * @param quantity cột Quantity/QUANTITY — CHỈ hiển thị, không tham gia tính toán; null nếu file
 *     không có cột hoặc ô trống
 * @param side cột Side/SIDE — xem {@code quantity}
 * @param front cột Front/FRONT — xem {@code quantity}
 * @param back cột Back/BACK — xem {@code quantity}
 * @param otherSides cột "Other Sides"/OTHER_SIDES — xem {@code quantity}
 * @param country cột COUNTRY; null nếu file không có cột này (report cũ)
 * @param shippingMethod cột S_SHIPPING_METHOD; null nếu file không có cột này
 * @param shippingPaidBy giá trị thô cột "Shipping Paid By" / {@code S_SHIPPING_PAID_BY}; null nếu
 *     file không có cột này
 * @param orderDate cột {@code D_ORDER} (file cũ) / {@code "Created Date"} (file mới) — ngày TẠO
 *     đơn, khác {@code paymentDate} là ngày thanh toán. Chỉ lưu để đối chiếu; null nếu file không
 *     có cột hoặc ô không parse được
 * @param acceptedDate cột {@code D_ACCEPTED} (file cũ) / {@code "Date Accepted"} (file mới) — ngày
 *     đơn được DUYỆT. Import invoice theo tháng lọc đơn theo cột này; null nếu file không có cột
 *     hoặc ô không parse được
 * @param countShippingFee có tính phí ship vào đối soát hay không (đã quy ra từ {@code
 *     shippingPaidBy} theo luật của ĐÚNG định dạng file); file không có cột paid-by → true
 */
public record ParsedCostRow(
    int rowNumber,
    String orderId,
    String packageId,
    String burgerSku,
    String supSku,
    String state,
    Integer quantity,
    Integer side,
    Integer front,
    Integer back,
    Integer otherSides,
    String country,
    String shippingMethod,
    String shippingSeq,
    BigDecimal supCost,
    BigDecimal supShippingFee,
    BigDecimal supLabelCost,
    BigDecimal supTaxCost,
    LocalDateTime paymentDate,
    LocalDateTime orderDate,
    LocalDateTime acceptedDate,
    String shippingPaidBy,
    boolean countShippingFee) {}
