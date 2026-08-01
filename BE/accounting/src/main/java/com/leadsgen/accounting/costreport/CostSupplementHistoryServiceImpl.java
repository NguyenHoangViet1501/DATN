package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostSupplementBatch;
import com.leadsgen.accounting.costreport.domain.CostSupplementChangeType;
import com.leadsgen.accounting.costreport.domain.CostSupplementDetail;
import com.leadsgen.accounting.costreport.domain.CostSupplementKind;
import com.leadsgen.accounting.costreport.dto.CostSupplementBatchResponse;
import com.leadsgen.accounting.costreport.dto.CostSupplementDetailPageResponse;
import com.leadsgen.accounting.costreport.dto.CostSupplementDetailResponse;
import com.leadsgen.accounting.costreport.parse.CostReportParser;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Xem lịch sử bổ sung + thu hồi 1 lần bổ sung nhập nhầm. */
@Service
@RequiredArgsConstructor
public class CostSupplementHistoryServiceImpl implements CostSupplementHistoryService {

  private static final Logger log =
      LoggerFactory.getLogger(CostSupplementHistoryServiceImpl.class);

  private final CostSupplementBatchRepository batchRepository;
  private final CostSupplementDetailRepository detailRepository;
  private final CostRecordRepository recordRepository;
  private final CostReportImportService importService;

