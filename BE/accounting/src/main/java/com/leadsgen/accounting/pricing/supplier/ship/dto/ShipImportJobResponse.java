package com.leadsgen.accounting.pricing.supplier.ship.dto;

import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipImportJob;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/** 1 dòng lịch sử import giá ship trả sup. {@code revokedAt} != null = đã thu hồi. */
public record ShipImportJobResponse(
    UUID id,
    String workshopKey,
    String sourceFile,
    LocalDateTime applyFrom,
    LocalDateTime applyTo,
    int countryRows,
    int priceRows,
    int replacedRows,
    Instant revokedAt,
    Instant createdAt) {

  public static ShipImportJobResponse from(SupplierShipImportJob job) {
    return new ShipImportJobResponse(
        job.getId(),
        job.getWorkshopKey(),
        job.getSourceFile(),
        job.getApplyFrom(),
        job.getApplyTo(),
        job.getCountryRows(),
        job.getPriceRows(),
        job.getReplacedRows(),
        job.getRevokedAt(),
        job.getCreatedAt());
  }
}
