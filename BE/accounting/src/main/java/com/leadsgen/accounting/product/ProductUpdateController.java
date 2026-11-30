package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import com.leadsgen.accounting.product.dto.ProductUpdateJobPageResponse;
import com.leadsgen.accounting.product.dto.ProductUpdateJobResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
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
 * Import file "Update sản phẩm" theo cơ chế ASYNC (§1.21): POST nhận file CSV master → trả 202 +
 * job_id, xử lý chạy nền (tạo bản ghi còn thiếu + đổi SKU variant đã có, KHÔNG đụng bảng giá).
 * Client poll GET /{jobId} để xem tiến độ/kết quả.
 */
@RestController
@RequestMapping("/api/v1/product-updates")
@RequiredArgsConstructor
public class ProductUpdateController {

  private static final int MAX_SIZE = 100;

  private final ProductUpdateJobService jobService;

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
}
