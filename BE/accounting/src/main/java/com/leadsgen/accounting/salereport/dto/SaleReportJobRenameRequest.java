package com.leadsgen.accounting.salereport.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Yêu cầu đổi tên hiển thị của job đối soát doanh thu. */
public record SaleReportJobRenameRequest(@NotBlank @Size(max = 255) String name) {}
