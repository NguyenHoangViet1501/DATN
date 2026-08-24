package com.leadsgen.accounting.costreport.suppliercost.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Yêu cầu đổi tên hiển thị của lần đối soát giá vốn tự tính (mặc định lấy theo tên file import).
 */
public record SupplierCostRenameRequest(@NotBlank @Size(max = 255) String name) {}
