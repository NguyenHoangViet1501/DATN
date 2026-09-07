package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostWindowRecalcResponse;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceSheetRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * "Đối soát lại theo bảng giá ngày …": chỉ trong CÙNG một xưởng, tính lại bằng đúng đường tính của
 * lần import nhưng ghim đợt giá, và nói rõ số dòng phải ĐOÁN cờ thuế (dòng import trước khi hệ
 * thống lưu 2 cờ đó).
 */
class SupplierCostWindowRecalcServiceImplTest {

  private static final java.util.UUID JOB = java.util.UUID.randomUUID();
  private static final LocalDateTime WINDOW = LocalDateTime.of(2026, 6, 1, 0, 0);

  private final SupplierCostRecordRepository recordRepository =
      mock(SupplierCostRecordRepository.class);
  private final SupplierCostContextLoader contextLoader = mock(SupplierCostContextLoader.class);
  private final SupplierCostCalculationService calculationService =
      mock(SupplierCostCalculationService.class);
  private final SupplierPriceSheetRepository priceSheetRepository =
      mock(SupplierPriceSheetRepository.class);
  private final SupplierCostJobService jobService = mock(SupplierCostJobService.class);
  private final SupplierCostSupplementRecorder supplementRecorder =
      mock(SupplierCostSupplementRecorder.class);

  private final SupplierCostWindowRecalcServiceImpl service =
      new SupplierCostWindowRecalcServiceImpl(
          recordRepository,
          contextLoader,
          calculationService,
          priceSheetRepository,
          jobService,
          supplementRecorder);

  @Test
  void chonPackageKhacXuong_thiChan() {
    when(recordRepository.findByImportJobIdAndPackageIdIn(eq(JOB), anyCollection()))
        .thenReturn(List.of(record("P1", "Beeful", true), record("P2", "Emory", true)));

    assertThatThrownBy(() -> service.windowsOf(JOB, List.of("P1", "P2")))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("nhiều xưởng");
  }

  /** Tag China gom nhiều xưởng, mỗi xưởng một bảng giá → phải chặn dù tag giống nhau. */
  @Test
  void cungTagNhungKhacXuong_thiChan() {
    SupplierCostRecord champy = record("P1", "China", true);
    champy.setPartner("Champy");
    SupplierCostRecord xufa = record("P2", "China", true);
    xufa.setPartner("Xufa");
    when(recordRepository.findByImportJobIdAndPackageIdIn(eq(JOB), anyCollection()))
        .thenReturn(List.of(champy, xufa));

    assertThatThrownBy(() -> service.windowsOf(JOB, List.of("P1", "P2")))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("Champy");
  }

  /** Nhiều location của CÙNG một xưởng (resolver gom về một tên) thì vẫn tích chung được. */
  @Test
  void nhieuLocationCungXuong_thiVanChoChon() {
    SupplierCostRecord main = record("P1", "Sierra", true);
    main.setPartner("Snapfox");
    main.setLocationId("loc-snapfox");
    SupplierCostRecord tts = record("P2", "Sierra", true);
    tts.setPartner("Snapfox");
    tts.setLocationId("loc-snapfox-tts");
    when(recordRepository.findByImportJobIdAndPackageIdIn(eq(JOB), anyCollection()))
        .thenReturn(List.of(main, tts));
    when(priceSheetRepository.findWindowsByLocationIds(anyCollection())).thenReturn(List.of());

    assertThat(service.windowsOf(JOB, List.of("P1", "P2"))).isEmpty();
  }

  @Test
  void khongChonPackage_thiChan() {
    assertThatThrownBy(() -> service.recalcWithWindow(JOB, List.of(), WINDOW))
        .isInstanceOf(CostReportImportException.class);
    verify(recordRepository, never()).saveAll(anyCollection());
  }

