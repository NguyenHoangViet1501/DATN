package com.leadsgen.accounting.tax.importtax.calc;

import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chọn CỬA SỔ thuế nhập khẩu thắng cho một mốc thời gian — dùng chung cho đối soát (theo
 * payment_date của dòng) và trang quản lý thuế (xem theo 1 ngày), để hai nơi không bao giờ lệch nhau.
 *
 * <p>Chỉ xét các cửa sổ CHƯA thu hồi: bản ghi có {@code deleted = true} đã bị loại từ lúc nạp
 * ({@code findByDeletedFalse}), nên thu hồi một đợt import = đợt đó không còn tồn tại với luật này.
 *
 * <p>Thuần tính toán: không repository, nhận dữ liệu đã nạp sẵn qua tham số.
 */
public final class ImportTaxWindowPicker {

  private ImportTaxWindowPicker() {}

  /**
   * Cửa sổ thắng trong {@code rows} (các bản ghi CỦA CÙNG 1 variant + calc_type) cho mốc {@code at}:
   * apply_from lớn nhất mà {@code apply_from <= at <= apply_to} (apply_to null = mở).
   *
   * <p>KHÔNG có cửa sổ nào chứa {@code at} → trả null, tức <b>chưa tới ngày hiệu lực thì KHÔNG thu
   * thuế</b>. Cố ý KHÁC bảng giá xưởng (bên đó rơi về cửa sổ nền để đơn cũ không mất giá): thiếu giá
   * thì đơn hỏng, còn thuế chỉ là khoản chưa phát sinh. Trước khi có luật này, SKU chỉ còn cửa sổ
   * 14/8 vẫn bị thu cho đơn thanh toán 10/8 (xem A26756-CT-5834357).
   */
  public static VariantImportTax pick(Collection<VariantImportTax> rows, LocalDateTime at) {
    if (rows == null || at == null) {
      return null;
    }
    VariantImportTax best = null;
    for (VariantImportTax r : rows) {
      LocalDateTime from = r.getApplyFrom();
      if (from == null || from.isAfter(at)) {
        continue;
      }
      if (r.getApplyTo() != null && r.getApplyTo().isBefore(at)) {
        continue;
      }
      if (best == null || from.isAfter(best.getApplyFrom())) {
        best = r;
      }
    }
    return best;
  }

  /**
   * Gom {@code rows} theo variant rồi chọn cửa sổ ĐANG ÁP của từng variant tại mốc {@code at}.
   * Variant không có cửa sổ nào hiệu lực tại mốc đó thì KHÔNG có mặt trong kết quả.
   */
  public static Map<String, VariantImportTax> pickByVariant(
      Collection<VariantImportTax> rows, LocalDateTime at) {
    Map<String, List<VariantImportTax>> byVariant = new HashMap<>();
    if (rows != null) {
      for (VariantImportTax r : rows) {
        byVariant.computeIfAbsent(r.getVariantId(), k -> new java.util.ArrayList<>()).add(r);
      }
    }
    Map<String, VariantImportTax> out = new HashMap<>();
    for (Map.Entry<String, List<VariantImportTax>> e : byVariant.entrySet()) {
      VariantImportTax win = pick(e.getValue(), at);
      if (win != null) {
        out.put(e.getKey(), win);
      }
    }
    return out;
  }
}
