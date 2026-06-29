package com.leadsgen.accounting.reconciliation.dto;

/** Kết quả 1 lần "import + đối soát ngay": thông tin import + kết quả đối soát. */
public record ImportReconcileResponse(
    String jobId,
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    ReconciliationResponse reconciliation) {}
