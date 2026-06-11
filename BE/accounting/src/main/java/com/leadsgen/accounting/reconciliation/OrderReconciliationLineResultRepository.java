package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi snapshot đối soát theo từng dòng line-item. */
public interface OrderReconciliationLineResultRepository
    extends JpaRepository<OrderReconciliationLineResult, Long> {

  /** Dòng đối soát của các order trong 1 job (sắp ổn định để FE ghép theo line key). */
  List<OrderReconciliationLineResult>
      findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
          UUID jobId, Collection<String> orderIds);

  /** Xoá snapshot dòng cũ của job trước khi ghi lại (idempotent). */
  @Transactional
  void deleteByJobId(UUID jobId);
}
