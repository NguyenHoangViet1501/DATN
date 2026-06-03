package com.leadsgen.accounting.pricing;

import java.util.UUID;

/** Sự kiện phát khi job import được tạo → worker @Async lắng nghe và xử lý nền. */
public record PriceImportSubmittedEvent(UUID jobId, byte[] content, String sourceFile) {}
