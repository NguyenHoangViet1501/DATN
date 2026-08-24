package com.leadsgen.accounting.costreport.suppliercost.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Ghi chú kế toán cho 1 package của lần đối soát. {@code note} rỗng/null = xoá ghi chú. */
public record SupplierCostNoteRequest(
    @NotBlank String orderId, @NotBlank String packageId, @Size(max = 1000) String note) {}
