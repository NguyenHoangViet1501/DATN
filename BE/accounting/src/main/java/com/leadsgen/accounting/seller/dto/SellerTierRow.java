package com.leadsgen.accounting.seller.dto;

import java.time.LocalDateTime;

/** Dữ liệu của 1 dòng seller tier sau khi parse từ file CSV. */
public record SellerTierRow(
    String sellerId,
    String sellerName,
    String sellerEmail,
    Integer tier,
    LocalDateTime effectiveFrom,
    LocalDateTime effectiveTo) {}
