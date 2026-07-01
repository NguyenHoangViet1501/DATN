package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.CheckDetailNote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Đọc/ghi ghi chú Check detail (note) theo job + order. */
public interface CheckDetailNoteRepository extends JpaRepository<CheckDetailNote, Long> {

  List<CheckDetailNote> findByJobId(UUID jobId);

  Optional<CheckDetailNote> findByJobIdAndOrderId(UUID jobId, String orderId);
}
