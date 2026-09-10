package com.leadsgen.accounting.pricing.merged;

import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.merged.dto.MergedImportJobResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import "giá đầy đủ" (MERGED) — API RIÊNG. ASYNC: nhận file + date_version → tạo job, chạy nền,
 * trả jobId ngay (file lớn vài phút sẽ KHÔNG timeout). Client poll GET .../import/{jobId} để xem
 * kết quả. Hiển thị bảng dùng catalog sẵn có với {@code ?source=MERGED}.
 */
@RestController
@RequestMapping("/api/v1/merged-prices")
@RequiredArgsConstructor
public class MergedPriceImportController {

  private final MergedImportJobTracker tracker;
  private final ApplicationEventPublisher eventPublisher;

  /**
   * POST /api/v1/merged-prices/import — nhận file + date_version (yyyy-MM-dd) → tạo job, xử lý nền,
   * trả 202 + job PENDING ngay. SKU đã có giá MERGED với ngày mới hơn sẽ KHÔNG bị ghi đè.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.ACCEPTED)
  public ApiResponse<MergedImportJobResponse> importMerged(
      @RequestParam("file") MultipartFile file,
      @RequestParam("date_version") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate dateVersion)
      throws IOException {
    byte[] content = file.getBytes();
    if (content.length == 0) {
      throw new PriceImportException("File giá đầy đủ rỗng.");
    }
    UUID jobId = tracker.create(file.getOriginalFilename(), dateVersion);
    eventPublisher.publishEvent(
        new MergedImportSubmittedEvent(jobId, content, file.getOriginalFilename(), dateVersion));
    return ApiResponse.ok(tracker.get(jobId));
  }

  /**
   * GET /api/v1/merged-prices/import/{jobId} — trạng thái job (PENDING/RUNNING/SUCCEEDED/FAILED).
   */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/import/{jobId}")
  public ApiResponse<MergedImportJobResponse> status(@PathVariable UUID jobId) {
    MergedImportJobResponse job = tracker.get(jobId);
    if (job == null) {
      throw new PriceImportException("Không tìm thấy job import: " + jobId);
    }
    return ApiResponse.ok(job);
  }
}
