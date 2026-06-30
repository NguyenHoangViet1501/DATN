package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.JobDetailType;
import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobResponse;
import com.leadsgen.accounting.pricing.exception.PriceImportJobNotFoundException;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời job import. {@code submit} lưu job PENDING (commit ngay) rồi phát event để worker @Async
 * xử lý nền — không phụ thuộc worker (tránh circular). Các mark* chạy transaction riêng để trạng
 * thái job luôn được ghi kể cả khi transaction import chính rollback. Chi tiết created/skipped lưu
 * có cấu trúc ở bảng price_import_job_details + bản tóm tắt text ở cột job cho dễ nhìn.
 */
@Service
@RequiredArgsConstructor
public class PriceImportJobServiceImpl implements PriceImportJobService {

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private static final Logger log = LoggerFactory.getLogger(PriceImportJobServiceImpl.class);

  private final PriceImportJobRepository jobRepository;
  private final PriceImportJobDetailRepository detailRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final VariantPriceSheetRepository sheetRepository;
  private final VariantTierPriceRepository tierRepository;
  private final VariantSideFeeRepository sideFeeRepository;
  private final VariantAddonFeeRepository addonRepository;
  private final VariantShippingPriceRepository shippingRepository;

  @Override
  public PriceImportJob submit(
      byte[] content, String sourceFile, PriceSource source, ImportWindow window) {
    PriceImportJob job =
        jobRepository.save(
            PriceImportJob.builder()
                .sourceFile(sourceFile)
                .priceSource(source)
                .applyFrom(window == null ? null : window.applyFrom())
                .applyTo(window == null ? null : window.applyTo())
                .status(PriceImportStatus.PENDING)
                .build());
    eventPublisher.publishEvent(
        new PriceImportSubmittedEvent(job.getId(), content, sourceFile, source, window));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public PriceImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new PriceImportJobNotFoundException("Job không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public List<PriceImportJobDetail> details(UUID id) {
    return detailRepository.findByJobIdOrderById(id);
  }

  @Override
  @Transactional(readOnly = true)
  public PriceImportJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    Page<PriceImportJob> result =
        jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            fromInstant, toExclusive, pageable);
    List<PriceImportJobResponse> items =
        result.getContent().stream().map(PriceImportJobResponse::from).toList();
    return new PriceImportJobPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public PriceImportJobResponse revoke(UUID id) {
    PriceImportJob job = get(id);
    if (job.getPriceSource() != PriceSource.FACTORY) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Chỉ thu hồi được lần import giá xưởng (FACTORY).");
    }
    if (job.getRevokedAt() != null) {
      return PriceImportJobResponse.from(job); // idempotent: đã thu hồi rồi → không đổi gì
    }
    int n =
        sheetRepository.deactivateByBatchId(id)
            + tierRepository.deactivateByBatchId(id)
            + sideFeeRepository.deactivateByBatchId(id)
            + addonRepository.deactivateByBatchId(id)
            + shippingRepository.deactivateByBatchId(id);
    job.setRevokedAt(Instant.now());
    jobRepository.save(job);
    log.info(
        "Thu hồi import giá xưởng {} ({}): tắt active {} dòng giá.", id, job.getSourceFile(), n);
    return PriceImportJobResponse.from(job);
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, ImportSummaryResponse summary) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.SUCCEEDED);
    job.setLocationId(summary.locationId());
    job.setRowsTotal(summary.rowsTotal());
    job.setVariantsPriced(summary.variantsPriced());
    job.setVariantsCreated(summary.variantsCreated());
    job.setProductsCreated(summary.productsCreated());
    job.setRowsSkipped(summary.rowsSkipped());
    job.setSkippedReasons(textOf(summary.details(), JobDetailType.SKIPPED));
    job.setCreatedVariants(
        textOf(summary.details(), JobDetailType.CREATED_PRODUCT, JobDetailType.CREATED_VARIANT));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
    persistDetails(id, summary);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    PriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.FAILED);
    job.setErrorMessage(cap(errorMessage, MAX_ERROR));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  private void persistDetails(UUID jobId, ImportSummaryResponse summary) {
    List<PriceImportJobDetail> rows =
        summary.details().stream().map(d -> toEntity(jobId, d)).toList();
    detailRepository.saveAll(rows);
  }

  private static PriceImportJobDetail toEntity(UUID jobId, ImportDetail d) {
    return PriceImportJobDetail.builder()
        .jobId(jobId)
        .detailType(d.type())
        .shortcode(d.shortcode())
        .productName(d.productName())
        .sizeName(d.sizeName())
        .colorName(d.colorName())
        .locationId(d.locationId())
        .sku(d.sku())
        .variantId(d.variantId())
        .rowNumberInFile(d.rowNumber())
        .reason(d.reason())
        .build();
  }

  /** Tóm tắt text 1 dòng/mục cho cột job (xem nhanh); chi tiết đầy đủ ở bảng details. */
  private static String textOf(List<ImportDetail> details, JobDetailType... types) {
    List<JobDetailType> wanted = List.of(types);
    String text =
        details.stream()
            .filter(d -> wanted.contains(d.type()))
            .map(PriceImportJobServiceImpl::line)
            .collect(Collectors.joining("\n"));
    return cap(text, MAX_TEXT);
  }

  private static String line(ImportDetail d) {
    return switch (d.type()) {
      case CREATED_PRODUCT ->
          "PRODUCT shortcode=%s name=%s".formatted(d.shortcode(), d.productName());
      case PRODUCT_NOT_CREATED ->
          "PRODUCT(chưa tạo) shortcode=%s name=%s location=%s"
              .formatted(d.shortcode(), d.productName(), d.locationId());
      case CREATED_VARIANT ->
          "VARIANT shortcode=%s size=%s color=%s location=%s sku=%s"
              .formatted(d.shortcode(), d.sizeName(), d.colorName(), d.locationId(), d.sku());
      case SKIPPED ->
          "shortcode=%s size=%s color=%s (dòng %s): %s"
              .formatted(d.shortcode(), d.sizeName(), d.colorName(), d.rowNumber(), d.reason());
    };
  }

  private static String cap(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() <= max ? s : s.substring(0, max);
  }
}
