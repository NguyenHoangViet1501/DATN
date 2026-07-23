package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import com.leadsgen.accounting.product.domain.ProductUpdateJobDetail;
import com.leadsgen.accounting.product.domain.ProductUpdateStatus;
import com.leadsgen.accounting.product.dto.ProductUpdateDetail;
import com.leadsgen.accounting.product.dto.ProductUpdateJobPageResponse;
import com.leadsgen.accounting.product.dto.ProductUpdateJobResponse;
import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import com.leadsgen.accounting.product.exception.ProductUpdateJobNotFoundException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời job "Update sản phẩm". {@code submit} lưu job PENDING (commit ngay) rồi phát event để
 * worker @Async xử lý nền. Các mark* chạy transaction riêng để trạng thái luôn được ghi kể cả khi
 * transaction import chính rollback (mirror SaleReportImportJobServiceImpl).
 */
@Service
@RequiredArgsConstructor
public class ProductUpdateJobServiceImpl implements ProductUpdateJobService {

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final ProductUpdateJobRepository jobRepository;
  private final ProductUpdateJobDetailRepository detailRepository;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public ProductUpdateJob submit(byte[] content, String sourceFile) {
    ProductUpdateJob job =
        jobRepository.save(
            ProductUpdateJob.builder()
                .sourceFile(sourceFile)
                .status(ProductUpdateStatus.PENDING)
                .build());
    eventPublisher.publishEvent(new ProductUpdateSubmittedEvent(job.getId(), content, sourceFile));
    return job;
  }

  @Override
  public ProductUpdateJob submitOracle(String shortcode, String tag) {
    String sourceFile =
        "oracle:" + (shortcode == null || shortcode.isBlank() ? "(all)" : shortcode) + "@" + tag;
    ProductUpdateJob job =
        jobRepository.save(
            ProductUpdateJob.builder()
                .sourceFile(sourceFile)
                .status(ProductUpdateStatus.PENDING)
                .build());
    eventPublisher.publishEvent(
        new ProductUpdateOracleSubmittedEvent(job.getId(), shortcode, tag, sourceFile));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public ProductUpdateJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new ProductUpdateJobNotFoundException("Job không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public List<ProductUpdateJobDetail> details(UUID id) {
    return detailRepository.findByJobIdOrderById(id);
  }

  @Override
  @Transactional(readOnly = true)
  public ProductUpdateJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    Page<ProductUpdateJob> result =
        jobRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            fromInstant, toExclusive, pageable);
    List<ProductUpdateJobResponse> items =
        result.getContent().stream().map(ProductUpdateJobResponse::from).toList();
    return new ProductUpdateJobPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    ProductUpdateJob job = get(id);
    job.setStatus(ProductUpdateStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, ProductUpdateSummary summary) {
    ProductUpdateJob job = get(id);
    job.setStatus(ProductUpdateStatus.SUCCEEDED);
    job.setRowsTotal(summary.rowsTotal());
    job.setVariantsCreated(summary.variantsCreated());
    job.setVariantsUpdated(summary.variantsUpdated());
    job.setVariantsUnchanged(summary.variantsUnchanged());
    job.setProductsCreated(summary.productsCreated());
    job.setCategoriesCreated(summary.categoriesCreated());
    job.setLocationsCreated(summary.locationsCreated());
    job.setLocationsUpdated(summary.locationsUpdated());
    job.setRowsSkipped(summary.rowsSkipped());
    job.setSkippedReasons(cap(String.join("\n", summary.skipReasons()), MAX_TEXT));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
    persistDetails(id, summary);
  }

  private void persistDetails(UUID jobId, ProductUpdateSummary summary) {
    List<ProductUpdateJobDetail> rows =
        summary.details().stream().map(d -> toEntity(jobId, d)).toList();
    detailRepository.saveAll(rows);
  }

  private static ProductUpdateJobDetail toEntity(UUID jobId, ProductUpdateDetail d) {
    return ProductUpdateJobDetail.builder()
        .jobId(jobId)
        .action(d.action())
        .rowNumberInFile(d.rowNumber())
        .shortcode(d.shortcode())
        .sku(d.sku())
        .variantId(d.variantId())
        .locationId(d.locationId())
        .field(d.field())
        .oldValue(cap(d.oldValue(), 255))
        .newValue(cap(d.newValue(), 255))
        .note(cap(d.note(), 500))
        .build();
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    ProductUpdateJob job = get(id);
    job.setStatus(ProductUpdateStatus.FAILED);
    job.setErrorMessage(cap(errorMessage, MAX_ERROR));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  private static String cap(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() <= max ? s : s.substring(0, max);
  }
}
