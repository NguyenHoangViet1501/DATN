package com.leadsgen.accounting.costreport.domain;

/**
 * Loại lần import giá vốn. File import GIỐNG NHAU (cùng bộ cột của Sale report) nên hai loại dùng
 * chung bảng {@code cost_import_jobs} + {@code cost_records}, chỉ khác nhau ở đây.
 */
public enum CostImportJobKind {
  /** Lần đối soát giá vốn thông thường: import bao nhiêu dòng lưu bấy nhiêu. */
  COST_RECON,

  /**
   * Lần import invoice THEO THÁNG: chỉ giữ dòng có {@code accepted_date} (D_ACCEPTED) trong tháng
   * đã chọn, và có thêm nút "Fill hoá đơn" lấy số hoá đơn + số xưởng từ các lần đối soát giá vốn ĐÃ
   * HOÀN THÀNH.
   */
  MONTHLY_INVOICE
}
