package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementBatch;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * GHI lịch sử 1 lần import bổ sung của đối soát giá vốn tự tính (batch + các dòng đổi số). Tách
 * riêng khỏi {@link SupplierCostSupplementHistoryService} (đọc + thu hồi) để không tạo vòng phụ
 * thuộc: importer → recorder, còn history service → importer (cần tính lại đối soát sau khi thu
 * hồi).
 */
@Component
@RequiredArgsConstructor
public class SupplierCostSupplementRecorder {

  private static final Logger log = LoggerFactory.getLogger(SupplierCostSupplementRecorder.class);

  private final SupplierCostSupplementBatchRepository batchRepository;
  private final SupplierCostSupplementDetailRepository detailRepository;

  /**
   * Lưu 1 lần bổ sung. KHÔNG có dòng nào đổi số → không ghi gì (áp lại đúng file cũ thì lịch sử
   * không nên phình thêm bản ghi rỗng).
   *
   * @param details chỉ gồm dòng MỚI hoặc dòng ĐỔI SỐ; đã điền sẵn trạng thái sau update
   */
  public void record(
      UUID jobId,
      CostSupplementKind kind,
      String sourceFile,
      List<SupplierCostSupplementDetail> details) {
    if (details.isEmpty()) {
      log.info("Bổ sung {} cho job {} không đổi số dòng nào — không ghi lịch sử.", kind, jobId);
      return;
    }
    long added =
        details.stream().filter(d -> d.getChangeType() == CostSupplementChangeType.ADDED).count();
    SupplierCostSupplementBatch batch =
        SupplierCostSupplementBatch.builder()
            .importJobId(jobId)
            .kind(kind)
            .sourceFile(sourceFile)
            .rowsAdded((int) added)
            .rowsUpdated(details.size() - (int) added)
            .build();
    batchRepository.save(batch);
    details.forEach(d -> d.setBatchId(batch.getId()));
    detailRepository.saveAll(details);
    log.info(
        "Ghi lịch sử bổ sung {} cho job {} (file {}): {} dòng mới, {} dòng đổi số.",
        kind,
        jobId,
        sourceFile,
        added,
        details.size() - added);
  }
}
