package com.leadsgen.accounting.dashboard;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Quy kỳ xem của Dashboard ({@code period} + {@code from}/{@code to}) về khoảng ngày cụ thể, rồi
 * chia khoảng đó thành các MỐC của biểu đồ xu hướng (doc dashboard_analytics_mapping §2.6).
 *
 * <p>Độ mịn theo yêu cầu nghiệp vụ: tuần = 7 mốc/ngày (T2…CN), tháng = 4 mốc/tuần (Tuần 1…Tuần 4 —
 * 1-7, 8-14, 15-21, 22→hết tháng), năm = 12 mốc/tháng (T1…T12). Kỳ tuỳ chọn tự chọn độ mịn theo độ
 * dài để biểu đồ không bị quá dày.
 *
 * <p>Hàm thuần (§1.9) — nhận {@code today} từ ngoài để test được, không tự gọi {@code
 * LocalDate.now()}.
 */
public final class DashboardPeriodResolver {

  /** Số mốc tối đa khi kỳ tuỳ chọn chia theo ngày; dài hơn thì chuyển sang chia theo tuần. */
  private static final int MAX_DAILY_POINTS = 31;

  /** Số mốc tối đa khi kỳ tuỳ chọn chia theo tuần; dài hơn thì chuyển sang chia theo tháng. */
  private static final int MAX_WEEKLY_POINTS = 16;

  private static final int DAYS_PER_WEEK = 7;
  private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("dd/MM");

  public static final String WEEK = "week";
  public static final String MONTH = "month";
  public static final String YEAR = "year";
  public static final String CUSTOM = "custom";

  private DashboardPeriodResolver() {}

  /**
   * Kỳ đã chốt: tên kỳ + khoảng ngày đóng ở hai đầu.
   *
   * @param name "week" | "month" | "year" | "custom"
   */
  public record Period(String name, LocalDate startDate, LocalDate endDate) {

    /** Số ngày của kỳ (tính cả 2 đầu) — dùng suy ra kỳ liền trước để tính % tăng trưởng. */
    public long lengthInDays() {
      return ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    /** Kỳ liền trước cùng độ dài, sát ngay trước {@code startDate}. */
    public Period previous() {
      long days = lengthInDays();
      return new Period(name, startDate.minusDays(days), startDate.minusDays(1));
    }
  }

  /** 1 mốc của biểu đồ: nhãn hiển thị + khoảng ngày đóng ở hai đầu mà mốc đó gom. */
  public record Bucket(String label, LocalDate startInclusive, LocalDate endInclusive) {

    /** Ngày trong mốc? (dùng khi rải số liệu ngày vào mốc). */
    public boolean contains(LocalDate day) {
      return !day.isBefore(startInclusive) && !day.isAfter(endInclusive);
    }
  }

  /**
   * Chốt kỳ xem. Ưu tiên {@code from}/{@code to} người dùng chọn (→ "custom"); chỉ có 1 trong 2 thì
   * đầu còn thiếu lấy theo kỳ nhanh tương ứng. Không có ngày nào → theo {@code period} (mặc định
   * "month"). {@code from} &gt; {@code to} thì đảo lại cho khỏi ra kỳ rỗng.
   */
  public static Period resolve(String period, LocalDate from, LocalDate to, LocalDate today) {
    String name = period == null ? "" : period.trim().toLowerCase(Locale.ROOT);
    Period quick = quickPeriod(name, today);
    if (from == null && to == null) {
      return quick;
    }
    LocalDate start = from == null ? quick.startDate() : from;
    LocalDate end = to == null ? quick.endDate() : to;
    if (start.isAfter(end)) {
      LocalDate swap = start;
      start = end;
      end = swap;
    }
    return new Period(CUSTOM, start, end);
  }

  /** Khoảng ngày của các nút bấm nhanh Tuần / Tháng / Năm (mặc định: tháng hiện tại). */
  private static Period quickPeriod(String name, LocalDate today) {
    if (WEEK.equals(name)) {
      LocalDate monday = today.with(DayOfWeek.MONDAY);
      return new Period(WEEK, monday, monday.plusDays(6));
    }
    if (YEAR.equals(name)) {
      return new Period(YEAR, today.withDayOfYear(1), today.withDayOfYear(today.lengthOfYear()));
    }
    return new Period(MONTH, today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()));
  }

