package com.leadsgen.accounting.reconciliation.dto;

import jakarta.validation.constraints.Size;

/** Body lưu ghi chú (note) cho 1 seller trong báo cáo Seller. */
public record SellerNoteRequest(@Size(max = 2000) String note) {}
