package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import java.util.UUID;

/**
 * Đối soát giá vốn TỰ TÍNH: nạp Sale report → tính tiền phải trả xưởng từ bảng giá trả sup → so với
 * file invoice xưởng theo package. Luồng RIÊNG, không dùng chung dữ liệu với đối soát giá vốn cũ.
 */
public interface SupplierCostReconService {

  /** Kết quả 1 lần nạp: thống kê theo package + số dòng của file. */
  record ImportResult(Summary summary, int rowsTotal, int rowsSkipped) {}

  /**
   * Nạp Sale report của 1 lần đối soát và tính ngay số phải trả cho từng dòng. Giá của mỗi dòng lấy
   * theo ĐỢT hiệu lực ở payment_date của đơn (như đối soát doanh thu).
   */
  ImportResult importSaleReport(byte[] content, String sourceFile, UUID jobId);

  /**
   * Áp / BỔ SUNG file invoice xưởng vào lần đối soát đã nạp: gán số xưởng theo PackageID (đọc cả 2
   * sheet invoice + refund), ghi nhãn refund, rồi tính lại tổng theo package + chênh lệch + trạng
   * thái. Package không có trong file thì giữ nguyên số cũ → nạp file thứ 2 là BỔ SUNG, không xoá.
   *
   * @param recordHistory ghi vào lịch sử bổ sung hay không. File nạp KÈM lúc import lần đầu truyền
   *     {@code false} — nó là một phần của lần chạy đầu, không phải "bổ sung"; áp từ trang kết quả
   *     truyền {@code true} để còn xem lại và thu hồi được.
   */
  WorkshopApplyResult applyWorkshopFile(
      UUID jobId, byte[] content, String sourceFile, boolean recordHistory);

  /**
   * BỔ SUNG Sale report vào lần đối soát đã có: chỉ thêm line-item MỚI (khoá order|package|seq|sku
   * chưa có), tự tính tiền cho chúng rồi tính lại theo package. Dòng đã có giữ nguyên.
   *
   * @return số dòng thêm mới
   */
  int appendSaleReport(byte[] content, String sourceFile, UUID jobId);
}
