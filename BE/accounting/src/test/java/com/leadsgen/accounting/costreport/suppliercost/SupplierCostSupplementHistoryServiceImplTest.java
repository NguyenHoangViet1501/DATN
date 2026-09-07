package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementBatch;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementBatchResponse;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Lịch sử bổ sung + THU HỒI của đối soát giá vốn tự tính. Hai luật quan trọng: chỉ thu hồi được lần
 * MỚI NHẤT (LIFO), và thu hồi xong phải tính lại cả job vì số đã bị sửa thẳng vào record.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SupplierCostSupplementHistoryServiceImplTest {

  private static final UUID JOB = UUID.randomUUID();
  private static final UUID BATCH = UUID.randomUUID();

  @Mock private SupplierCostSupplementBatchRepository batchRepository;
  @Mock private SupplierCostSupplementDetailRepository detailRepository;
  @Mock private SupplierCostRecordRepository recordRepository;
  @Mock private SupplierCostJobService jobService;

  @InjectMocks private SupplierCostSupplementHistoryServiceImpl service;

  // ----- Danh sách -----

  @Test
  void chỉLầnMớiNhấtChưaThuHồiMớiĐượcPhépThuHồi() {
    SupplierCostSupplementBatch newest = batch(BATCH, CostSupplementKind.WORKSHOP, null);
    UUID olderId = UUID.randomUUID();
    SupplierCostSupplementBatch older = batch(olderId, CostSupplementKind.REPORT, null);
    when(batchRepository.findByImportJobIdOrderByCreatedAtDesc(JOB))
        .thenReturn(List.of(newest, older));
    when(batchRepository.findFirstByImportJobIdAndRevokedAtIsNullAndKindInOrderByCreatedAtDesc(
            eq(JOB), anyCollection()))
        .thenReturn(Optional.of(newest));

    List<SupplierCostSupplementBatchResponse> out = service.listBatches(JOB);

    assertThat(out)
        .extracting(SupplierCostSupplementBatchResponse::canRevoke)
        .containsExactly(true, false);
  }

  // ----- Thu hồi: luật chung -----

  @Test
  void thuHồiLầnCũTrongKhiLầnMớiCònHiệuLực_bịChặn() {
    SupplierCostSupplementBatch older = batch(BATCH, CostSupplementKind.WORKSHOP, null);
    when(batchRepository.findById(BATCH)).thenReturn(Optional.of(older));
    when(batchRepository.findFirstByImportJobIdAndRevokedAtIsNullAndKindInOrderByCreatedAtDesc(
            eq(JOB), anyCollection()))
        .thenReturn(Optional.of(batch(UUID.randomUUID(), CostSupplementKind.REPORT, null)));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("mới nhất");
    verify(jobService, never()).recomputeJob(any());
  }

  @Test
  void thuHồiLạiLầnĐãThuHồi_khôngLàmGìThêm() {
    SupplierCostSupplementBatch revoked = batch(BATCH, CostSupplementKind.WORKSHOP, Instant.now());
    when(batchRepository.findById(BATCH)).thenReturn(Optional.of(revoked));

    service.revoke(JOB, BATCH);

    verify(jobService, never()).recomputeJob(any());
    verify(recordRepository, never()).saveAll(any());
  }

  @Test
  void batchKhôngThuộcJobĐangXem_bịChặn() {
    SupplierCostSupplementBatch other = batch(BATCH, CostSupplementKind.WORKSHOP, null);
    other.setImportJobId(UUID.randomUUID());
    when(batchRepository.findById(BATCH)).thenReturn(Optional.of(other));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH)).isInstanceOf(BusinessException.class);
  }

  // ----- Thu hồi WORKSHOP -----

  @Test
  void thuHồiWorkshopUpdated_trảSốXưởngVềNhưTrước() {
    stubNewest(CostSupplementKind.WORKSHOP);
    SupplierCostSupplementDetail d = workshopDetail(CostSupplementChangeType.UPDATED);
    when(detailRepository.findByBatchIdOrderById(BATCH)).thenReturn(List.of(d));
    SupplierCostRecord r = record("PK1");
    r.setBaseCost(new BigDecimal("99.00"));
    r.setInvoiceNo("INV-MOI");
    when(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(JOB)).thenReturn(List.of(r));

    service.revoke(JOB, BATCH);

    assertThat(r.getBaseCost()).isEqualByComparingTo("10.00");
    assertThat(r.getShippingFee()).isEqualByComparingTo("5.00");
    assertThat(r.getTotalAmount()).isEqualByComparingTo("15.00");
    assertThat(r.getInvoiceNo()).isEqualTo("INV-CU");
    verify(jobService).recomputeJob(JOB);
  }

  @Test
  void thuHồiWorkshopAdded_gỡSạchSốXưởngVìTrướcĐóChưaCóGì() {
    stubNewest(CostSupplementKind.WORKSHOP);
    SupplierCostSupplementDetail d = workshopDetail(CostSupplementChangeType.ADDED);
    when(detailRepository.findByBatchIdOrderById(BATCH)).thenReturn(List.of(d));
    SupplierCostRecord r = record("PK1");
    r.setBaseCost(new BigDecimal("99.00"));
    r.setInvoiceNo("INV-MOI");
    r.setPaidAndRefunded(true);
    r.setRefundTotalAmount(new BigDecimal("3.00"));
    when(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(JOB)).thenReturn(List.of(r));

    service.revoke(JOB, BATCH);

    assertThat(r.getBaseCost()).isNull();
    assertThat(r.getTotalAmount()).isNull();
    assertThat(r.getInvoiceNo()).isNull();
    // Cờ refund + tiền hoàn do chính file vừa thu hồi mang tới → phải gỡ theo.
    assertThat(r.isPaidAndRefunded()).isFalse();
    assertThat(r.getRefundTotalAmount()).isNull();
  }

  /**
   * Package chỉ có ở file xưởng → dòng GIỮ CHỖ do chính file đó sinh ra, thu hồi phải XOÁ hẳn. Gỡ
   * số thôi thì còn lại một dòng rỗng (order id / SKU trống, mọi cột tiền null) trơ trên bảng.
   */
  @Test
  void thuHồiWorkshop_xoáDòngGiữChỗCủaPackageChỉCóỞFileXưởng() {
    stubNewest(CostSupplementKind.WORKSHOP);
    when(detailRepository.findByBatchIdOrderById(BATCH))
        .thenReturn(List.of(workshopDetail(CostSupplementChangeType.ADDED)));
    SupplierCostRecord placeholder = record("PK1");
    placeholder.setOrderId("");
    placeholder.setSku("");
    placeholder.setTotalAmount(new BigDecimal("12.00"));
    when(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(JOB))
        .thenReturn(List.of(placeholder));

    service.revoke(JOB, BATCH);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<SupplierCostRecord>> captor = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).deleteAll(captor.capture());
    assertThat(captor.getValue()).containsExactly(placeholder);
  }

  @Test
  void thuHồiWorkshop_khôngXoáDòngĐếnTừSaleReport() {
    stubNewest(CostSupplementKind.WORKSHOP);
    when(detailRepository.findByBatchIdOrderById(BATCH))
        .thenReturn(List.of(workshopDetail(CostSupplementChangeType.ADDED)));
    when(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(JOB))
        .thenReturn(List.of(record("PK1")));

    service.revoke(JOB, BATCH);

    verify(recordRepository, never()).deleteAll(any());
  }

  // ----- Thu hồi REPORT -----

  @Test
  void thuHồiReport_xoáĐúngNhữngDòngLầnĐóĐãThêm() {
    stubNewest(CostSupplementKind.REPORT);
    when(detailRepository.findByBatchIdOrderById(BATCH))
        .thenReturn(List.of(reportDetail("PK1", "SKU-A"), reportDetail("PK2", "SKU-B")));
    SupplierCostRecord added = record("PK1");
    added.setSku("SKU-A");
    SupplierCostRecord untouched = record("PK9");
    untouched.setSku("SKU-Z");
    when(recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(JOB))
        .thenReturn(List.of(added, untouched));

    service.revoke(JOB, BATCH);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<SupplierCostRecord>> captor = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).deleteAll(captor.capture());
    // PK2 không còn trong job (đã bị xoá bởi thao tác khác) → bỏ qua, không nổ.
    assertThat(captor.getValue()).containsExactly(added);
    verify(jobService).recomputeJob(JOB);
  }

  // ----- Helpers -----

  @Test
  void luotDoiSoatLaiTheoBangGia_khongThuHoiDuoc() {
    SupplierCostSupplementBatch priceWindow = batch(BATCH, CostSupplementKind.PRICE_WINDOW, null);
    when(batchRepository.findById(BATCH)).thenReturn(Optional.of(priceWindow));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("không thu hồi được");
  }

  private void stubNewest(CostSupplementKind kind) {
    SupplierCostSupplementBatch b = batch(BATCH, kind, null);
    when(batchRepository.findById(BATCH)).thenReturn(Optional.of(b));
    when(batchRepository.findFirstByImportJobIdAndRevokedAtIsNullAndKindInOrderByCreatedAtDesc(
            eq(JOB), anyCollection()))
        .thenReturn(Optional.of(b));
  }

  private static SupplierCostSupplementBatch batch(
      UUID id, CostSupplementKind kind, Instant revokedAt) {
    return SupplierCostSupplementBatch.builder()
        .id(id)
        .importJobId(JOB)
        .kind(kind)
        .sourceFile("f.csv")
        .revokedAt(revokedAt)
        .build();
  }

  private static SupplierCostSupplementDetail workshopDetail(CostSupplementChangeType type) {
    return SupplierCostSupplementDetail.builder()
        .packageId("PK1")
        .changeType(type)
        .oldBase(new BigDecimal("10.00"))
        .oldShip(new BigDecimal("5.00"))
        .oldTotal(new BigDecimal("15.00"))
        .oldInvoiceNo("INV-CU")
        .build();
  }

  private static SupplierCostSupplementDetail reportDetail(String packageId, String sku) {
    return SupplierCostSupplementDetail.builder()
        .orderId("OD1")
        .packageId(packageId)
        .burgerSku(sku)
        .supSku("")
        .shippingSeq("1")
        .changeType(CostSupplementChangeType.ADDED)
        .build();
  }

  private static SupplierCostRecord record(String packageId) {
    SupplierCostRecord r = new SupplierCostRecord();
    r.setOrderId("OD1");
    r.setPackageId(packageId);
    r.setShippingSeq("1");
    return r;
  }
}
