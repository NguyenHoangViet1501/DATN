package com.leadsgen.accounting.seller.dto;

import java.util.List;

/** Trang danh sách tier seller (§1.16 list shape). */
public record SellerTierPageResponse(
    List<SellerTierResponse> items, int page, int size, long totalElements, int totalPages) {}
