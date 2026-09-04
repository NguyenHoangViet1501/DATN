package com.leadsgen.accounting.pricing.supplier.ship.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Kết quả import giá ship theo cân (chạy ĐỒNG BỘ — file chỉ vài chục dòng nước).
 *
 * @param rows số nước × nhóm sản phẩm đã đọc
 * @param prices số BẬC giá đã ghi
 * @param deactivated số dòng của đợt cũ bị tắt khi re-import cùng đợt
 */
public record ShipWeightImportResponse(
    UUID batchId,
    String workshopKey,
    String sourceFile,
    LocalDateTime applyFrom,
    LocalDateTime applyTo,
    int rows,
    int prices,
    int deactivated) {}
