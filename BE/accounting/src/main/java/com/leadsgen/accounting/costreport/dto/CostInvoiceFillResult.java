package com.leadsgen.accounting.costreport.dto;

import java.util.List;

/**
 * Kết quả nút "Fill hoá đơn" của kỳ invoice theo tháng.
 *
 * @param packagesTotal số cặp (order, package) có trong kỳ — tức số package cần tìm hoá đơn
 * @param packagesFilled số cặp tìm được hoá đơn ở các lần đối soát giá vốn đã hoàn thành
 * @param packagesNotFound số cặp KHÔNG tìm được (chưa đối soát giá vốn, hoặc đã đối soát nhưng chưa
 *     hoàn thành / payment date ngoài tháng)
 * @param packagesCleared số cặp ĐÃ BỊ GỠ số của lần fill trước vì lần này không còn nguồn hợp lệ —
 *     tập con của {@code packagesNotFound}; báo riêng để kế toán biết bảng vừa mất số
 * @param conflicts cảnh báo package có NHIỀU số hoá đơn khác nhau (vẫn fill hoá đơn đầu)
 */
public record CostInvoiceFillResult(
    int packagesTotal,
    int packagesFilled,
    int packagesNotFound,
    int packagesCleared,
    List<String> conflicts) {}
