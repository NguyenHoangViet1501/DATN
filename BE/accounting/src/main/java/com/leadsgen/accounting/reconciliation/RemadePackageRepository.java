package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.RemadePackage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Đọc/ghi package remade cần loại khỏi đối soát theo job. */
public interface RemadePackageRepository extends JpaRepository<RemadePackage, Long> {

  /** Toàn bộ package remade của 1 job — dùng dựng tập loại khỏi đối soát. */
  List<RemadePackage> findByJobId(UUID jobId);

  /** Kiểm tra đã lưu (job, order, package) chưa — cộng dồn tránh trùng khi import lại. */
  boolean existsByJobIdAndOrderIdAndPackageId(UUID jobId, String orderId, String packageId);
}
