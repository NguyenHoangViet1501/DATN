package com.leadsgen.accounting.pricing.dto;

import com.leadsgen.accounting.pricing.ImportDetail;
import java.util.List;

/** Kết quả import (nội bộ, worker → job). {@code details} = các mục created/skipped có cấu trúc. */
public record ImportSummaryResponse(
    String locationId,
    String sourceFile,
    int rowsTotal,
    int variantsPriced,
    int variantsCreated,
    int productsCreated,
    int rowsSkipped,
    List<ImportDetail> details) {}
