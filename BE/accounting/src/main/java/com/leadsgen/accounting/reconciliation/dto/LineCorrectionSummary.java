package com.leadsgen.accounting.reconciliation.dto;

/**
 * Kết quả import file sửa đối soát: tổng dòng trong file, số dòng thực sự đổi giá trị, số order bị
 * ảnh hưởng, và trong đó bao nhiêu order chuyển sang KHỚP. JSON key → snake_case.
 */
public record LineCorrectionSummary(
    int rowsInFile, int linesEdited, int ordersAffected, int ordersMatched) {}
