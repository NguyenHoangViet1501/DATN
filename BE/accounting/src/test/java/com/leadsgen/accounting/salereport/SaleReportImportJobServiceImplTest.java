package com.leadsgen.accounting.salereport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.salereport.domain.SaleReportImportStatus;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/** Xoá mềm 1 lần đối soát doanh thu: chặn job đã hoàn thành, idempotent khi xoá lại. */
@ExtendWith(MockitoExtension.class)
class SaleReportImportJobServiceImplTest {

  @Mock private SaleReportImportJobRepository jobRepository;
  @Mock private ApplicationEventPublisher eventPublisher;
  @Mock private SaleReportImportService importService;
  @Mock private RevenueReconciliationService reconciliationService;

  @InjectMocks private SaleReportImportJobServiceImpl service;

  private static SaleReportImportJob job(UUID id, boolean completed, boolean deleted) {
    return SaleReportImportJob.builder()
        .id(id)
        .sourceFile("SaleReport-24-26-7.csv")
        .status(SaleReportImportStatus.SUCCEEDED)
        .completed(completed)
        .deleted(deleted)
        .build();
  }

  @Test
  void softDelete_marksDeletedAndStampsTime() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job(id, false, false)));

    service.softDelete(id);

    ArgumentCaptor<SaleReportImportJob> captor = ArgumentCaptor.forClass(SaleReportImportJob.class);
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
        .isEqualTo(ErrorCode.SALE_REPORT_IMPORT_JOB_COMPLETED);
    verify(jobRepository, never()).save(any());
  }

  @Test
  void softDelete_isIdempotentWhenAlreadyDeleted() {
    UUID id = UUID.randomUUID();
    when(jobRepository.findById(id)).thenReturn(Optional.of(job(id, false, true)));

    service.softDelete(id);

    verify(jobRepository, never()).save(any());
  }
}
