package com.leadsgen.accounting.pricing.supplier.ship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipImportJob;
import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipWeightPrice;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightImportResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightTableResponse;
import com.leadsgen.accounting.pricing.supplier.ship.parse.SupplierShipWeightParser;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

/** Lưu giá ship theo cân: mỗi lần import = 1 ĐỢT; xem bảng thì chọn đợt theo ngày. */
@ExtendWith(MockitoExtension.class)
class SupplierShipWeightServiceImplTest {

  private static final LocalDateTime JUN = LocalDateTime.of(2026, 6, 1, 0, 0);
  private static final LocalDateTime AUG = LocalDateTime.of(2026, 8, 17, 0, 0);

  private static final String FILE =
      "Standard shipping fee (USD),,,\n"
          + "Country,Code/Weight (gr),Product,249,499\n"
          + "Germany,DE,All,$4.92 ,$5.13 \n"
          + "United Kingdom,GB,Poster,$6.50 ,$7.69 \n"
          + "Luxembourg,LU,All,$5.60 ,$9.91 \n"
          + "Luxembourg,LU,All,$5.60 ,$9.91 \n";

  @Spy private SupplierShipWeightParser parser = new SupplierShipWeightParser();
  @Mock private SupplierShipWeightPriceRepository repository;
  @Mock private SupplierShipImportJobRepository jobRepository;

  @InjectMocks private SupplierShipWeightServiceImpl service;

  @Test
  void import_ghiTừngBậcThànhMộtDòng_vàTắtĐợtCũCùngMốc() {
    when(repository.deactivateWindow(anyString(), any())).thenReturn(4);

    ShipWeightImportResponse res =
        service.importSheet(
            FILE.getBytes(StandardCharsets.UTF_8), "ship.csv", "Rocky", ImportWindow.of(AUG, null));

    // 4 dòng nước đọc được, nhưng Luxembourg lặp 2 lần cùng khoá → chỉ còn 3 nước × 2 bậc = 6 bậc.
    assertThat(res.rows()).isEqualTo(4);
    assertThat(res.prices()).isEqualTo(6);
    assertThat(res.deactivated()).isEqualTo(4);
    assertThat(res.workshopKey()).isEqualTo("Rocky");
    verify(repository).deactivateWindow("Rocky", AUG);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<SupplierShipWeightPrice>> captor = ArgumentCaptor.forClass(List.class);
    verify(repository).saveAll(captor.capture());
    List<SupplierShipWeightPrice> saved = captor.getValue();
    assertThat(saved).hasSize(6).allMatch(p -> AUG.equals(p.getApplyFrom()));
    ArgumentCaptor<SupplierShipImportJob> jobCaptor =
        ArgumentCaptor.forClass(SupplierShipImportJob.class);
    verify(jobRepository).save(jobCaptor.capture());
    SupplierShipImportJob job = jobCaptor.getValue();
    assertThat(job.getId()).isEqualTo(res.batchId());
    assertThat(job.getWorkshopKey()).isEqualTo("Rocky");
    assertThat(job.getCountryRows()).isEqualTo(4);
    assertThat(job.getPriceRows()).isEqualTo(6);
    assertThat(job.getReplacedRows()).isEqualTo(4);
    assertThat(job.getRevokedAt()).isNull();
    assertThat(saved)
        .anySatisfy(
            p -> {
              assertThat(p.getDestCountry()).isEqualTo("GB");
              assertThat(p.getProductGroup()).isEqualTo("POSTER");
              assertThat(p.getWeightGMax()).isEqualTo(249);
              assertThat(p.getPrice()).isEqualByComparingTo("6.50");
            });
  }

  @Test
  void xemBảng_lấyĐợtHiệuLựcVàoNgàyXem() {
    when(repository.findWindows("Rocky")).thenReturn(List.of(window(JUN), window(AUG)));
    when(repository.findByWorkshopKeyAndApplyFrom("Rocky", JUN))
        .thenReturn(List.of(price("DE", "ALL", 249, "4.92", JUN)));

    ShipWeightTableResponse res = service.getTable("Rocky", LocalDate.of(2026, 7, 1));

    assertThat(res.applyFrom()).isEqualTo(JUN);
    assertThat(res.weightCaps()).containsExactly(249);
    assertThat(res.rows()).hasSize(1);
    assertThat(res.rows().get(0).prices()).containsEntry("249", new BigDecimal("4.92"));
  }

