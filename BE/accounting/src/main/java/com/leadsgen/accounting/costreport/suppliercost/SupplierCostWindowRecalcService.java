package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostPriceWindowResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostWindowRecalcResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Tính lại giá vốn TỰ TÍNH của một số package theo một ĐỢT bảng giá do kế toán chọn — khi xưởng
 * chốt rằng lô hàng đó ăn bảng giá cũ/mới hơn bảng mà ngày thanh toán trỏ tới.
 *
 * <p>Chỉ dùng trong PHẠM VI MỘT XƯỞNG: các package chọn phải cùng {@code workshop_tag}, vì đợt giá
 * là đợt của xưởng đó.
 */
public interface SupplierCostWindowRecalcService {

  /**
   * Các đợt giá có thể chọn cho nhóm package đã tích (đã kiểm tra cùng một xưởng).
   *
   * @throws com.leadsgen.accounting.costreport.exception.CostReportImportException khi các package
   *     thuộc nhiều xưởng khác nhau, hoặc không tìm thấy package nào
   */
  List<SupplierCostPriceWindowResponse> windowsOf(UUID jobId, List<String> packageIds);

  /**
   * Tính lại các package đã chọn với giá trả sup GHIM ở đợt {@code applyFrom} (bậc cân ship và thuế
   * nhập khẩu vẫn theo ngày giá của đơn), rồi dựng lại tổng + chênh lệch của cả lần đối soát.
   */
  SupplierCostWindowRecalcResponse recalcWithWindow(
      UUID jobId, List<String> packageIds, LocalDateTime applyFrom);
}
