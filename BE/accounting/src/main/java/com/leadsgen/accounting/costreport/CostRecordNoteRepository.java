package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Đọc/ghi ghi chú giá vốn (note) theo package của 1 job. */
public interface CostRecordNoteRepository extends JpaRepository<CostRecordNote, Long> {

  /** Toàn bộ note của 1 job — để dựng map (order|package) → note khi hiển thị/xuất báo cáo. */
  List<CostRecordNote> findByJobId(UUID jobId);

  /** Note của NHIỀU job — tab "Invoice theo tháng" gộp nhiều lần đối soát nên nạp 1 lượt. */
  List<CostRecordNote> findByJobIdIn(java.util.Collection<UUID> jobIds);

  /** 1 note theo package (upsert khi lưu ghi chú). */
  Optional<CostRecordNote> findByJobIdAndOrderIdAndPackageId(
      UUID jobId, String orderId, String packageId);
}
