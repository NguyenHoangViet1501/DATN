package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportDetail;
import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.PriceImportJobDetailRepository;
import com.leadsgen.accounting.pricing.domain.JobDetailType;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.domain.PriceImportStatus;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.exception.PriceImportJobNotFoundException;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceImportJob;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobResponse;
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
 * Vòng đời job import giá trả sup. {@code submit} lưu job PENDING (commit ngay) rồi phát event cho
 * worker @Async — không phụ thuộc worker (tránh circular). Các mark* chạy transaction riêng để
 * trạng thái job luôn được ghi kể cả khi transaction import chính rollback.
 *
 * <p>Chi tiết created/skipped dùng chung bảng {@code price_import_job_details} (khoá job_id là
 * UUID, không FK) — 2 loại job không đụng nhau vì id sinh riêng.
 */
@Service
@RequiredArgsConstructor
public class SupplierPriceImportJobServiceImpl implements SupplierPriceImportJobService {

  private static final Logger log =
      LoggerFactory.getLogger(SupplierPriceImportJobServiceImpl.class);

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final int MAX_CODE = 64;
  private static final int MAX_NAME = 255;
  private static final int MAX_COLOR = 512;
  private static final int MAX_REASON = 500;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final SupplierPriceImportJobRepository jobRepository;
  private final PriceImportJobDetailRepository detailRepository;
  private final SupplierPriceWriter writer;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public SupplierPriceImportJob submit(byte[] content, String sourceFile, ImportWindow window) {
    SupplierPriceImportJob job =
        jobRepository.save(
            SupplierPriceImportJob.builder()
                .sourceFile(sourceFile)
                .applyFrom(window.applyFrom())
                .applyTo(window.applyTo())
                .status(PriceImportStatus.PENDING)
                .build());
    eventPublisher.publishEvent(
        new SupplierPriceImportSubmittedEvent(job.getId(), content, sourceFile, window));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public SupplierPriceImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(
            () -> new PriceImportJobNotFoundException("Job giá trả sup không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public List<PriceImportJobDetail> details(UUID id) {
    return detailRepository.findByJobIdOrderById(id);
  }

  @Override
  @Transactional(readOnly = true)
  public SupplierImportJobPageResponse listJobs(
      int page, int size, LocalDate from, LocalDate to, String q) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    String fileQuery = (q == null || q.isBlank()) ? null : q.trim();
    Page<SupplierPriceImportJob> result =
        fileQuery == null
            ? jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                fromInstant, toExclusive, pageable)
            : jobRepository
                .findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
                    fromInstant, toExclusive, fileQuery, pageable);
    return new SupplierImportJobPageResponse(
        result.getContent().stream().map(SupplierImportJobResponse::from).toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public SupplierImportJobResponse revoke(UUID id) {
    SupplierPriceImportJob job = get(id);
    if (job.getRevokedAt() != null) {
      return SupplierImportJobResponse.from(job); // idempotent: đã thu hồi rồi
    }
    int rows = writer.deactivateBatch(id);
    job.setRevokedAt(Instant.now());
    jobRepository.save(job);
    log.info(
        "Thu hồi import giá trả sup {} ({}): tắt active {} dòng.", id, job.getSourceFile(), rows);
    return SupplierImportJobResponse.from(job);
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    SupplierPriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, ImportSummaryResponse summary) {
    SupplierPriceImportJob job = get(id);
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
    detailRepository.saveAll(summary.details().stream().map(d -> toEntity(id, d)).toList());
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    SupplierPriceImportJob job = get(id);
    job.setStatus(PriceImportStatus.FAILED);
    job.setErrorMessage(cap(errorMessage, MAX_ERROR));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  /** Cắt theo ĐÚNG độ dài cột: dòng nhật ký không được phép làm vỡ INSERT của cả lần import. */
  private static PriceImportJobDetail toEntity(UUID jobId, ImportDetail d) {
    return PriceImportJobDetail.builder()
        .jobId(jobId)
        .detailType(d.type())
        .shortcode(cap(d.shortcode(), MAX_CODE))
        .productName(cap(d.productName(), MAX_NAME))
        .sizeName(cap(d.sizeName(), MAX_CODE))
        .colorName(cap(d.colorName(), MAX_COLOR))
        .locationId(cap(d.locationId(), MAX_CODE))
        .sku(cap(d.sku(), MAX_CODE))
        .variantId(cap(d.variantId(), MAX_CODE))
        .rowNumberInFile(d.rowNumber())
        .reason(cap(d.reason(), MAX_REASON))
        .build();
  }

  /** Tóm tắt text 1 dòng/mục cho cột job (xem nhanh); chi tiết đầy đủ ở bảng details. */
  private static String textOf(List<ImportDetail> details, JobDetailType... types) {
    List<JobDetailType> wanted = List.of(types);
    String text =
        details.stream()
            .filter(d -> wanted.contains(d.type()))
            .map(SupplierPriceImportJobServiceImpl::line)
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
