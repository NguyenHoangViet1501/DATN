package com.leadsgen.accounting.reconciliation;

import java.util.UUID;

/**
 * Import file refund cho 1 job đối soát: parse, chỉ giữ dòng Refund Type=refund, ghi đè theo job.
 */
public interface RefundImportService {

  /**
   * Parse + lưu refund cho job (xoá refund cũ của job trước khi ghi). Trả số dòng refund đã lưu.
   *
   * @param jobId job đối soát (sale_report_import_jobs.id)
   * @param content nội dung file CSV refund (UTF-8)
   */
  int importRefunds(UUID jobId, byte[] content);
}
