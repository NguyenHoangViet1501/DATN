package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Chi tiết từng dòng đổi giá của 1 lần import bổ sung. */
public interface CostSupplementDetailRepository extends JpaRepository<CostSupplementDetail, Long> {

  /** Chi tiết của 1 batch, phân trang — dropdown lịch sử có thể rất dài. */
  Page<CostSupplementDetail> findByBatchIdOrderById(UUID batchId, Pageable pageable);

  /** Toàn bộ chi tiết của 1 batch — dùng khi THU HỒI (phải trả giá cũ cho mọi dòng). */
  List<CostSupplementDetail> findByBatchIdOrderById(UUID batchId);
}