  /** Ngày xem cũ hơn mọi đợt → vẫn tra cứu được (lấy đợt sớm nhất, luật giá xưởng). */
  @Test
  void ngàyXemCũHơnMọiĐợt_lấyĐợtSớmNhất() {
    when(repository.findWindows("Rocky")).thenReturn(List.of(window(AUG)));
    when(repository.findByWorkshopKeyAndApplyFrom("Rocky", AUG))
        .thenReturn(List.of(price("DE", "ALL", 249, "4.92", AUG)));

    assertThat(service.getTable("Rocky", LocalDate.of(2026, 1, 1)).applyFrom()).isEqualTo(AUG);
  }

  @Test
  void xưởngChưaCóGiá_trảBảngRỗng() {
    when(repository.findWindows("Xufa")).thenReturn(List.of());

    ShipWeightTableResponse res = service.getTable("Xufa", null);

    assertThat(res.rows()).isEmpty();
    assertThat(res.weightCaps()).isEmpty();
    assertThat(res.applyFrom()).isNull();
  }

  /** Mỗi nước ít bậc hơn thì bảng vẫn có đủ cột — ô thiếu để TRỐNG, không phải 0. */
  @Test
  void bảngGộpCộtTheoHợpCácBậcCóMặt() {
    when(repository.findWindows("Rocky")).thenReturn(List.of(window(AUG)));
    when(repository.findByWorkshopKeyAndApplyFrom("Rocky", AUG))
        .thenReturn(
            List.of(
                price("DE", "ALL", 249, "4.92", AUG),
                price("DE", "ALL", 499, "5.13", AUG),
                price("CY", "ALL", 249, "5.60", AUG)));

    ShipWeightTableResponse res = service.getTable("Rocky", null);

    assertThat(res.weightCaps()).containsExactly(249, 499);
    assertThat(res.rows()).hasSize(2);
    assertThat(res.rows().get(0).destCountry()).isEqualTo("CY");
    assertThat(res.rows().get(0).prices()).containsOnlyKeys("249");
  }

  /** Thu hồi: tắt bậc giá theo batch + đánh dấu mốc thu hồi. */
  @Test
  void thuHồi_tắtGiáTheoBatchVàGhiMốc() {
    UUID id = UUID.randomUUID();
    SupplierShipImportJob job =
        SupplierShipImportJob.builder().id(id).workshopKey("Rocky").applyFrom(AUG).build();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job));
    when(repository.deactivateByBatchId(id)).thenReturn(298);

    ShipImportJobResponse res = service.revoke(id);

    assertThat(res.revokedAt()).isNotNull();
    verify(repository).deactivateByBatchId(id);
    verify(jobRepository).save(job);
  }

  /** Thu hồi lần hai không đổi gì (idempotent) — không tắt lại, không ghi lại mốc. */
  @Test
  void thuHồiLầnHai_khôngLàmGìThêm() {
    UUID id = UUID.randomUUID();
    java.time.Instant first = java.time.Instant.parse("2026-09-01T00:00:00Z");
    SupplierShipImportJob job =
        SupplierShipImportJob.builder()
            .id(id)
            .workshopKey("Rocky")
            .applyFrom(AUG)
            .revokedAt(first)
            .build();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job));

    assertThat(service.revoke(id).revokedAt()).isEqualTo(first);
    verify(repository, org.mockito.Mockito.never()).deactivateByBatchId(any());
  }

  @Test
  void thuHồiJobKhôngTồnTại_báoLỗi() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.empty());

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.revoke(id))
        .isInstanceOf(com.leadsgen.accounting.shared.exception.BusinessException.class)
        .hasMessageContaining("Không tìm thấy lần import");
  }

  /** Đợt không có hạn cuối. */
  private static SupplierShipWeightPriceRepository.PriceWindowProjection window(
      LocalDateTime from) {
    return new SupplierShipWeightPriceRepository.PriceWindowProjection() {
      @Override
      public LocalDateTime getApplyFrom() {
        return from;
      }

      @Override
      public LocalDateTime getApplyTo() {
        return null;
      }
    };
  }

  private static SupplierShipWeightPrice price(
      String country, String group, int cap, String amount, LocalDateTime from) {
    return SupplierShipWeightPrice.builder()
        .workshopKey("Rocky")
        .destCountry(country)
        .countryLabel(country)
        .productGroup(group)
        .productLabel(group)
        .weightGMax(cap)
        .price(new BigDecimal(amount))
        .applyFrom(from)
        .build();
  }
}
