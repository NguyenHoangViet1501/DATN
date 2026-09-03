package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Chi tiết từng dòng của 1 lần import bổ sung. */
public interface SupplierCostSupplementDetailRepository
    extends JpaRepository<SupplierCostSupplementDetail, Long> {

  /** Chi tiết của 1 batch, phân trang — dropdown lịch sử có thể rất dài. */
  Page<SupplierCostSupplementDetail> findByBatchIdOrderById(UUID batchId, Pageable pageable);

  /** Toàn bộ chi tiết của 1 batch — dùng khi THU HỒI (phải trả số cũ cho mọi dòng). */
  List<SupplierCostSupplementDetail> findByBatchIdOrderById(UUID batchId);
}
