package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.CostSupplementBatch;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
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

/** Thu hồi 1 lần bổ sung: trả giá về như trước, xoá dòng do lần đó tạo, và chỉ cho thu hồi LIFO. */
@ExtendWith(MockitoExtension.class)
class CostSupplementHistoryServiceImplTest {

  @Mock private CostSupplementBatchRepository batchRepository;
  @Mock private CostSupplementDetailRepository detailRepository;
  @Mock private CostRecordRepository recordRepository;
  @Mock private CostRecordNoteRepository noteRepository;
  @Mock private CostReportImportService importService;

  @InjectMocks private CostSupplementHistoryServiceImpl service;

  private final UUID jobId = UUID.randomUUID();
  private final UUID batchId = UUID.randomUUID();

  private CostSupplementBatch batch(CostSupplementKind kind) {
    CostSupplementBatch b =
        CostSupplementBatch.builder()
            .importJobId(jobId)
            .kind(kind)
            .sourceFile("bo-sung.csv")
            .build();
    b.setId(batchId);
    return b;
  }

  private void stubNewest(CostSupplementBatch b) {
    when(batchRepository.findById(batchId)).thenReturn(Optional.of(b));
    when(batchRepository.findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(jobId))
        .thenReturn(Optional.of(b));
  }

  @Test
  void revoke_reportUpdate_restoresOldCmsPricesAndRecomputes() {
    CostSupplementBatch b = batch(CostSupplementKind.REPORT);
    stubNewest(b);
    CostSupplementDetail d =
        CostSupplementDetail.builder()
            .batchId(batchId)
            .orderId("O1")
            .packageId("PKG1")
            .burgerSku("BG1")
            .supSku("SUP1")
            .shippingSeq("")
            .changeType(CostSupplementChangeType.UPDATED)
            .oldBase(new BigDecimal("10.00"))
            .newBase(new BigDecimal("99.00"))
            .oldShip(new BigDecimal("2.00"))
            .newShip(new BigDecimal("7.00"))
            .oldShippingPaidBy("SELLER")
            .newShippingPaidBy("PARTNER")
            .build();
    when(detailRepository.findByBatchIdOrderById(batchId)).thenReturn(List.of(d));
    CostRecord record = new CostRecord();
    record.setSupCost(new BigDecimal("99.00"));
    record.setSupShippingFee(new BigDecimal("7.00"));
    record.setShippingPaidBy("PARTNER");
    record.setCountShippingFee(true);
    when(recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                jobId, "O1", "PKG1", "BG1", "SUP1", ""))
        .thenReturn(Optional.of(record));

    service.revoke(jobId, batchId);