  @Override
  @Transactional(readOnly = true)
  public List<CostSupplementBatchResponse> listBatches(UUID jobId) {
    List<CostSupplementBatch> batches =
        batchRepository.findByImportJobIdOrderByCreatedAtDesc(jobId);
    UUID revocableId =
        batchRepository
            .findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(jobId)
            .map(CostSupplementBatch::getId)
            .orElse(null);
    return batches.stream()
        .map(b -> CostSupplementBatchResponse.from(b, b.getId().equals(revocableId)))
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public CostSupplementDetailPageResponse details(UUID jobId, UUID batchId, int page, int size) {
    requireBatchOfJob(jobId, batchId);
    Page<CostSupplementDetail> result =
        detailRepository.findByBatchIdOrderById(batchId, PageRequest.of(page, size));
    return new CostSupplementDetailPageResponse(
        result.getContent().stream().map(CostSupplementDetailResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public CostSupplementBatchResponse revoke(UUID jobId, UUID batchId) {
    CostSupplementBatch batch = requireBatchOfJob(jobId, batchId);
    if (batch.getRevokedAt() != null) {
      return CostSupplementBatchResponse.from(batch, false); // idempotent: đã thu hồi rồi
    }
    requireNewestUnrevoked(jobId, batch);

    List<CostSupplementDetail> details = detailRepository.findByBatchIdOrderById(batchId);
    int restored =
        batch.getKind() == CostSupplementKind.REPORT
            ? revokeReport(jobId, details)
            : revokeWorkshop(jobId, details);
    // Giá đã bị sửa thẳng vào record → phải đối soát lại cả kỳ.
    importService.recomputeJob(jobId);

    batch.setRevokedAt(Instant.now());
    batchRepository.save(batch);
    log.info(
        "Thu hồi lần bổ sung {} ({}, file {}) của job {}: khôi phục {} dòng.",
        batchId,
        batch.getKind(),
        batch.getSourceFile(),
        jobId,
        restored);
    return CostSupplementBatchResponse.from(batch, false);
  }

  /**
   * Thu hồi bổ sung REPORT: mỗi bản ghi lịch sử ứng với ĐÚNG 1 line-item (khoá upsert). ADDED → xoá
   * dòng; UPDATED → trả 4 cột giá CMS + "Ship trả bởi" về giá cũ.
   *
   * <p>Cờ {@code count_shipping_fee} suy LẠI từ paid-by cũ qua {@link
   * CostReportParser#countShippingFee} — luật chỉ nằm 1 chỗ, không chép lại.
   */
  private int revokeReport(UUID jobId, List<CostSupplementDetail> details) {
    int restored = 0;
    List<CostRecord> toDelete = new ArrayList<>();
    List<CostRecord> toSave = new ArrayList<>();
    for (CostSupplementDetail d : details) {
      Optional<CostRecord> found =
          recordRepository
              .findByImportJobIdAndOrderIdAndPackageIdAndBurgerSkuAndSupSkuAndShippingSeq(
                  jobId,
                  d.getOrderId(),
                  d.getPackageId(),
                  d.getBurgerSku(),
                  d.getSupSku(),
                  d.getShippingSeq());
      if (found.isEmpty()) {
        continue; // dòng đã bị xoá bởi thao tác khác → không có gì để trả lại
      }
      CostRecord r = found.get();
      if (d.getChangeType() == CostSupplementChangeType.ADDED) {
        toDelete.add(r);
      } else {
        r.setSupCost(d.getOldBase());
        r.setSupShippingFee(d.getOldShip());
        r.setSupLabelCost(d.getOldLabel());
        r.setSupTaxCost(d.getOldTax());
        r.setShippingPaidBy(d.getOldShippingPaidBy());
        r.setCountShippingFee(CostReportParser.countShippingFee(d.getOldShippingPaidBy()));
        toSave.add(r);
      }
      restored++;
    }
    toSave.removeIf(toDelete::contains);
    if (!toDelete.isEmpty()) {
      recordRepository.deleteAll(toDelete);
    }
    if (!toSave.isEmpty()) {
      recordRepository.saveAll(toSave);
    }
    return restored;
  }

  /**
   * Thu hồi bổ sung XƯỞNG: mỗi bản ghi lịch sử ứng với 1 PACKAGE, số xưởng lặp trên MỌI dòng của
   * package nên phải trả lại cho tất cả. ADDED → xoá cả package (dòng đó do lần bổ sung này tạo).
   */
  private int revokeWorkshop(UUID jobId, List<CostSupplementDetail> details) {
    Map<String, List<CostRecord>> byPackage =
        recordRepository.findByImportJobId(jobId).stream()
            .collect(
                Collectors.groupingBy(CostRecord::getPackageId, LinkedHashMap::new,
                    Collectors.toList()));
    int restored = 0;
    List<CostRecord> toDelete = new ArrayList<>();
    List<CostRecord> toSave = new ArrayList<>();
    for (CostSupplementDetail d : details) {
      List<CostRecord> group = byPackage.get(d.getPackageId());
      if (group == null) {
        continue;
      }
      if (d.getChangeType() == CostSupplementChangeType.ADDED) {
        // CHỈ xoá dòng chỉ-có-ở-xưởng do lần bổ sung này tạo. Nếu về sau report đã mang dòng THẬT
        // cho package thì giữ lại, chỉ gỡ số xưởng — xoá cả nhóm là mất dữ liệu report.
        group.stream()
            .filter(CostSupplementHistoryServiceImpl::isWorkshopOnly)
            .forEach(toDelete::add);
        for (CostRecord r : group) {
          if (!isWorkshopOnly(r)) {
            clearWorkshopValues(r);
            toSave.add(r);
          }
        }
      } else {
        for (CostRecord r : group) {
          if (!isWorkshopOnly(r)) {
            r.setBaseCost(d.getOldBase());
            r.setShippingFee(d.getOldShip());
            r.setLabelFee(d.getOldLabel());
            r.setTaxCost(d.getOldTax());
            r.setTotalAmount(d.getOldTotal());
            r.setPartner(d.getOldPartner());
            r.setInvoiceNo(d.getOldInvoiceNo());
            toSave.add(r);
          }
        }
      }
      restored++;
    }
    toSave.removeIf(toDelete::contains);
    if (!toDelete.isEmpty()) {
      recordRepository.deleteAll(toDelete);
    }
    if (!toSave.isEmpty()) {
      recordRepository.saveAll(toSave);
    }
    return restored;
  }

  /** Dòng chỉ-có-ở-file-xưởng: không có khoá report (order + BG SKU đều rỗng). */
  private static boolean isWorkshopOnly(CostRecord r) {
    return (r.getOrderId() == null || r.getOrderId().isBlank())
        && (r.getBurgerSku() == null || r.getBurgerSku().isBlank());
  }

  /** Gỡ số xưởng khỏi dòng report (thu hồi lần bổ sung đã tạo package đó ở file xưởng). */
  private static void clearWorkshopValues(CostRecord r) {
    r.setPartner(null);
    r.setBaseCost(null);
    r.setShippingFee(null);
    r.setLabelFee(null);
    r.setTaxCost(null);
    r.setTotalAmount(null);
    r.setInvoiceNo(null);
  }

  private CostSupplementBatch requireBatchOfJob(UUID jobId, UUID batchId) {
    CostSupplementBatch batch =
        batchRepository
            .findById(batchId)
            .orElseThrow(
                () ->
                    new BusinessException(
                        ErrorCode.RESOURCE_NOT_FOUND,
                        "Không tìm thấy lần bổ sung: " + batchId));
    if (!batch.getImportJobId().equals(jobId)) {
      throw new BusinessException(
          ErrorCode.RESOURCE_NOT_FOUND, "Lần bổ sung không thuộc kỳ đối soát này.");
    }
    return batch;
  }

  /**
   * Chỉ cho thu hồi lần bổ sung MỚI NHẤT chưa thu hồi. Thu hồi lần cũ trong khi lần mới còn hiệu
   * lực sẽ ghi đè giá của lần mới bằng giá cũ hơn → số sai mà không ai biết.
   */
  private void requireNewestUnrevoked(UUID jobId, CostSupplementBatch batch) {
    CostSupplementBatch newest =
        batchRepository
            .findFirstByImportJobIdAndRevokedAtIsNullOrderByCreatedAtDesc(jobId)
            .orElse(null);
    if (newest == null || !newest.getId().equals(batch.getId())) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Chỉ thu hồi được lần bổ sung mới nhất. Hãy thu hồi các lần sau nó trước.");
    }
  }
}
