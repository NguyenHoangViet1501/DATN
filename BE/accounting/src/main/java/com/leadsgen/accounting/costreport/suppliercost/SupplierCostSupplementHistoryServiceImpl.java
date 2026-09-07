package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementBatch;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostSupplementDetail;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementDetailPageResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostSupplementDetailResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Đọc lịch sử bổ sung + THU HỒI một lần bổ sung của đối soát giá vốn tự tính.
 *
 * <p>Thu hồi theo LIFO — chỉ lần MỚI NHẤT chưa thu hồi mới được gỡ. Cho gỡ lần cũ trong khi lần mới
 * còn hiệu lực thì cặp số cũ/mới của hai batch chồng nhau và trả về sai.
 *
 * <p>Lượt "đối soát lại theo bảng giá" ({@link CostSupplementKind#PRICE_WINDOW}) chỉ để XEM: không
 * thu hồi được và cũng không chặn LIFO của các lần nạp file — xem {@link #REVOCABLE_KINDS}.
 */
@Service
@RequiredArgsConstructor
public class SupplierCostSupplementHistoryServiceImpl
    implements SupplierCostSupplementHistoryService {

  private static final Logger log =
      LoggerFactory.getLogger(SupplierCostSupplementHistoryServiceImpl.class);

  /** Chỉ 2 loại này thu hồi được; PRICE_WINDOW nằm ngoài (không dựng lại được số cũ đầy đủ). */
  private static final java.util.Set<CostSupplementKind> REVOCABLE_KINDS =
      java.util.EnumSet.of(CostSupplementKind.REPORT, CostSupplementKind.WORKSHOP);

  private final SupplierCostSupplementBatchRepository batchRepository;
  private final SupplierCostSupplementDetailRepository detailRepository;
  private final SupplierCostRecordRepository recordRepository;
  private final SupplierCostJobService jobService;

  @Override
  @Transactional(readOnly = true)
  public List<SupplierCostSupplementBatchResponse> listBatches(UUID jobId) {
    UUID revocableId = newestRevocable(jobId).map(SupplierCostSupplementBatch::getId).orElse(null);
    return batchRepository.findByImportJobIdOrderByCreatedAtDesc(jobId).stream()
        .map(b -> SupplierCostSupplementBatchResponse.from(b, b.getId().equals(revocableId)))
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public SupplierCostSupplementDetailPageResponse details(
      UUID jobId, UUID batchId, int page, int size) {
    requireBatchOfJob(jobId, batchId);
    Page<SupplierCostSupplementDetail> found =
        detailRepository.findByBatchIdOrderById(batchId, PageRequest.of(page, size));
    return new SupplierCostSupplementDetailPageResponse(
        found.getContent().stream().map(SupplierCostSupplementDetailResponse::from).toList(),
        found.getNumber(),
        found.getSize(),
        found.getTotalElements(),
        found.getTotalPages());
  }

  @Override
  @Transactional
  public SupplierCostSupplementBatchResponse revoke(UUID jobId, UUID batchId) {
    SupplierCostSupplementBatch batch = requireBatchOfJob(jobId, batchId);
    if (batch.getRevokedAt() != null) {
      return SupplierCostSupplementBatchResponse.from(batch, false); // idempotent
    }
    if (!REVOCABLE_KINDS.contains(batch.getKind())) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Lượt đối soát lại theo bảng giá không thu hồi được."
              + " Chọn lại đúng bảng giá cũ rồi đối soát lại là về như trước.");
    }
    requireNewestUnrevoked(jobId, batch);

    List<SupplierCostSupplementDetail> details = detailRepository.findByBatchIdOrderById(batchId);
    int restored =
        batch.getKind() == CostSupplementKind.REPORT
            ? revokeReport(jobId, details)
            : revokeWorkshop(jobId, details);
    // Số đã bị sửa thẳng vào record → phải tính lại tổng/chênh lệch/trạng thái của cả job.
    jobService.recomputeJob(jobId);

    batch.setRevokedAt(Instant.now());
    batchRepository.save(batch);
    log.info(
        "Thu hồi lần bổ sung {} ({}, file {}) của job {}: khôi phục {} dòng.",
        batchId,
        batch.getKind(),
        batch.getSourceFile(),
        jobId,
        restored);
    return SupplierCostSupplementBatchResponse.from(batch, false);
  }

  /**
   * Bổ sung report chỉ THÊM line-item (tiền luôn tự tính từ bảng giá) → thu hồi là XOÁ đúng những
   * dòng đó. Không có số cũ nào để trả về.
   */
  private int revokeReport(UUID jobId, List<SupplierCostSupplementDetail> details) {
    Map<String, SupplierCostRecord> byKey =
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId).stream()
            .collect(
                Collectors.toMap(
                    SupplierCostSupplementHistoryServiceImpl::recordKey,
                    r -> r,
                    (a, b) -> a,
                    LinkedHashMap::new));
    List<SupplierCostRecord> toDelete = new ArrayList<>();
    for (SupplierCostSupplementDetail d : details) {
      SupplierCostRecord record = byKey.get(detailKey(d));
      if (record != null) {
        toDelete.add(record);
      }
    }
    if (!toDelete.isEmpty()) {
      recordRepository.deleteAll(toDelete);
    }
    return toDelete.size();
  }

  /**
   * Trả số xưởng của từng package về như trước lần áp file này. Package trước đó CHƯA có số xưởng
   * ({@code ADDED}) thì gỡ sạch — kể cả Invoice no., cờ "đã trả và refund" và tiền hoàn, vì cả ba
   * đều do chính file vừa thu hồi mang tới.
   *
   * <p>Dòng đến từ Sale report thì chỉ GỠ SỐ, không xoá. Riêng dòng GIỮ CHỖ (package chỉ có ở file
   * xưởng, report không có) thì xoá hẳn vì nó sinh ra bởi chính file này — gỡ số thôi sẽ để lại một
   * dòng rỗng trơ trên bảng.
   */
  private int revokeWorkshop(UUID jobId, List<SupplierCostSupplementDetail> details) {
    Map<String, List<SupplierCostRecord>> byPackage =
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId).stream()
            .collect(
                Collectors.groupingBy(
                    SupplierCostRecord::getPackageId, LinkedHashMap::new, Collectors.toList()));
    List<SupplierCostRecord> toSave = new ArrayList<>();
    List<SupplierCostRecord> toDelete = new ArrayList<>();
    int restored = 0;
    for (SupplierCostSupplementDetail d : details) {
      List<SupplierCostRecord> group = byPackage.get(d.getPackageId());
      if (group == null) {
        continue; // package đã bị xoá bởi thao tác khác → không có gì để trả lại
      }
      boolean added = d.getChangeType() == CostSupplementChangeType.ADDED;
      // Dòng giữ chỗ chỉ tồn tại VÌ file xưởng này (package không có trong report) → thu hồi phải
      // XOÁ hẳn, gỡ số xưởng thôi thì còn lại dòng rỗng trơ trên bảng.
      List<SupplierCostRecord> placeholders =
          group.stream().filter(r -> !SupplierCostPackageRecalculator.isReportLine(r)).toList();
      if (!placeholders.isEmpty()) {
        toDelete.addAll(placeholders);
        restored++;
        continue;
      }
      for (SupplierCostRecord r : group) {
        r.setBaseCost(added ? null : d.getOldBase());
        r.setShippingFee(added ? null : d.getOldShip());
        r.setLabelFee(added ? null : d.getOldLabel());
        r.setTaxCost(added ? null : d.getOldTax());
        r.setTotalAmount(added ? null : d.getOldTotal());
        r.setInvoiceNo(added ? null : d.getOldInvoiceNo());
        // Cờ refund + tiền hoàn do CHÍNH file vừa thu hồi sinh ra → gỡ để package quay lại đối soát
        // bình thường; áp lại file xưởng có refund thì cờ được đặt lại.
        r.setPaidAndRefunded(false);
        r.setRefundTotalAmount(null);
        toSave.add(r);
      }
      restored++;
    }
    if (!toSave.isEmpty()) {
      recordRepository.saveAll(toSave);
    }
    if (!toDelete.isEmpty()) {
      recordRepository.deleteAll(toDelete);
    }
    return restored;
  }

  private SupplierCostSupplementBatch requireBatchOfJob(UUID jobId, UUID batchId) {
    SupplierCostSupplementBatch batch =
        batchRepository
            .findById(batchId)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.VALIDATION_ERROR, "Không tìm thấy lần bổ sung này."));
    if (!batch.getImportJobId().equals(jobId)) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Lần bổ sung này không thuộc lần đối soát đang xem.");
    }
    return batch;
  }

  /** Lần bổ sung mới nhất chưa thu hồi TRONG CÁC LOẠI thu hồi được. */
  private java.util.Optional<SupplierCostSupplementBatch> newestRevocable(UUID jobId) {
    return batchRepository.findFirstByImportJobIdAndRevokedAtIsNullAndKindInOrderByCreatedAtDesc(
        jobId, REVOCABLE_KINDS);
  }

  private void requireNewestUnrevoked(UUID jobId, SupplierCostSupplementBatch batch) {
    SupplierCostSupplementBatch newest = newestRevocable(jobId).orElse(null);
    if (newest == null || !newest.getId().equals(batch.getId())) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Chỉ thu hồi được lần bổ sung mới nhất. Hãy thu hồi các lần sau nó trước.");
    }
  }

  /** Khoá line-item của record — trùng khoá upsert của Sale report. */
  private static String recordKey(SupplierCostRecord r) {
    return String.join(
        "|",
        r.getOrderId(),
        r.getPackageId(),
        r.getShippingSeq(),
        nz(r.getSku()),
        nz(r.getFfSku()));
  }

  /** Khoá tương ứng dựng từ dòng lịch sử. */
  private static String detailKey(SupplierCostSupplementDetail d) {
    return String.join(
        "|", d.getOrderId(), d.getPackageId(), d.getShippingSeq(), d.getBurgerSku(), d.getSupSku());
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }
}
