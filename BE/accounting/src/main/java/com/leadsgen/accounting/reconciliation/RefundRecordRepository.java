package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.RefundRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

/** Đọc/ghi dòng refund theo job đối soát. */
public interface RefundRecordRepository extends JpaRepository<RefundRecord, Long> {

  /** Toàn bộ refund của 1 job — service lọc theo ngày + gom partner→sup ở tầng Java. */
  List<RefundRecord> findByJobId(UUID jobId);

  /** Xoá refund cũ của job trước khi import lại (ghi đè idempotent). */
  @Transactional
  void deleteByJobId(UUID jobId);
}