  /** Chia kỳ thành các mốc của biểu đồ xu hướng. Luôn trả ít nhất 1 mốc. */
  public static List<Bucket> buckets(Period period) {
    return switch (period.name()) {
      case WEEK -> dailyBuckets(period, DashboardPeriodResolver::weekdayLabel);
      case MONTH -> monthWeekBuckets(period);
      case YEAR -> monthlyBuckets(period);
      default -> customBuckets(period);
    };
  }

  /** Kỳ tuỳ chọn: ngắn chia theo ngày, vừa chia theo tuần, dài chia theo tháng. */
  private static List<Bucket> customBuckets(Period period) {
    long days = period.lengthInDays();
    if (days <= MAX_DAILY_POINTS) {
      return dailyBuckets(period, DAY_LABEL::format);
    }
    if (days <= (long) MAX_WEEKLY_POINTS * DAYS_PER_WEEK) {
      return fixedChunkBuckets(period);
    }
    return monthlyBuckets(period);
  }

  /** Mỗi ngày 1 mốc. */
  private static List<Bucket> dailyBuckets(
      Period period, java.util.function.Function<LocalDate, String> labeller) {
    List<Bucket> buckets = new ArrayList<>();
    for (LocalDate day = period.startDate();
        !day.isAfter(period.endDate());
        day = day.plusDays(1)) {
      buckets.add(new Bucket(labeller.apply(day), day, day));
    }
    return buckets;
  }

  /**
   * Tháng: đúng 4 mốc "Tuần 1…Tuần 4" theo ngày trong tháng (1-7, 8-14, 15-21, 22→hết) — không cắt
   * theo tuần lịch để tháng nào cũng ra 4 cột đều nhau. Mốc bị cắt cụt bởi kỳ (vd lọc nửa tháng)
   * thì bỏ qua.
   */
  private static List<Bucket> monthWeekBuckets(Period period) {
    List<Bucket> buckets = new ArrayList<>();
    LocalDate firstOfMonth = period.startDate().withDayOfMonth(1);
    for (int week = 0; week < 4; week++) {
      LocalDate start = firstOfMonth.plusDays((long) week * DAYS_PER_WEEK);
      LocalDate end =
          week == 3
              ? firstOfMonth.withDayOfMonth(firstOfMonth.lengthOfMonth())
              : start.plusDays(DAYS_PER_WEEK - 1L);
      LocalDate clampedStart = start.isBefore(period.startDate()) ? period.startDate() : start;
      LocalDate clampedEnd = end.isAfter(period.endDate()) ? period.endDate() : end;
      if (!clampedStart.isAfter(clampedEnd)) {
        buckets.add(new Bucket("Tuần " + (week + 1), clampedStart, clampedEnd));
      }
    }
    return buckets.isEmpty() ? dailyBuckets(period, DAY_LABEL::format) : buckets;
  }

  /** Mỗi tháng 1 mốc ("T7/2026"); mốc đầu/cuối bị kỳ cắt thì lấy phần giao. */
  private static List<Bucket> monthlyBuckets(Period period) {
    List<Bucket> buckets = new ArrayList<>();
    LocalDate cursor = period.startDate().withDayOfMonth(1);
    while (!cursor.isAfter(period.endDate())) {
      LocalDate monthEnd = cursor.withDayOfMonth(cursor.lengthOfMonth());
      LocalDate start = cursor.isBefore(period.startDate()) ? period.startDate() : cursor;
      LocalDate end = monthEnd.isAfter(period.endDate()) ? period.endDate() : monthEnd;
      buckets.add(new Bucket("T" + cursor.getMonthValue() + "/" + cursor.getYear(), start, end));
      cursor = cursor.plusMonths(1);
    }
    return buckets;
  }

  /** Chia đều theo khối 7 ngày kể từ đầu kỳ (kỳ tuỳ chọn dài vừa). */
  private static List<Bucket> fixedChunkBuckets(Period period) {
    List<Bucket> buckets = new ArrayList<>();
    LocalDate cursor = period.startDate();
    while (!cursor.isAfter(period.endDate())) {
      LocalDate end = cursor.plusDays(DAYS_PER_WEEK - 1L);
      LocalDate clampedEnd = end.isAfter(period.endDate()) ? period.endDate() : end;
      buckets.add(new Bucket(DAY_LABEL.format(cursor), cursor, clampedEnd));
      cursor = clampedEnd.plusDays(1);
    }
    return buckets;
  }

  /** Nhãn thứ trong tuần kiểu Việt Nam: T2…T7, CN. */
  private static String weekdayLabel(LocalDate day) {
    return day.getDayOfWeek() == DayOfWeek.SUNDAY
        ? "CN"
        : "T" + (day.getDayOfWeek().getValue() + 1);
  }
}
