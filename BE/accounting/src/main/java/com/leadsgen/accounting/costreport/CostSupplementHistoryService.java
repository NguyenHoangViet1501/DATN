package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.dto.CostSupplementDetailPageResponse;
import java.util.List;
import java.util.UUID;

/** Đọc lịch sử bổ sung của 1 kỳ đối soát giá vốn và THU HỒI một lần bổ sung nhập nhầm. */
public interface CostSupplementHistoryService {

  /** Các lần bổ sung của kỳ, mới nhất trước. */
  List<CostSupplementBatchResponse> listBatches(UUID jobId);

  /** Chi tiết các dòng đổi giá của 1 lần bổ sung (phân trang). */
  CostSupplementDetailPageResponse details(UUID jobId, UUID batchId, int page, int size);

  /**
   * THU HỒI 1 lần bổ sung: trả các dòng về giá TRƯỚC lần đó (dòng do lần đó tạo ra thì xoá), rồi
   * đối soát lại cả kỳ. Idempotent — thu hồi lại lần đã thu hồi thì không làm gì.
   */
  CostSupplementBatchResponse revoke(UUID jobId, UUID batchId);
}
