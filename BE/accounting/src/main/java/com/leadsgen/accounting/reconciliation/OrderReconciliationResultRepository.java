package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi snapshot kết quả đối soát theo order. */
public interface OrderReconciliationResultRepository
    extends JpaRepository<OrderReconciliationResult, Long> {

  /** Trang kết quả của 1 job, sắp theo order_id (khớp thứ tự /records để FE merge theo trang). */
  Page<OrderReconciliationResult> findByJobIdOrderByOrderIdAsc(UUID jobId, Pageable pageable);

  /** Xoá snapshot cũ của job trước khi ghi lại (idempotent khi tính lại). */
  @Transactional
  void deleteByJobId(UUID jobId);
}
