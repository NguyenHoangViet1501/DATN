package com.leadsgen.accounting.pricing.exception;

/** Không tìm thấy job import theo id → 404. */
public class PriceImportJobNotFoundException extends RuntimeException {

  public PriceImportJobNotFoundException(String message) {
    super(message);
  }
}
