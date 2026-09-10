package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceImportJob;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierImportJobResponse;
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
 * Import bảng giá TRẢ SUP theo cơ chế ASYNC (§1.21): POST file + cửa sổ hiệu lực → 202 + job_id,
 * import chạy nền; client poll GET /imports/{jobId}. Location tự suy từ cột Location của file.
 *
 * <p>Endpoint tách khỏi giá bán vì file trả sup dùng chung TAG với file giá bán (vd "Matterhorn") —
 * không thể phân biệt bằng nội dung file.
 */
@RestController
@RequestMapping("/api/v1/supplier-prices")
@RequiredArgsConstructor
public class SupplierPriceImportController {

  private static final int MAX_SIZE = 100;

  private final SupplierPriceImportJobService jobService;

  /** POST /api/v1/supplier-prices/imports — nạp file; applyFrom bắt buộc, applyTo tuỳ chọn. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<SupplierImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam("applyFrom") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyFrom,
      @RequestParam(value = "applyTo", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyTo)
      throws IOException {
    if (applyTo != null && applyTo.isBefore(applyFrom)) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Ngày kết thúc (end) phải sau ngày bắt đầu (start).");
    }
    SupplierPriceImportJob job =
        jobService.submit(
            file.getBytes(), file.getOriginalFilename(), ImportWindow.of(applyFrom, applyTo));
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(SupplierImportJobResponse.from(job)));
  }

  /** GET /api/v1/supplier-prices/imports — lịch sử import (mới nhất trước), lọc ngày + tên file. */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/imports")
  public ApiResponse<SupplierImportJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String q) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(jobService.listJobs(Math.max(page, 0), safeSize, from, to, q));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/imports/{jobId}")
  public ApiResponse<SupplierImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(
        SupplierImportJobResponse.from(jobService.get(jobId), jobService.details(jobId)));
  }

  /** POST /api/v1/supplier-prices/imports/{jobId}/revoke — thu hồi toàn bộ giá của lần import. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/imports/{jobId}/revoke")
  public ApiResponse<SupplierImportJobResponse> revoke(@PathVariable UUID jobId) {
    return ApiResponse.ok(jobService.revoke(jobId));
  }
}
