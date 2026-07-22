package com.leadsgen.accounting.costreport.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body lưu ghi chú (note) cho 1 package trong đối soát giá vốn. */
public record CostNoteRequest(
    @NotBlank @Size(max = 64) String orderId,
    @Size(max = 64) String packageId,
    @Size(max = 2000) String note) {}
