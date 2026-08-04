package com.leadsgen.accounting.tax.vat.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Xem trước đồng bộ seller miễn VAT từ Oracle (không đổi dữ liệu). {@code total} = số dòng Oracle
 * hợp lệ; {@code willInsert}/{@code willUpdate} = sẽ thêm/cập nhật thành approved; {@code willDelete}
 * = seller approved hiện tại sẽ bị chuyển 'deleted'. {@code rows} cắt tối đa {@code cap} dòng để
 * payload nhẹ ({@code truncated}=true nếu bị cắt). Wire key → snake_case.
 */
public record VatExemptPreviewResponse(
    int total,
    int willInsert,
    int willUpdate,
    int willDelete,
    boolean truncated,
    List<Row> rows) {

  /** 1 dòng seller miễn VAT lấy từ Oracle để hiển thị xem trước (cùng shape với response list). */
  public record Row(
      String id,
      String userId,
      String vatNumber,
      String countryCode,
      String company,
      boolean valid,
      String state,
      LocalDate sourceCreated,
      LocalDate sourceUpdated) {

    public static Row from(VatExemptSellerRow r) {
      return new Row(
          r.id(),
          r.userId(),
          r.vatNumber(),
          r.countryCode(),
          r.company(),
          r.valid(),
          r.state(),
          r.sourceCreated(),
          r.sourceUpdated());
    }
  }
}
