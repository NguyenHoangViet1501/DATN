package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.domain.CostImportStatus;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/** Xoá mềm 1 lần đối soát giá vốn: chặn job đã hoàn thành, idempotent khi xoá lại. */
@ExtendWith(MockitoExtension.class)
class CostImportJobServiceImplTest {

  @Mock private CostImportJobRepository jobRepository;
  @Mock private CostRecordRepository recordRepository;
  @Mock private ApplicationEventPublisher eventPublisher;

  @InjectMocks private CostImportJobServiceImpl service;

  private static CostImportJob job(UUID id, boolean completed, boolean deleted) {
    return CostImportJob.builder()
        .id(id)
        .sourceFile("CostReport-24-26-7.csv")
        .status(CostImportStatus.SUCCEEDED)
        .completed(completed)
        .deleted(deleted)
        .build();
  }

  @Test
  void softDelete_marksDeletedAndStampsTime() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job(id, false, false)));

    service.softDelete(id);

    ArgumentCaptor<CostImportJob> captor = ArgumentCaptor.forClass(CostImportJob.class);
    verify(jobRepository).save(captor.capture());
    assertThat(captor.getValue().isDeleted()).isTrue();
    assertThat(captor.getValue().getDeletedAt()).isNotNull();
  }

  @Test
  void softDelete_rejectsCompletedJob() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job(id, true, false)));

    assertThatThrownBy(() -> service.softDelete(id))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.COST_IMPORT_JOB_COMPLETED);
    verify(jobRepository, never()).save(any());
  }

  @Test
  void submitMonthlyInvoice_marksKindAndMonthAndPassesMonthToWorker() {
    when(jobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.submitMonthlyInvoice(
        "data".getBytes(StandardCharsets.UTF_8), "report.csv", YearMonth.of(2026, 7));

    ArgumentCaptor<CostImportJob> saved = ArgumentCaptor.forClass(CostImportJob.class);
    verify(jobRepository).save(saved.capture());
    assertThat(saved.getValue().getKind()).isEqualTo(CostImportJobKind.MONTHLY_INVOICE);
    assertThat(saved.getValue().getInvoiceMonth()).isEqualTo(LocalDate.of(2026, 7, 1));
    // Worker phải nhận được tháng, nếu không thì import lưu cả dòng ngoài tháng.
    ArgumentCaptor<CostReportImportSubmittedEvent> event =
        ArgumentCaptor.forClass(CostReportImportSubmittedEvent.class);
    verify(eventPublisher).publishEvent(event.capture());
    assertThat(event.getValue().invoiceMonth()).isEqualTo(YearMonth.of(2026, 7));
  }

  @Test
  void submit_costReconKeepsNoMonth() {
    // Kỳ đối soát giá vốn thường: kind mặc định + không có tháng → worker không lọc gì.
    when(jobRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    service.submit("data".getBytes(StandardCharsets.UTF_8), "report.csv");

    ArgumentCaptor<CostImportJob> saved = ArgumentCaptor.forClass(CostImportJob.class);
    verify(jobRepository).save(saved.capture());
    assertThat(saved.getValue().getKind()).isEqualTo(CostImportJobKind.COST_RECON);
    assertThat(saved.getValue().getInvoiceMonth()).isNull();
    ArgumentCaptor<CostReportImportSubmittedEvent> event =
        ArgumentCaptor.forClass(CostReportImportSubmittedEvent.class);
    verify(eventPublisher).publishEvent(event.capture());
    assertThat(event.getValue().invoiceMonth()).isNull();
  }

  @Test
  void softDelete_isIdempotentWhenAlreadyDeleted() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job(id, false, true)));

    service.softDelete(id);

    verify(jobRepository, never()).save(any());
  }
}
