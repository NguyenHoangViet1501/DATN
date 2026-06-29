package com.leadsgen.accounting.costreport;

import java.util.UUID;

/**
 * Sự kiện phát khi job import giá vốn được tạo → worker @Async xử lý nền. {@code workshopContent} =
 * file xưởng (template) kèm theo, null nếu chỉ import report (bổ sung sau qua endpoint riêng).
 */
public record CostReportImportSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, byte[] workshopContent) {}
