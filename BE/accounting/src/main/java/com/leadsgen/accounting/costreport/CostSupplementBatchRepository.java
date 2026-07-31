package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostSupplementBatch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Lịch sử các lần import bổ sung của 1 kỳ đối soát giá vốn. */
public interface CostSupplementBatchRepository extends JpaRepository<CostSupplementBatch, UUID> {

  /** Toàn bộ lần bổ sung của 1 kỳ, MỚI NHẤT trước (đúng thứ tự hiển thị của lịch sử). */
  List<CostSupplementBatch> findByImportJobIdOrderByCreatedAtDesc(UUID importJobId);

  /**
   * Lần bổ sung MỚI NHẤT chưa thu hồi của 1 kỳ — chỉ lần này mới được phép thu hồi (LIFO). Thu hồi
   * lần cũ trong khi lần mới còn hiệu lực sẽ ghi đè mất giá của lần mới.
   */
  Optional<CostSupplementBatch> findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(
      UUID importJobId);
}
