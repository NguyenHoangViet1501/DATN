package com.leadsgen.accounting.salereport.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** Body tạo job Sale report: khoảng ngày đặt hàng (from..to, bao trọn ngày to). */
public record SaleReportJobRequest(@NotNull LocalDate from, @NotNull LocalDate to) {}
