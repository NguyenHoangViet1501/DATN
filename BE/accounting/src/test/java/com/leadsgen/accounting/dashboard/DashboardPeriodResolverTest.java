package com.leadsgen.accounting.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Bucket;
import com.leadsgen.accounting.dashboard.DashboardPeriodResolver.Period;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Quy kỳ xem + chia mốc biểu đồ của Dashboard (hàm thuần, không cần DB). */
class DashboardPeriodResolverTest {

  /** Thứ hai 2026-07-27 — mốc "hôm nay" cố định để test không phụ thuộc ngày chạy. */
  private static final LocalDate TODAY = LocalDate.of(2026, 7, 27);

  @Nested
  @DisplayName("resolve — chốt khoảng ngày của kỳ")
  class Resolve {

    @Test
    @DisplayName("period=week → thứ 2 đến chủ nhật của tuần hiện tại")
    void weekSpansMondayToSunday() {
      Period period = DashboardPeriodResolver.resolve("week", null, null, TODAY);

      assertThat(period.name()).isEqualTo("week");
      assertThat(period.startDate()).isEqualTo(LocalDate.of(2026, 7, 27));
      assertThat(period.endDate()).isEqualTo(LocalDate.of(2026, 8, 2));
      assertThat(period.lengthInDays()).isEqualTo(7);
    }

    @Test
    @DisplayName("period rỗng/không hợp lệ → mặc định tháng hiện tại")
    void defaultsToCurrentMonth() {
      Period period = DashboardPeriodResolver.resolve(null, null, null, TODAY);

      assertThat(period.name()).isEqualTo("month");
      assertThat(period.startDate()).isEqualTo(LocalDate.of(2026, 7, 1));
      assertThat(period.endDate()).isEqualTo(LocalDate.of(2026, 7, 31));
    }

    @Test
    @DisplayName("period=year → 01/01 đến 31/12")
    void yearSpansWholeYear() {
      Period period = DashboardPeriodResolver.resolve("year", null, null, TODAY);

      assertThat(period.startDate()).isEqualTo(LocalDate.of(2026, 1, 1));
      assertThat(period.endDate()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("có from/to → chuyển sang kỳ tuỳ chọn, đảo lại nếu nhập ngược")
    void explicitDatesBecomeCustomAndAreOrdered() {
      Period period =
          DashboardPeriodResolver.resolve(
              "month", LocalDate.of(2026, 6, 30), LocalDate.of(2026, 6, 1), TODAY);

      assertThat(period.name()).isEqualTo("custom");
      assertThat(period.startDate()).isEqualTo(LocalDate.of(2026, 6, 1));
      assertThat(period.endDate()).isEqualTo(LocalDate.of(2026, 6, 30));
    }

    @Test
    @DisplayName("kỳ liền trước có cùng độ dài và kết thúc ngay trước kỳ hiện tại")
    void previousPeriodIsAdjacentAndSameLength() {
      Period previous = DashboardPeriodResolver.resolve("week", null, null, TODAY).previous();

      assertThat(previous.startDate()).isEqualTo(LocalDate.of(2026, 7, 20));
      assertThat(previous.endDate()).isEqualTo(LocalDate.of(2026, 7, 26));
    }
  }

  @Nested
  @DisplayName("buckets — chia mốc biểu đồ xu hướng")
  class Buckets {

    @Test
    @DisplayName("tuần → 7 mốc theo ngày, nhãn T2…CN")
    void weekHasSevenDailyPoints() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve("week", null, null, TODAY));

      assertThat(buckets).hasSize(7);
      assertThat(buckets.stream().map(Bucket::label))
          .containsExactly("T2", "T3", "T4", "T5", "T6", "T7", "CN");
      assertThat(buckets.get(0).startInclusive()).isEqualTo(buckets.get(0).endInclusive());
    }

    @Test
    @DisplayName("tháng → đúng 4 mốc Tuần 1..4, mốc cuối chạy tới hết tháng")
    void monthHasFourWeeklyPoints() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve("month", null, null, TODAY));

      assertThat(buckets.stream().map(Bucket::label))
          .containsExactly("Tuần 1", "Tuần 2", "Tuần 3", "Tuần 4");
      assertThat(buckets.get(0).startInclusive()).isEqualTo(LocalDate.of(2026, 7, 1));
      assertThat(buckets.get(0).endInclusive()).isEqualTo(LocalDate.of(2026, 7, 7));
      assertThat(buckets.get(3).startInclusive()).isEqualTo(LocalDate.of(2026, 7, 22));
      assertThat(buckets.get(3).endInclusive()).isEqualTo(LocalDate.of(2026, 7, 31));
    }

    @Test
    @DisplayName("tháng 2 (28 ngày) vẫn ra đúng 4 mốc, không hụt ngày nào")
    void shortMonthStillHasFourPointsCoveringEveryDay() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve("month", null, null, LocalDate.of(2026, 2, 10)));

      assertThat(buckets).hasSize(4);
      assertThat(buckets.get(3).endInclusive()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    @DisplayName("năm → 12 mốc theo tháng")
    void yearHasTwelveMonthlyPoints() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve("year", null, null, TODAY));

      assertThat(buckets).hasSize(12);
      assertThat(buckets.get(0).label()).isEqualTo("T1/2026");
      assertThat(buckets.get(11).label()).isEqualTo("T12/2026");
      assertThat(buckets.get(11).endInclusive()).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("kỳ tuỳ chọn ngắn → chia theo ngày")
    void shortCustomRangeIsDaily() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve(
                  "custom", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 5), TODAY));

      assertThat(buckets).hasSize(5);
      assertThat(buckets.get(0).label()).isEqualTo("01/07");
    }

    @Test
    @DisplayName("kỳ tuỳ chọn dài → chia theo tháng, không đẻ ra hàng trăm mốc")
    void longCustomRangeFallsBackToMonthly() {
      List<Bucket> buckets =
          DashboardPeriodResolver.buckets(
              DashboardPeriodResolver.resolve(
                  "custom", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), TODAY));

      assertThat(buckets).hasSize(6);
      assertThat(buckets.get(0).startInclusive()).isEqualTo(LocalDate.of(2026, 1, 1));
      assertThat(buckets.get(5).endInclusive()).isEqualTo(LocalDate.of(2026, 6, 30));
    }

    @Test
    @DisplayName("các mốc phủ kín kỳ, không chồng lấn")
    void bucketsCoverPeriodWithoutOverlap() {
      Period period = DashboardPeriodResolver.resolve("month", null, null, TODAY);
      List<Bucket> buckets = DashboardPeriodResolver.buckets(period);

      LocalDate expectedStart = period.startDate();
      for (Bucket bucket : buckets) {
        assertThat(bucket.startInclusive()).isEqualTo(expectedStart);
        expectedStart = bucket.endInclusive().plusDays(1);
      }
      assertThat(expectedStart).isEqualTo(period.endDate().plusDays(1));
    }
  }
}
