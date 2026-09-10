package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.PriceImportJobPageResponse;
import com.leadsgen.accounting.pricing.dto.PriceImportJobResponse;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Import file "Giá bán" theo cơ chế ASYNC (§1.21): POST nhận file → trả ngay 202 + job_id, việc
 * import chạy nền. Client poll GET /{jobId} để xem tiến độ/kết quả. Location tự suy từ file.
 */
@RestController
@RequestMapping("/api/v1/price-imports")
@RequiredArgsConstructor
public class PriceImportController {

  private static final int MAX_SIZE = 100;

  private final PriceImportJobService jobService;
  private final Tier6ImportService tier6ImportService;

  /**
   * GET /api/v1/price-imports?page=0&size=10&from=2026-06-01&to=2026-06-06 — lịch sử import phân
   * trang (mới nhất trước), lọc theo ngày (created_at, múi giờ VN). Item KHÔNG kèm details.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping
  public ApiResponse<PriceImportJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String q) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(jobService.listJobs(Math.max(page, 0), safeSize, from, to, q));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<PriceImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "source", defaultValue = "FACTORY") PriceSource source,
      @RequestParam(value = "applyFrom", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyFrom,
      @RequestParam(value = "applyTo", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyTo)
      throws IOException {
    // SUPPLIER là nguồn của bảng giá TRẢ SUP (bảng supplier_*) — không được ghi vào variant_* qua
    // endpoint giá bán, xem PriceSource.SUPPLIER. Import giá trả sup dùng /api/v1/supplier-prices.
    if (source == PriceSource.SUPPLIER) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Giá trả sup import qua /api/v1/supplier-prices, không dùng endpoint giá bán.");
    }
    // Giá xưởng: START bắt buộc (window). KM (PROMOTION) giữ nguyên — bỏ qua tham số window.
    ImportWindow window = null;
    if (source == PriceSource.FACTORY) {
      if (applyFrom == null) {
        throw new BusinessException(
            ErrorCode.VALIDATION_ERROR, "Giá xưởng phải có ngày bắt đầu (start).");
      }
      if (applyTo != null && applyTo.isBefore(applyFrom)) {
        throw new BusinessException(
            ErrorCode.VALIDATION_ERROR, "Ngày kết thúc (end) phải sau ngày bắt đầu (start).");
      }
      window = ImportWindow.of(applyFrom, applyTo);
    }
    PriceImportJob job =
        jobService.submit(file.getBytes(), file.getOriginalFilename(), source, window);
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(PriceImportJobResponse.from(job)));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/{jobId}")
  public ApiResponse<PriceImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(
        PriceImportJobResponse.from(jobService.get(jobId), jobService.details(jobId)));
  }

  /**
   * POST /api/v1/price-imports/{jobId}/revoke — thu hồi 1 lần import giá XƯỞNG: soft-delete
   * (active=0) toàn bộ giá của batch, đối soát tự bỏ qua + fallback window khác. Chỉ áp dụng job
   * FACTORY.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/{jobId}/revoke")
  public ApiResponse<PriceImportJobResponse> revoke(@PathVariable UUID jobId) {
    return ApiResponse.ok(jobService.revoke(jobId));
  }

  /**
   * POST /api/v1/price-imports/tier6 — nạp giá tier 6 (file cột S_SKU + TIER_6_PRICE). ĐỒNG BỘ: chỉ
   * upsert bậc TIER_6 (nguồn FACTORY) theo SKU, trả thống kê ngay. Không động tới giá các tier
   * khác.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/tier6", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<Tier6ImportResultResponse> importTier6(
      @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(tier6ImportService.importTier6(file.getBytes()));
  }
}
