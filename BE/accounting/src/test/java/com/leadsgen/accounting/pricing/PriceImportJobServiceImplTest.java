package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class PriceImportJobServiceImplTest {

  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  @Mock private PriceImportJobRepository jobRepository;
  @Mock private PriceImportJobDetailRepository detailRepository;
  @Mock private ApplicationEventPublisher eventPublisher;

  @InjectMocks private PriceImportJobServiceImpl service;

  @Test
  void listJobs_mapsPageAndSortsByCreatedAtDesc() {
    PriceImportJob job =
        PriceImportJob.builder()
            .id(UUID.randomUUID())
            .sourceFile("Giá bán Grand - MadEngine.csv")
            .status(PriceImportStatus.SUCCEEDED)
            .rowsTotal(264)
            .variantsPriced(5425)
            .variantsCreated(58)
            .productsCreated(5)
            .rowsSkipped(0)
            .build();
    Page<PriceImportJob> page = new PageImpl<>(List.of(job), PageRequest.of(0, 10), 1);
    when(jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            any(Instant.class), any(Instant.class), any(Pageable.class)))
        .thenReturn(page);

    PriceImportJobPageResponse res = service.listJobs(0, 10, null, null, null);

    assertThat(res.totalElements()).isEqualTo(1);
    assertThat(res.page()).isZero();
    assertThat(res.size()).isEqualTo(10);
    assertThat(res.items()).hasSize(1);
    assertThat(res.items().get(0).sourceFile()).isEqualTo("Giá bán Grand - MadEngine.csv");
    assertThat(res.items().get(0).variantsPriced()).isEqualTo(5425);
    // list nhẹ: KHÔNG kèm details
    assertThat(res.items().get(0).details()).isEmpty();

    ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
    verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            any(Instant.class), any(Instant.class), pageable.capture());
    assertThat(pageable.getValue().getSort().getOrderFor("createdAt")).isNotNull();
    assertThat(pageable.getValue().getSort().getOrderFor("createdAt").isDescending()).isTrue();
  }

  @Test
  void listJobs_coTuKhoa_locTheoTenFile() {
    // Có từ khoá → phải dùng query lọc theo source_file, và truyền đúng chuỗi ĐÃ TRIM.
    when(jobRepository
            .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
                any(Instant.class), any(Instant.class), any(String.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

    service.listJobs(0, 10, null, null, "  MadEngine ");

    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
            any(Instant.class), any(Instant.class), captor.capture(), any(Pageable.class));
    assertThat(captor.getValue()).isEqualTo("MadEngine");
  }

  @Test
  void listJobs_tuKhoaRong_khongLocTheoTenFile() {
    // Ô tìm kiếm để trống (hoặc toàn khoảng trắng) = giữ nguyên hành vi cũ: chỉ lọc theo ngày.
    when(jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            any(Instant.class), any(Instant.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

    service.listJobs(0, 10, null, null, "   ");

    verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            any(Instant.class), any(Instant.class), any(Pageable.class));
  }

  @Test
  void listJobs_convertsDateRangeToVnDayBounds() {
    when(jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            any(Instant.class), any(Instant.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

    service.listJobs(0, 10, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 6), null);

    ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
    ArgumentCaptor<Instant> toExclusive = ArgumentCaptor.forClass(Instant.class);
    org.mockito.Mockito.verify(jobRepository)
        .findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            from.capture(), toExclusive.capture(), any(Pageable.class));

    assertThat(from.getValue())
        .isEqualTo(LocalDate.of(2026, 6, 1).atStartOfDay(VN_ZONE).toInstant());
    // "to" = hết ngày 6/6 → start ngày 7/6 (exclusive)
    assertThat(toExclusive.getValue())
        .isEqualTo(LocalDate.of(2026, 6, 7).atStartOfDay(VN_ZONE).toInstant());
  }
}
