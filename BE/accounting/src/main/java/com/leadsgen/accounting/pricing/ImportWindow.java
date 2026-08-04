package com.leadsgen.accounting.pricing;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Cửa sổ hiệu lực 1 lần import giá XƯỞNG (nhập từ form upload): START bắt buộc, END tùy chọn, áp
 * cho TOÀN BỘ dòng trong file = 1 window. Đối soát chọn giá theo payment_date (window apply_from
 * lớn nhất mà &lt;= payment_date và (apply_to NULL hoặc &gt;= payment_date)).
 *
 * <p>Chuẩn hoá END "chỉ chọn ngày" (giờ = 00:00) → CUỐI NGÀY 23:59:59.999999 để "trong ngày end"
 * vẫn còn hiệu lực (đúng ví dụ nghiệp vụ "trong ngày 5–10"); ai cần mốc giờ chính xác thì nhập kèm
 * giờ.
 */
public record ImportWindow(LocalDateTime applyFrom, LocalDateTime applyTo) {

  /** Cuối ngày với độ chính xác micro-giây (khớp DATETIME(6), tránh round lên ngày kế). */
  private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59, 999_999_000);

  public static ImportWindow of(LocalDateTime applyFrom, LocalDateTime applyTo) {
    LocalDateTime end =
        (applyTo != null && applyTo.toLocalTime().equals(LocalTime.MIDNIGHT))
            ? applyTo.toLocalDate().atTime(END_OF_DAY)
            : applyTo;
    return new ImportWindow(applyFrom, end);
  }
}
