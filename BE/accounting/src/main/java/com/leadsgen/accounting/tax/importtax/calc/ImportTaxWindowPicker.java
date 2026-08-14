package com.leadsgen.accounting.tax.importtax.calc;

import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chọn CỬA SỔ thuế nhập khẩu thắng cho một mốc thời gian — dùng chung cho đối soát (theo
 * payment_date của dòng) và trang quản lý thuế (xem theo 1 ngày). Thuật toán chọn window dùng lại
 * {@link PriceWindowResolver} để thuế và bảng giá xưởng luôn hiểu "áp dụng từ ngày" y như nhau.
 *
 * <p>Thuần tính toán: không repository, nhận dữ liệu đã nạp sẵn qua tham số.
 */
public final class ImportTaxWindowPicker {

  private ImportTaxWindowPicker() {}

  /**
   * Cửa sổ thắng trong {@code rows} (các bản ghi CỦA CÙNG 1 variant + calc_type) cho mốc {@code at}:
   * apply_from lớn nhất mà {@code apply_from <= at <= apply_to} (apply_to null = mở). Mốc trước mọi
   * cửa sổ hoặc {@code at} null → cửa sổ apply_from NHỎ NHẤT (nền) để không mất cấu hình thuế cũ.
   * Rỗng/null → null.
   */
  public static VariantImportTax pick(Collection<VariantImportTax> rows, LocalDateTime at) {
    if (rows == null || rows.isEmpty()) {
      return null;
    }
    Map<LocalDateTime, LocalDateTime> ends = new HashMap<>();
    Map<LocalDateTime, VariantImportTax> byFrom = new HashMap<>();
    for (VariantImportTax r : rows) {
      if (r.getApplyFrom() == null) {
        continue;
      }
      ends.put(r.getApplyFrom(), r.getApplyTo());
      byFrom.put(r.getApplyFrom(), r);
    }
    LocalDateTime chosen = PriceWindowResolver.resolveStart(ends, at);
    return chosen == null ? null : byFrom.get(chosen);
  }

  /**
   * Như {@link #pick} nhưng KHÔNG rơi về cửa sổ nền: mốc {@code at} phải nằm THẬT trong một cửa sổ,
   * ngoài ra trả null. Dùng cho màn hình TRA CỨU "thuế đang áp tại ngày X" — xem ngày trước khi thuế
   * có hiệu lực thì phải thấy trống, không được hiện mức của kỳ sau.
   */
  public static VariantImportTax pickStrict(Collection<VariantImportTax> rows, LocalDateTime at) {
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
   * Gom {@code rows} theo variant rồi chọn cửa sổ ĐANG ÁP THẬT của từng variant tại mốc {@code at}
   * (dùng {@link #pickStrict}). Dùng cho trang tra cứu thuế theo ngày.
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
      VariantImportTax win = pickStrict(e.getValue(), at);
      if (win != null) {
        out.put(e.getKey(), win);
      }
    }
    return out;
  }
}
