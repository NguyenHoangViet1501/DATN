package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.SellerSummaryNote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Đọc/ghi ghi chú seller (note) theo job. */
public interface SellerSummaryNoteRepository extends JpaRepository<SellerSummaryNote, Long> {

  List<SellerSummaryNote> findByJobId(UUID jobId);

  Optional<SellerSummaryNote> findByJobIdAndSellerId(UUID jobId, String sellerId);
}
