package com.leadsgen.accounting.pricing.exception;

/** Lỗi nghiệp vụ khi import file giá bán (file sai định dạng, thiếu cột bắt buộc...). */
public class PriceImportException extends RuntimeException {

  public PriceImportException(String message) {
    super(message);
  }

  public PriceImportException(String message, Throwable cause) {
    super(message, cause);
  }
}
