package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportWindow;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Bối cảnh ghi của 1 lần import giá trả sup: batch (= jobId), tên file nguồn và cửa sổ hiệu lực áp
 * cho toàn bộ file. {@code applyFrom} vừa là mốc bắt đầu vừa là KHOÁ WINDOW của mọi dòng giá.
 */
public record SupplierWriteContext(
    UUID jobId, String sourceFile, LocalDateTime applyFrom, LocalDateTime applyTo) {

  public static SupplierWriteContext of(UUID jobId, String sourceFile, ImportWindow window) {
    return new SupplierWriteContext(jobId, sourceFile, window.applyFrom(), window.applyTo());
  }
}
