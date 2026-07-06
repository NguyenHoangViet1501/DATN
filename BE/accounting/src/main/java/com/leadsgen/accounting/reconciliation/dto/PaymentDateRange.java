package com.leadsgen.accounting.reconciliation.dto;

import java.time.LocalDate;

/**
 * Khoảng payment_date (min–max theo NGÀY) của 1 job — dùng đặt tên file xuất theo ngày doanh thu thay
 * vì job id. Cả hai field null khi job chưa có order nào có payment_date.
 */
public record PaymentDateRange(LocalDate min, LocalDate max) {}
