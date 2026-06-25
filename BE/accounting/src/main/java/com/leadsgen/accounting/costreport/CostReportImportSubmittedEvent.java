package com.leadsgen.accounting.costreport;

import java.util.UUID;

/** Sự kiện phát khi job import giá vốn được tạo → worker @Async xử lý nền. */
public record CostReportImportSubmittedEvent(UUID jobId, byte[] content, String sourceFile) {}
