package com.leadsgen.accounting.reconciliation.history.calc;

/**
 * 1 mục thay đổi của 1 đơn trong 1 đợt.
 *
 * @param field STATUS | TIER | BASE | SHIP | TAX | SCAN | DISCOUNT | TOTAL | PAID | DIFF | NOTE |
 *     LINES (chỉ đổi chi tiết dòng, số tổng của đơn không đổi)
 * @param before giá trị trước đợt dạng chữ; {@code null} = chưa có (đơn mới / ô trống)
 * @param after giá trị sau đợt dạng chữ; {@code null} = không còn
 */
public record HistoryChange(String orderId, String field, String before, String after) {}
