package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.dto.CostImportJobPageResponse;
import com.leadsgen.accounting.costreport.dto.CostImportJobResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Import file giá vốn theo cơ chế ASYNC (§1.21, mirror Sale report): POST nhận file → trả 202 +
 * job_id, import chạy nền. Client poll GET /{jobId} để xem tiến độ/kết quả. File import là Sale
 * report nhưng chỉ lưu 6 cột giá vốn.
 */
@RestController
@RequestMapping("/api/v1/cost-report-imports")
@RequiredArgsConstructor
public class CostReportImportController {

  private static final int MAX_SIZE = 100;

  private final CostImportJobService jobService;
  private final CostRecordService recordService;
  private final CostReportImportService importService;

  @GetMapping
  public ApiResponse<CostImportJobPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(jobService.listJobs(Math.max(page, 0), safeSize, from, to));
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<CostImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "workshopFile", required = false) MultipartFile workshopFile)
      throws IOException {
    byte[] workshopContent =
        workshopFile == null || workshopFile.isEmpty() ? null : workshopFile.getBytes();
    CostImportJob job =
        jobService.submit(file.getBytes(), file.getOriginalFilename(), workshopContent);
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(CostImportJobResponse.from(job)));
  }

  @GetMapping("/{jobId}")
  public ApiResponse<CostImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(CostImportJobResponse.from(jobService.get(jobId)));
  }

  /**
   * Bổ sung dữ liệu XƯỞNG (file template) cho 1 job đã import: khớp theo PackageID → cập nhật giá
   * xưởng + chênh lệch. Trả số dòng được cập nhật.
   */
  @PostMapping(path = "/{jobId}/workshop-costs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<WorkshopApplyResult> supplementWorkshopCosts(
      @PathVariable UUID jobId, @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(importService.applyWorkshopCosts(jobId, file.getBytes()));
  }

  /**
   * Dữ liệu giá vốn đã lưu của 1 lần import (phân trang phẳng theo line-item). Lọc theo order id,
   * trạng thái đối soát (MATCHED/MISMATCH/NO_INFO), và khoảng payment_date [from, to].
   */
  @GetMapping("/{jobId}/records")
  public ApiResponse<CostRecordPageResponse> records(
      @PathVariable UUID jobId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String orderId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        recordService.recordsForJob(jobId, Math.max(page, 0), safeSize, orderId, status, from, to));
  }
}
