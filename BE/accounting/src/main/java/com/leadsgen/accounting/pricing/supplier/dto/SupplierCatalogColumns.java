package com.leadsgen.accounting.pricing.supplier.dto;

import java.util.List;

/**
 * Bộ cột của bảng giá trả sup: phí mặt in + dịch vụ thêm (union toàn DB, đã sắp thứ tự) và ship
 * (chỉ method-zone CÓ giá trong tập đang xem). Key khớp {@link SupplierPriceCells}.
 */
public record SupplierCatalogColumns(
    List<String> printFees, List<String> addons, List<String> shipping) {}
