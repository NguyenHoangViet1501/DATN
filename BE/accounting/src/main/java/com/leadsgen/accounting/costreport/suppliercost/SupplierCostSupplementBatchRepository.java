package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementBatch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Lịch sử các lần import bổ sung của 1 lần đối soát giá vốn tự tính. */
public interface SupplierCostSupplementBatchRepository
    extends JpaRepository<SupplierCostSupplementBatch, UUID> {

  /** Toàn bộ lần bổ sung của 1 job, MỚI NHẤT trước (đúng thứ tự hiển thị của lịch sử). */
  List<SupplierCostSupplementBatch> findByImportJobIdOrderByCreatedAtDesc(UUID importJobId);

  /**
   * Lần bổ sung MỚI NHẤT chưa thu hồi của 1 job — chỉ lần này mới được phép thu hồi (LIFO). Thu hồi
   * lần cũ trong khi lần mới còn hiệu lực sẽ ghi đè mất số của lần mới.
   */
  Optional<SupplierCostSupplementBatch>
      findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(UUID importJobId);

  /**
   * Lần bổ sung MỚI NHẤT chưa thu hồi trong các loại THU HỒI ĐƯỢC — dùng để xác định batch được
   * phép gỡ (LIFO). Lượt "đối soát lại theo bảng giá" ({@code PRICE_WINDOW}) không thu hồi được nên
   * phải loại khỏi phép so, nếu không nó sẽ chặn thu hồi các lần nạp file trước đó.
   */
  Optional<SupplierCostSupplementBatch>
      findFirstByImportJobIdAndRevokedAtIsNullAndKindInOrderByCreatedAtDesc(
          UUID importJobId, java.util.Collection<CostSupplementKind> kinds);
}
