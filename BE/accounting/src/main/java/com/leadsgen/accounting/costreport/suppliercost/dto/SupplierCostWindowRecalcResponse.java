package com.leadsgen.accounting.costreport.suppliercost.dto;

/**
 * Kết quả tính lại các package đã chọn theo một đợt giá.
 *
 * @param packages số package đã tính lại
 * @param lines số dòng đã tính lại
 * @param stillMissingPrice số dòng VẪN thiếu giá (đợt được chọn không có giá cho SKU đó)
 * @param matchedPackages số package sau khi tính lại đã KHỚP
 * @param guessedTaxFlagLines số dòng phải ĐOÁN cờ thuế vì import trước khi hệ thống lưu 2 cờ này —
 *     &gt; 0 thì thuế của các dòng đó có thể lệch so với lần đối soát đầu
 */
public record SupplierCostWindowRecalcResponse(
    int packages, int lines, int stillMissingPrice, int matchedPackages, int guessedTaxFlagLines) {}
