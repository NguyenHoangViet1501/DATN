package com.leadsgen.accounting.costreport.suppliercost;

import java.util.UUID;

/**
 * Sự kiện phát khi tạo 1 lần đối soát giá vốn tự tính → worker @Async nạp và tính nền.
 *
 * @param workshopContent file invoice xưởng nạp KÈM ngay lúc import (null = áp sau ở trang kết quả)
 */
public record SupplierCostReconSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, byte[] workshopContent, String workshopFile) {}
