package com.leadsgen.accounting.product.dto;

import java.util.List;

/**
 * Bộ cột giá CỐ ĐỊNH toàn cục (union toàn DB) để mọi trang hiển thị cùng cấu trúc. tiers luôn đủ 6
 * bậc; sideFees/addons/shipping = mọi loại đang có trong DB (đã sắp thứ tự). Key khớp
 * {@link PricedCells}.
 */
public record CatalogColumns(
    List<String> tiers, List<String> sideFees, List<String> addons, List<String> shipping) {}
