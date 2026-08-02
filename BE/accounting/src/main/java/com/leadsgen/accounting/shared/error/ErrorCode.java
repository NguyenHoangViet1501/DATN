package com.leadsgen.accounting.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi nghiệp vụ — mỗi lỗi có code ổn định (client switch theo code, không phụ thuộc message) +
 * HTTP status + message mặc định (§1.16/§1.17). KHÔNG ném message trần; luôn gắn ErrorCode.
 */
public enum ErrorCode {
  // Chung
  SUCCESS(HttpStatus.OK, "Thành công"),
  VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ"),
  RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Lỗi hệ thống"),

  // Pricing / import giá bán
  PRICE_IMPORT_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Import giá bán thất bại"),
  PRICE_IMPORT_JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy job import"),

  // Sale report / đối soát doanh thu
  SALE_REPORT_IMPORT_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Import Sale report thất bại"),
  SALE_REPORT_IMPORT_JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy job import Sale report"),
  SALE_REPORT_IMPORT_JOB_COMPLETED(
      HttpStatus.UNPROCESSABLE_ENTITY, "Đối soát đã hoàn thành — không xoá được"),
  RECONCILIATION_CORRECTION_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Import sửa đối soát thất bại"),
  REFUND_IMPORT_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Import file refund thất bại"),

  // Đối soát giá vốn
  COST_REPORT_IMPORT_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Import file giá vốn thất bại"),
  COST_IMPORT_JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy job import giá vốn"),
  COST_IMPORT_JOB_COMPLETED(
      HttpStatus.UNPROCESSABLE_ENTITY, "Đối soát đã hoàn thành — không xoá được"),

  // Update sản phẩm (đồng bộ master từ data server)
  PRODUCT_UPDATE_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Cập nhật sản phẩm thất bại"),
  PRODUCT_UPDATE_JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy job cập nhật sản phẩm"),

  // Truy vấn Oracle (nguồn data master read-only)
  ORACLE_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "Kết nối Oracle chưa được cấu hình"),
  ORACLE_QUERY_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "Truy vấn Oracle thất bại"),

  // Seller tier
  SELLER_TIER_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy kỳ tier seller"),

  // Seller miễn VAT
  VAT_EXEMPT_SELLER_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy seller miễn VAT"),
  VAT_EXEMPT_SELLER_USER_EXISTS(
      HttpStatus.CONFLICT, "User ID đã tồn tại trong danh sách seller miễn VAT (approved)"),

  // Auth
  EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email đã được đăng ký"),
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Email hoặc mật khẩu không đúng"),
  USER_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng");

  private final HttpStatus httpStatus;
  private final String defaultMessage;

  ErrorCode(HttpStatus httpStatus, String defaultMessage) {
    this.httpStatus = httpStatus;
    this.defaultMessage = defaultMessage;
  }

  public HttpStatus httpStatus() {
    return httpStatus;
  }

  public String defaultMessage() {
    return defaultMessage;
  }
}
