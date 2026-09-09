package com.leadsgen.accounting.pricing.supplier.ship.dto;

import java.time.LocalDateTime;

/**
 * Một xưởng ĐANG CÓ giá ship theo cân — FE dựng dropdown chọn xưởng từ danh sách này.
 *
 * @param workshopKey tag/tên xưởng đã chọn lúc import
 * @param windows số đợt giá đang lưu
 * @param latestApplyFrom mốc bắt đầu của đợt mới nhất
 */
public record ShipWeightWorkshopResponse(
    String workshopKey, int windows, LocalDateTime latestApplyFrom) {}
