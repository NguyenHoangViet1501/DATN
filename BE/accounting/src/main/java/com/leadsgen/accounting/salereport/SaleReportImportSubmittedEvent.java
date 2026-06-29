package com.leadsgen.accounting.salereport;

import java.util.UUID;

/** Sự kiện phát khi job import Sale report được tạo → worker @Async xử lý nền. */
public record SaleReportImportSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, byte[] paymentContent) {}
