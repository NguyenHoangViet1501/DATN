package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.RepriceSummary;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Điều phối: mỗi thao tác chạy trong 1 giao dịch gồm cả việc ghi lịch sử. Phần nghiệp vụ giữ nguyên
 * ở RevenueReconciliationService (file cũ quá ngưỡng — Phụ lục A, không nhồi thêm trách nhiệm mới).
 */
@Service
@RequiredArgsConstructor
public class RevenueChangeServiceImpl implements RevenueChangeService {

  private final RevenueReconciliationService reconciliationService;
  private final RevenueHistoryRecorder recorder;

  @Override
  @Transactional
  public int supplementPaymentHistory(UUID jobId, String fileName, byte[] content) {
    return recorder.record(
        jobId,
        RevenueHistoryKind.PAYMENT_HISTORY,
        fileName,
        () -> reconciliationService.supplementPaymentHistory(jobId, content));
  }

  @Override
  @Transactional
  public LineCorrectionSummary importLineCorrections(UUID jobId, String fileName, byte[] content) {
    return recorder.record(
        jobId,
        RevenueHistoryKind.LINE_CORRECTION,
        fileName,
        () -> reconciliationService.importLineCorrections(jobId, content));
  }

  @Override
  @Transactional
  public int importRemakes(UUID jobId, String fileName, byte[] content) {
    return recorder.record(
        jobId,
        RevenueHistoryKind.REMAKE,
        fileName,
        () -> reconciliationService.importRemakes(jobId, content));
  }

  @Override
  @Transactional
  public RepriceSummary repriceWithCurrentPrices(UUID jobId) {
    return recorder.record(
        jobId,
        RevenueHistoryKind.REPRICE,
        null,
        () -> reconciliationService.repriceWithCurrentPrices(jobId));
  }
}
