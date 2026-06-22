package com.leadsgen.accounting.product.dto;

import java.util.List;

/** Kết quả import "Update sản phẩm" (nội bộ, importer → job). */
public record ProductUpdateSummary(
    String sourceFile,
    int rowsTotal,
    int variantsCreated,
    int variantsUpdated,
    int variantsUnchanged,
    int productsCreated,
    int categoriesCreated,
    int locationsCreated,
    int locationsUpdated,
    int rowsSkipped,
    List<String> skipReasons,
    /** Lịch sử chi tiết từng thay đổi (tạo/xoá/đổi sku/đổi location...) để xem lại đã update gì. */
    List<ProductUpdateDetail> details) {}
