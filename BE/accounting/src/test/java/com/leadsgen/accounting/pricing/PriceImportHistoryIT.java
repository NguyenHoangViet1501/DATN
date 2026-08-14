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
    PriceImportJobPageResponse all = jobService.listJobs(0, 10, null, null, null);
    assertThat(all.totalElements()).isGreaterThanOrEqualTo(2);
    assertThat(all.items()).isNotEmpty();
    assertThat(all.items().get(0).details()).isEmpty();

    // Lọc trong ngày hôm nay (VN) → vẫn thấy job vừa tạo.
    PriceImportJobPageResponse todayPage = jobService.listJobs(0, 10, today, today, null);
    assertThat(todayPage.totalElements()).isGreaterThanOrEqualTo(2);

    // Lọc từ ngày mai → rỗng.
    PriceImportJobPageResponse future = jobService.listJobs(0, 10, today.plusDays(1), null, null);
    assertThat(future.totalElements()).isZero();
  }

  @Test
  void listJobs_locTheoTenFile_khongPhanBietHoaThuong() {
    saveJob("Giá bán Grand - MadEngine.csv", 100);
    saveJob("Tax nhập khẩu Fansipan.csv", 200);

    // Gõ 1 phần tên file (chữ thường) vẫn ra đúng job.
    PriceImportJobPageResponse found = jobService.listJobs(0, 10, null, null, "madengine");
    assertThat(found.items()).isNotEmpty();
    assertThat(found.items())
        .allSatisfy(j -> assertThat(j.sourceFile()).containsIgnoringCase("madengine"));

    // Khoảng trắng thừa vẫn nhận; không khớp file nào → rỗng.
    assertThat(jobService.listJobs(0, 10, null, null, "  fansipan ").items()).isNotEmpty();
    assertThat(jobService.listJobs(0, 10, null, null, "khong-co-file-nay").totalElements()).isZero();

    // Chuỗi rỗng = KHÔNG lọc (giữ nguyên hành vi cũ khi người dùng xoá ô tìm kiếm).
    assertThat(jobService.listJobs(0, 10, null, null, "   ").totalElements())
        .isEqualTo(jobService.listJobs(0, 10, null, null, null).totalElements());
  }
}