  @Test
  void tinhLai_ghiSoMoiVaBaoSoDongDoanCoThue() {
    SupplierCostRecord withFlags = record("P1", "Beeful", true);
    SupplierCostRecord legacy = record("P1", "Beeful", false); // import trước khi có 2 cờ thuế
    when(recordRepository.findByImportJobIdAndPackageIdIn(eq(JOB), anyCollection()))
        .thenReturn(List.of(withFlags, legacy));
    when(contextLoader.load(anyCollection(), eq(WINDOW))).thenReturn(context());
    when(calculationService.compute(any(), any()))
        .thenAnswer(
            inv -> {
              SupplierCostCalculationService.Order order = inv.getArgument(0);
              return order.lines().stream()
                  .map(
                      line ->
                          line == order.lines().get(0)
                              ? priced(line.lineKey(), new BigDecimal("10.00"))
                              : SupplierCostLineResult.missing(line.lineKey(), "thiếu giá"))
                  .toList();
            });

    SupplierCostWindowRecalcResponse res = service.recalcWithWindow(JOB, List.of("P1"), WINDOW);

    assertThat(res.lines()).isEqualTo(2);
    assertThat(res.stillMissingPrice()).isEqualTo(1);
    assertThat(res.guessedTaxFlagLines()).isEqualTo(1);
    assertThat(withFlags.getSelfTotal()).isEqualByComparingTo("10.00");
    verify(recordRepository).saveAll(anyCollection());
    // Tổng/chênh lệch theo package do bước dựng lại cả job làm, không tự cộng ở service này.
    verify(jobService).recomputeJob(JOB);
  }

  @Test
  @SuppressWarnings("unchecked")
  void tinhLai_ghiLichSuChoDongDoiSo() {
    SupplierCostRecord record = record("P1", "Beeful", true);
    record.setSelfBase(new BigDecimal("12.67"));
    record.setSelfTotal(new BigDecimal("12.67"));
    when(recordRepository.findByImportJobIdAndPackageIdIn(eq(JOB), anyCollection()))
        .thenReturn(List.of(record));
    when(contextLoader.load(anyCollection(), eq(WINDOW))).thenReturn(context());
    when(calculationService.compute(any(), any()))
        .thenAnswer(
            inv -> {
              SupplierCostCalculationService.Order order = inv.getArgument(0);
              return List.of(priced(order.lines().get(0).lineKey(), new BigDecimal("13.17")));
            });

    service.recalcWithWindow(JOB, List.of("P1"), WINDOW);

    ArgumentCaptor<List<SupplierCostSupplementDetail>> details =
        ArgumentCaptor.forClass(List.class);
    verify(supplementRecorder)
        .record(
            eq(JOB),
            eq(CostSupplementKind.PRICE_WINDOW),
            contains("01/06/2026"),
            details.capture());
    assertThat(details.getValue()).hasSize(1);
    SupplierCostSupplementDetail d = details.getValue().get(0);
    assertThat(d.getChangeType()).isEqualTo(CostSupplementChangeType.UPDATED);
    assertThat(d.getOldTotal()).isEqualByComparingTo("12.67");
    assertThat(d.getNewTotal()).isEqualByComparingTo("13.17");
    assertThat(d.getBurgerSku()).isEqualTo(record.getSku());
  }

  private static SupplierCostLineResult priced(String lineKey, BigDecimal total) {
    return new SupplierCostLineResult(
        lineKey,
        true,
        null,
        total,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        total);
  }

  /** Context tối thiểu: test không đi vào công thức, chỉ cần map/nhóm dòng chạy được. */
  private static SupplierCostContext context() {
    return new SupplierCostContext(
        Map.of(),
        mock(com.leadsgen.accounting.costreport.calc.SupplierPriceLookup.class),
        mock(com.leadsgen.accounting.costreport.calc.SupplierImportTaxLookup.class),
        Map.of(),
        Set.of(),
        Map.of(),
        Map.of(),
        Map.of());
  }

  private static SupplierCostRecord record(String packageId, String tag, boolean hasTaxFlags) {
    SupplierCostRecord r =
        SupplierCostRecord.builder()
            .importJobId(JOB)
            .orderId("A1-CT-" + packageId)
            .packageId(packageId)
            .shippingSeq("1")
            .sku("SKU-" + packageId + (hasTaxFlags ? "-A" : "-B"))
            .workshopTag(tag)
            .locationId("loc-" + tag)
            .qty(1)
            .country("UNITED STATES")
            .paymentDate(LocalDateTime.of(2026, 7, 20, 0, 0))
            .build();
    if (hasTaxFlags) {
      r.setIossExempt(false);
      r.setReportHasTax(true);
    }
    return r;
  }
}
