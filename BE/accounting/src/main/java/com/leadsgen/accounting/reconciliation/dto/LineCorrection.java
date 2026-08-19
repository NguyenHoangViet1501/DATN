package com.leadsgen.accounting.reconciliation.dto;

import java.math.BigDecimal;

/**
 * 1 dòng sửa tay từ file kế toán xuất ra (đơn chưa khớp) rồi sửa lại số tự tính. Khóa định danh
 * dòng = (orderId, packageId, shippingSeq, sku). Các số {@code null} = cột để trống / không sửa.
 *
 * <p>Ba NHÓM sửa loại trừ nhau trong cùng 1 đơn — mỗi lần import chỉ được dùng một nhóm:
 *
 * <ul>
 *   <li>{@code tier} != null: tính lại đơn theo bảng giá của tier đó.
 *   <li>{@code discountSelf} != null: tính lại đơn với discount mới (số TUYỆT ĐỐI, không phải %).
 *   <li>{@code baseSelf}/{@code shipSelf}/{@code taxSelf}/{@code scanSelf}: ghi đè thẳng số của dòng.
 * </ul>
 *
 * Lý do loại trừ: hai nhóm đầu TÍNH LẠI cả đơn, còn nhóm sau GHI ĐÈ số — trộn chung thì số vừa tính
 * lại bị số sửa tay đắp lên, kết quả không đoán được.
 */
public record LineCorrection(
    String orderId,
    String packageId,
    String shippingSeq,
    String sku,
    BigDecimal baseSelf,
    BigDecimal shipSelf,
    BigDecimal taxSelf,
    BigDecimal scanSelf,
    BigDecimal discountSelf,
    Integer tier,
    String note) {}
