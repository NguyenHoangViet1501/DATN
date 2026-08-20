package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportWindow;
import java.util.UUID;

/**
 * Sự kiện phát khi job import giá trả sup được tạo → {@link SupplierPriceImportWorker} @Async lắng
 * nghe và xử lý nền.
 */
public record SupplierPriceImportSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, ImportWindow window) {}
