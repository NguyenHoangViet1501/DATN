package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.CostRecordRepository.InvoiceSourceProjection;
import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.dto.CostInvoiceFillResult;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Nút "Fill hoá đơn" của kỳ invoice theo tháng: khớp theo cặp (order, package) với các lần đối soát
 * giá vốn ĐÃ HOÀN THÀNH, điền hoá đơn + số xưởng rồi đối soát lại.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CostInvoiceFillServiceImplTest {

  private static final UUID JOB_ID = UUID.randomUUID();

  @Mock private CostImportJobService jobService;
  @Mock private CostRecordRepository recordRepository;
  @Mock private CostReportImportService importService;
  @Mock private PlatformTransactionManager transactionManager;

  private CostInvoiceFillServiceImpl service() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new CostInvoiceFillServiceImpl(
        jobService, recordRepository, importService, transactionManager);
  }

  /** Kỳ invoice theo tháng 7/2026. */
  private static CostImportJob monthlyJob() {
    CostImportJob job = new CostImportJob();
    job.setId(JOB_ID);
    job.setKind(CostImportJobKind.MONTHLY_INVOICE);
    job.setInvoiceMonth(LocalDate.of(2026, 7, 1));
    return job;
  }

  private static CostRecord record(String orderId, String packageId, String supSku) {
    CostRecord r = new CostRecord();
    r.setImportJobId(JOB_ID);
    r.setOrderId(orderId);
    r.setPackageId(packageId);
    r.setBurgerSku("BG1");
    r.setSupSku(supSku);
    r.setSupCost(new BigDecimal("10.00"));
    return r;
  }

  private static InvoiceSourceProjection source(
      String orderId, String packageId, String invoiceNo, long invoiceCount) {
    InvoiceSourceProjection p = mock(InvoiceSourceProjection.class);
    when(p.getOrderId()).thenReturn(orderId);
    when(p.getPackageId()).thenReturn(packageId);
    when(p.getInvoiceNo()).thenReturn(invoiceNo);
    when(p.getInvoiceCount()).thenReturn(invoiceCount);
    when(p.getPartner()).thenReturn("TSC");
    when(p.getBaseCost()).thenReturn(new BigDecimal("18.00"));
    when(p.getShippingFee()).thenReturn(new BigDecimal("2.00"));
    when(p.getTotalAmount()).thenReturn(new BigDecimal("20.00"));
    return p;
  }

  @Test
  void fillInvoices_fillsInvoiceAndWorkshopNumbersOnEveryLineOfPackage() {
    List<CostRecord> records = List.of(record("O1", "PKG1", "SUP1"), record("O1", "PKG1", "SUP2"));
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(records);
    InvoiceSourceProjection srcINV7 = source("O1", "PKG1", "INV-7", 1);
    when(recordRepository.findInvoiceSources(any(), any(), any(), any()))
        .thenReturn(List.of(srcINV7));

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    // Số xưởng là số THEO PACKAGE → mọi line-item của package đều nhận cùng giá trị.
    assertThat(records)
        .allSatisfy(
            r -> {
              assertThat(r.getInvoiceNo()).isEqualTo("INV-7");
              assertThat(r.getPartner()).isEqualTo("TSC");
              assertThat(r.getBaseCost()).isEqualByComparingTo("18.00");
              assertThat(r.getTotalAmount()).isEqualByComparingTo("20.00");
            });
    assertThat(result.packagesTotal()).isEqualTo(1);
    assertThat(result.packagesFilled()).isEqualTo(1);
    assertThat(result.packagesNotFound()).isZero();
    // Có số xưởng rồi thì phải đối soát lại để ra chênh lệch + trạng thái khớp/lệch.
    verify(importService).recomputeJob(JOB_ID);
    verify(jobService).markInvoiceFilled(JOB_ID);
  }

  @Test
  void fillInvoices_queriesSourceWithinInvoiceMonthOnly() {
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID))
        .thenReturn(List.of(record("O1", "PKG1", "SUP1")));
    when(recordRepository.findInvoiceSources(any(), any(), any(), any())).thenReturn(List.of());

    service().fillInvoices(JOB_ID);

    // Khoảng payment_date = [01/07, 01/08) — nửa mở để bao trọn ngày cuối tháng.
    verify(recordRepository)
        .findInvoiceSources(
            eq(List.of("O1")),
            eq(List.of("PKG1")),
            eq(LocalDateTime.of(2026, 7, 1, 0, 0)),
            eq(LocalDateTime.of(2026, 8, 1, 0, 0)));
  }

  @Test
  void fillInvoices_packageWithoutCompletedCostRecon_staysEmpty() {
    CostRecord row = record("O9", "PKG9", "SUP1");
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(row));
    when(recordRepository.findInvoiceSources(any(), any(), any(), any())).thenReturn(List.of());

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    assertThat(row.getInvoiceNo()).isNull();
    assertThat(row.getTotalAmount()).isNull();
    assertThat(result.packagesFilled()).isZero();
    assertThat(result.packagesNotFound()).isEqualTo(1);
  }

  @Test
  void fillInvoices_sourceNoLongerCompleted_clearsPreviouslyFilledNumbers() {
    // Đã fill 1 lần, sau đó kỳ đối soát giá vốn bị đưa về CHƯA hoàn thành → lần fill này không còn
    // nguồn: phải GỠ TRẮNG số cũ, không giữ lại (nếu giữ, package vẫn báo KHỚP theo dữ liệu đã mất
    // hiệu lực).
    CostRecord filled = record("O1", "PKG1", "SUP1");
    filled.setInvoiceNo("INV-CU");
    filled.setPartner("TSC");
    filled.setBaseCost(new BigDecimal("18.00"));
    filled.setTotalAmount(new BigDecimal("20.00"));
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(filled));
    when(recordRepository.findInvoiceSources(any(), any(), any(), any())).thenReturn(List.of());

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    assertThat(filled.getInvoiceNo()).isNull();
    assertThat(filled.getPartner()).isNull();
    assertThat(filled.getBaseCost()).isNull();
    assertThat(filled.getTotalAmount()).isNull();
    assertThat(result.packagesCleared()).isEqualTo(1);
    assertThat(result.packagesNotFound()).isEqualTo(1);
    // Số CMS của report KHÔNG bị đụng tới — chỉ gỡ phần do fill ghi ra.
    assertThat(filled.getSupCost()).isEqualByComparingTo("10.00");
    // Trạng thái/chênh lệch tính lại sau khi gỡ.
    verify(importService).recomputeJob(JOB_ID);
  }

  @Test
  void fillInvoices_packageNeverFilled_isNotRewritten() {
    // Package vốn đã trống thì không ghi lại gì — tránh update thừa hàng chục nghìn dòng mỗi lượt.
    CostRecord empty = record("O9", "PKG9", "SUP1");
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(empty));
    when(recordRepository.findInvoiceSources(any(), any(), any(), any())).thenReturn(List.of());

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    assertThat(result.packagesCleared()).isZero();
    assertThat(result.packagesNotFound()).isEqualTo(1);
    verify(recordRepository, never()).saveAll(any());
  }

  @Test
  void fillInvoices_ignoresHybridPairFromTwoListFilter() {
    // Query lọc bằng 2 danh sách order + package nên có thể trả cặp "lai" (order của cặp này ghép
    // package của cặp kia) — không phải đơn của kỳ, phải bỏ.
    CostRecord a = record("O1", "PKG1", "SUP1");
    CostRecord b = record("O2", "PKG2", "SUP1");
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(a, b));
    InvoiceSourceProjection srcINVLAI = source("O1", "PKG2", "INV-LAI", 1);
    when(recordRepository.findInvoiceSources(any(), any(), any(), any()))
        .thenReturn(List.of(srcINVLAI));

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    assertThat(a.getInvoiceNo()).isNull();
    assertThat(b.getInvoiceNo()).isNull();
    assertThat(result.packagesFilled()).isZero();
  }

  @Test
  void fillInvoices_packageWithSeveralInvoices_fillsFirstAndWarns() {
    CostRecord row = record("O1", "PKG1", "SUP1");
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(row));
    InvoiceSourceProjection srcINVA = source("O1", "PKG1", "INV-A", 2);
    when(recordRepository.findInvoiceSources(any(), any(), any(), any()))
        .thenReturn(List.of(srcINVA));

    CostInvoiceFillResult result = service().fillInvoices(JOB_ID);

    assertThat(row.getInvoiceNo()).isEqualTo("INV-A");
    assertThat(result.conflicts()).hasSize(1);
    assertThat(result.conflicts().get(0)).contains("O1", "PKG1", "INV-A");
  }

  @Test
  void fillInvoices_rerunOverwritesWithLatestNumbers() {
    // Sửa hoá đơn ở đối soát giá vốn rồi fill lại → kỳ theo tháng phải lấy số MỚI (idempotent).
    CostRecord row = record("O1", "PKG1", "SUP1");
    row.setInvoiceNo("INV-CU");
    row.setTotalAmount(new BigDecimal("99.00"));
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(List.of(row));
    InvoiceSourceProjection srcINVMOI = source("O1", "PKG1", "INV-MOI", 1);
    when(recordRepository.findInvoiceSources(any(), any(), any(), any()))
        .thenReturn(List.of(srcINVMOI));

    service().fillInvoices(JOB_ID);

    assertThat(row.getInvoiceNo()).isEqualTo("INV-MOI");
    assertThat(row.getTotalAmount()).isEqualByComparingTo("20.00");
  }

  @Test
  void fillInvoices_costReconJob_isRejected() {
    // Kỳ đối soát giá vốn thường không có tháng để tra hoá đơn → chặn ở service.
    CostImportJob job = new CostImportJob();
    job.setId(JOB_ID);
    job.setKind(CostImportJobKind.COST_RECON);
    when(jobService.get(JOB_ID)).thenReturn(job);

    CostInvoiceFillServiceImpl service =
        new CostInvoiceFillServiceImpl(
            jobService, recordRepository, importService, transactionManager);

    assertThatThrownBy(() -> service.fillInvoices(JOB_ID)).isInstanceOf(BusinessException.class);
    verify(recordRepository, never()).findByImportJobId(any(UUID.class));
    verify(importService, never()).recomputeJob(any());
  }

  @Test
  void fillInvoices_savesUpdatedRowsInChunks() {
    List<CostRecord> records = List.of(record("O1", "PKG1", "SUP1"));
    when(jobService.get(JOB_ID)).thenReturn(monthlyJob());
    when(recordRepository.findByImportJobId(JOB_ID)).thenReturn(records);
    InvoiceSourceProjection srcINV7 = source("O1", "PKG1", "INV-7", 1);
    when(recordRepository.findInvoiceSources(any(), any(), any(), any()))
        .thenReturn(List.of(srcINV7));

    service().fillInvoices(JOB_ID);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<CostRecord>> saved = ArgumentCaptor.forClass(List.class);
    verify(recordRepository).saveAll(saved.capture());
    assertThat(saved.getValue()).hasSize(1);
  }
}
