package com.leadsgen.accounting.costreport.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Yêu cầu đổi tên hiển thị của job đối soát giá vốn. */
public record CostJobRenameRequest(@NotBlank @Size(max = 255) String name) {}
