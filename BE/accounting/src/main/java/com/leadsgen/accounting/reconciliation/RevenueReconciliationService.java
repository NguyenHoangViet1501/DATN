package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import java.util.UUID;

/** Tính doanh thu + đối soát từng order (B1) cho 1 lần import Sale report. */
public interface RevenueReconciliationService {

  ReconciliationResponse reconcile(UUID jobId, int page, int size);
}
