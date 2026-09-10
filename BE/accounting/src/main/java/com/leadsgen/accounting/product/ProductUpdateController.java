package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import com.leadsgen.accounting.product.dto.OracleProductPreviewResponse;
import com.leadsgen.accounting.product.dto.OracleUpdateRequest;
import com.leadsgen.accounting.product.dto.ProductUpdateJobPageResponse;
import com.leadsgen.accounting.product.dto.ProductUpdateJobResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Import file "Update sản phẩm" theo cơ chế ASYNC (§1.21): POST nhận file CSV master → trả 202 +
 * job_id, xử lý chạy nền (tạo bản ghi còn thiếu + đổi SKU variant đã có, KHÔNG đụng bảng giá).
 * Client poll GET /{jobId} để xem tiến độ/kết quả.
 */
@RestController
@RequestMapping("/api/v1/product-updates")
@RequiredArgsConstructor
public class ProductUpdateController {

  private static final int MAX_SIZE = 100;

  /**
   * Số dòng tối đa trả về khi XEM TRƯỚC (tránh payload to + render bảng chậm); job cập nhật vẫn xử lý
   * ĐỦ toàn bộ dù preview bị cắt. Đặt cao để tag cỡ vừa hiện hết, vẫn chặn tag khổng lồ.
   */
  private static final int PREVIEW_CAP = 8000;

  private final ProductUpdateJobService jobService;
  private final OracleProductSource oracleProductSource;

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping
  public ApiResponse<ProductUpdateJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(jobService.listJobs(Math.max(page, 0), safeSize, from, to));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<ProductUpdateJobResponse>> submit(
      @RequestParam("file") MultipartFile file) throws IOException {
    ProductUpdateJob job = jobService.submit(file.getBytes(), file.getOriginalFilename());
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(ProductUpdateJobResponse.from(job)));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/{jobId}")
  public ApiResponse<ProductUpdateJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(
        ProductUpdateJobResponse.from(jobService.get(jobId), jobService.details(jobId)));
  }

  /** GET /oracle/tags — danh sách tag (xưởng) distinct từ Oracle cho dropdown chọn xưởng. */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/oracle/tags")
  public ApiResponse<List<String>> oracleTags() {
    return ApiResponse.ok(oracleProductSource.queryTags());
  }

  /** POST /oracle/preview — query Oracle theo tag (+ shortcode tùy chọn), xem trước (đồng bộ). */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/oracle/preview")
  public ApiResponse<OracleProductPreviewResponse> previewOracle(
      @Valid @RequestBody OracleUpdateRequest request) {
    return ApiResponse.ok(
        OracleProductPreviewResponse.from(
            oracleProductSource.query(request.shortcode(), request.tag()), PREVIEW_CAP));
  }

  /**
   * POST /oracle — xác nhận: tạo job async, worker query lại Oracle rồi đối chiếu (như nút thủ
   * công).
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/oracle")
  public ResponseEntity<ApiResponse<ProductUpdateJobResponse>> submitOracle(
      @Valid @RequestBody OracleUpdateRequest request) {
    ProductUpdateJob job = jobService.submitOracle(request.shortcode(), request.tag());
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/v1/product-updates/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(ProductUpdateJobResponse.from(job)));
  }
}
