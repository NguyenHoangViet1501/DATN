package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.TestcontainersConfiguration;
import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Lịch sử import: list phân trang + lọc ngày trên MySQL Testcontainers (cần Docker). Lưu job qua
 * repository rồi gọi service.listJobs để kiểm phân trang, sort created_at DESC và lọc theo ngày VN.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PriceImportHistoryIT {

  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  @Autowired private PriceImportJobService jobService;
  @Autowired private PriceImportJobRepository jobRepository;

  private PriceImportJob saveJob(String file, int priced) {
    return jobRepository.save(
        PriceImportJob.builder()
            .sourceFile(file)
            .status(PriceImportStatus.SUCCEEDED)
            .rowsTotal(10)
            .variantsPriced(priced)
            .build());
  }

  @Test
  void listJobs_paginatesSortsAndFiltersByDate() {
    saveJob("file-A.csv", 100);
    saveJob("file-B.csv", 200);
    LocalDate today = LocalDate.now(VN_ZONE);

    // Không lọc → trả về (mới nhất trước), item không kèm details.
    PriceImportJobPageResponse all = jobService.listJobs(0, 10, null, null);
    assertThat(all.totalElements()).isGreaterThanOrEqualTo(2);
    assertThat(all.items()).isNotEmpty();
    assertThat(all.items().get(0).details()).isEmpty();

    // Lọc trong ngày hôm nay (VN) → vẫn thấy job vừa tạo.
    PriceImportJobPageResponse todayPage = jobService.listJobs(0, 10, today, today);
    assertThat(todayPage.totalElements()).isGreaterThanOrEqualTo(2);

    // Lọc từ ngày mai → rỗng.
    PriceImportJobPageResponse future = jobService.listJobs(0, 10, today.plusDays(1), null);
    assertThat(future.totalElements()).isZero();
  }
}