    assertThat(record.getSupCost()).isEqualByComparingTo("10.00");
    assertThat(record.getSupShippingFee()).isEqualByComparingTo("2.00");
    assertThat(record.getShippingPaidBy()).isEqualTo("SELLER");
    // Cờ tính ship phải suy LẠI từ paid-by cũ: SELLER → không lấy ship bên CMS.
    assertThat(record.isCountShippingFee()).isFalse();
    verify(importService).recomputeJob(jobId);
    assertThat(b.getRevokedAt()).isNotNull();
  }

  @Test
  void revoke_reportAddedRow_deletesIt() {
    CostSupplementBatch b = batch(CostSupplementKind.REPORT);
    stubNewest(b);
    CostSupplementDetail d =
        CostSupplementDetail.builder()
            .batchId(batchId)
            .orderId("O9")
            .packageId("PKG9")
            .burgerSku("BG9")
            .supSku("SUP9")
            .shippingSeq("")
            .changeType(CostSupplementChangeType.ADDED)
            .newBase(new BigDecimal("5.00"))
            .build();
    when(detailRepository.findByBatchIdOrderById(batchId)).thenReturn(List.of(d));
    CostRecord added = new CostRecord();
    when(recordRepository
            .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                jobId, "O9", "PKG9", "BG9", "SUP9", ""))
        .thenReturn(Optional.of(added));

    service.revoke(jobId, batchId);

    ArgumentCaptor<List<CostRecord>> deleted = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).deleteAll(deleted.capture());
    assertThat(deleted.getValue()).containsExactly(added);
  }

  @Test
  void revoke_workshopUpdate_restoresEveryRowOfPackage() {
    CostSupplementBatch b = batch(CostSupplementKind.WORKSHOP);
    stubNewest(b);
    CostSupplementDetail d =
        CostSupplementDetail.builder()
            .batchId(batchId)
            .packageId("PKG1")
            .changeType(CostSupplementChangeType.UPDATED)
            .oldBase(new BigDecimal("10.00"))
            .newBase(new BigDecimal("50.00"))
            .oldTotal(new BigDecimal("12.00"))
            .newTotal(new BigDecimal("52.00"))
            .oldPartner("TSC")
            .newPartner("GM")
            .oldInvoiceNo("INV-1")
            .newInvoiceNo("INV-2")
            .build();
    when(detailRepository.findByBatchIdOrderById(batchId)).thenReturn(List.of(d));
    CostRecord a = new CostRecord();
    a.setPackageId("PKG1");
    a.setOrderId("O1");
    a.setBurgerSku("BG1");
    CostRecord c = new CostRecord();
    c.setPackageId("PKG1");
    c.setOrderId("O1");
    c.setBurgerSku("BG2");
    when(recordRepository.findByImportJobId(jobId)).thenReturn(List.of(a, c));

    service.revoke(jobId, batchId);

    // Số xưởng lặp trên MỌI dòng của package nên phải trả lại cho tất cả.
    for (CostRecord r : List.of(a, c)) {
      assertThat(r.getBaseCost()).isEqualByComparingTo("10.00");
      assertThat(r.getTotalAmount()).isEqualByComparingTo("12.00");
      assertThat(r.getPartner()).isEqualTo("TSC");
      assertThat(r.getInvoiceNo()).isEqualTo("INV-1");
    }
  }

  @Test
  void revoke_workshop_clearsPaidAndRefundedFlagAndAutoNotes() {
    // File xưởng vừa thu hồi là thứ đã gắn cờ "đã trả + refund" và ghi chú tự động → phải gỡ cả
    // hai,
    // nếu không package vẫn bị bỏ đối soát và vẫn mang ghi chú của file cũ.
    CostSupplementBatch b = batch(CostSupplementKind.WORKSHOP);
    stubNewest(b);
    CostSupplementDetail d =
        CostSupplementDetail.builder()
            .batchId(batchId)
            .packageId("PKG1")
            .changeType(CostSupplementChangeType.UPDATED)
            .oldBase(new BigDecimal("10.00"))
            .newBase(new BigDecimal("50.00"))
            .build();
    when(detailRepository.findByBatchIdOrderById(batchId)).thenReturn(List.of(d));
    CostRecord record = new CostRecord();
    record.setPackageId("PKG1");
    record.setOrderId("O1");
    record.setBurgerSku("BG1");
    record.setPaidAndRefunded(true);
    when(recordRepository.findByImportJobId(jobId)).thenReturn(List.of(record));
    CostRecordNote autoNote =
        CostRecordNote.builder().jobId(jobId).orderId("O1").packageId("PKG1").build();
    autoNote.setNote("đã trả và refund");
    CostRecordNote manualNote =
        CostRecordNote.builder().jobId(jobId).orderId("O2").packageId("PKG1").build();
    manualNote.setNote("kế toán ghi tay: chờ xưởng xác nhận");
    CostRecordNote otherPackage =
        CostRecordNote.builder().jobId(jobId).orderId("O3").packageId("PKG2").build();
    otherPackage.setNote("refund");
    when(noteRepository.findByJobId(jobId)).thenReturn(List.of(autoNote, manualNote, otherPackage));

    service.revoke(jobId, batchId);

    assertThat(record.isPaidAndRefunded()).isFalse();
    ArgumentCaptor<List<CostRecordNote>> deleted = ArgumentCaptor.forClass(List.class);
    verify(noteRepository).deleteAll(deleted.capture());
    // Chỉ xoá ghi chú TỰ ĐỘNG của ĐÚNG package này; ghi chú tay và package khác giữ nguyên.
    assertThat(deleted.getValue()).containsExactly(autoNote);
  }

  @Test
  void revoke_alreadyRevoked_isIdempotent() {
    CostSupplementBatch b = batch(CostSupplementKind.REPORT);
    b.setRevokedAt(Instant.now());
    when(batchRepository.findById(batchId)).thenReturn(Optional.of(b));

    service.revoke(jobId, batchId);

    verify(importService, never()).recomputeJob(any());
    verify(detailRepository, never()).findByBatchIdOrderById(any(UUID.class));
  }

  @Test
  void revoke_notTheNewestBatch_isRejected() {
    CostSupplementBatch older = batch(CostSupplementKind.REPORT);
    CostSupplementBatch newer =
        CostSupplementBatch.builder().importJobId(jobId).kind(CostSupplementKind.REPORT).build();
    newer.setId(UUID.randomUUID());
    when(batchRepository.findById(batchId)).thenReturn(Optional.of(older));
    when(batchRepository.findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(jobId))
        .thenReturn(Optional.of(newer));

    assertThatThrownBy(() -> service.revoke(jobId, batchId))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("mới nhất");
    verify(importService, never()).recomputeJob(eq(jobId));
  }

  @Test
  void revoke_batchOfAnotherJob_isRejected() {
    CostSupplementBatch other =
        CostSupplementBatch.builder()
            .importJobId(UUID.randomUUID())
            .kind(CostSupplementKind.REPORT)
            .build();
    other.setId(batchId);
    when(batchRepository.findById(batchId)).thenReturn(Optional.of(other));

    assertThatThrownBy(() -> service.revoke(jobId, batchId))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("không thuộc kỳ");
  }
}
