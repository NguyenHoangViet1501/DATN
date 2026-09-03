package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementDetailPageResponse;
import java.util.List;
import java.util.UUID;

/** Đọc lịch sử bổ sung của 1 lần đối soát giá vốn tự tính và THU HỒI một lần bổ sung nhập nhầm. */
public interface SupplierCostSupplementHistoryService {

  /** Các lần bổ sung của job, mới nhất trước. */
  List<SupplierCostSupplementBatchResponse> listBatches(UUID jobId);

  /** Chi tiết các dòng của 1 lần bổ sung (phân trang). */
  SupplierCostSupplementDetailPageResponse details(UUID jobId, UUID batchId, int page, int size);

  /**
   * THU HỒI 1 lần bổ sung: trả các package về số xưởng TRƯỚC lần đó (dòng report do lần đó thêm thì
   * xoá), rồi tính lại cả job. Idempotent — thu hồi lại lần đã thu hồi thì không làm gì.
   */
  SupplierCostSupplementBatchResponse revoke(UUID jobId, UUID batchId);
}
