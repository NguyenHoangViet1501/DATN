package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import java.util.UUID;

/**
 * Sự kiện phát khi job import được tạo → worker @Async lắng nghe và xử lý nền. {@code window} = cửa
 * sổ hiệu lực giá xưởng (FACTORY); null với KM.
 */
public record PriceImportSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, PriceSource source, ImportWindow window) {}
