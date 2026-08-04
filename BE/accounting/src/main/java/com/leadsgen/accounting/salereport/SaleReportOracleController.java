package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportJob;
import com.leadsgen.accounting.salereport.dto.SaleReportJobRequest;
import com.leadsgen.accounting.salereport.dto.SaleReportJobResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportRawResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.leadsgen.accounting.salereport.domain.SaleReportQueryType;
import com.leadsgen.accounting.salereport.parse.PackageIdExtractor;
import java.util.List;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

/**
 * Sale report lấy từ Oracle read-only theo khoảng ngày hoặc Package IDs. Query nặng
 * (2-3 phút) nên chạy ASYNC: POST /jobs hoặc /jobs/import-packages tạo job → poll GET /jobs/{id} → khi SUCCEEDED thì lấy kết
 * quả (/result) hoặc tải CSV (/export).
 */
@RestController
@RequestMapping("/api/v1/sale-report")
@RequiredArgsConstructor
public class SaleReportOracleController {

  private final SaleReportJobService jobService;
  private final OracleSaleReportSource oracleSource;

  @PostMapping("/jobs")
  public ResponseEntity<ApiResponse<SaleReportJobResponse>> submit(
      @Valid @RequestBody SaleReportJobRequest request) {
    if (request.from().isAfter(request.to())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Ngày bắt đầu không được sau ngày kết thúc.");
    }
    SaleReportJob job = jobService.submit(request.from(), request.to());
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(SaleReportJobResponse.from(job)));
  }

  @PostMapping(value = "/jobs/import-packages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<SaleReportJobResponse>> submitPackageJob(
      @RequestParam("file") MultipartFile file) {
    List<String> packageIds = PackageIdExtractor.extract(file);
    SaleReportJob job = jobService.submitPackageJob(packageIds);
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/v1/sale-report/jobs/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(SaleReportJobResponse.from(job)));
  }

  @GetMapping("/jobs/{jobId}")
  public ApiResponse<SaleReportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(SaleReportJobResponse.from(jobService.get(jobId)));
  }

  /** POST /jobs/{id}/cancel — hủy job: đánh dấu CANCELLED (commit) rồi hủy query Oracle đang chạy. */
  @PostMapping("/jobs/{jobId}/cancel")
  public ApiResponse<SaleReportJobResponse> cancel(@PathVariable UUID jobId) {
    SaleReportJob job = jobService.cancel(jobId); // set CANCELLED + commit trước
    oracleSource.cancel(jobId); // rồi mới abort statement (worker markFailed sẽ no-op vì đã CANCELLED)
    return ApiResponse.ok(SaleReportJobResponse.from(job));
  }

  @GetMapping("/jobs/{jobId}/result")
  public ApiResponse<SaleReportRawResponse> result(@PathVariable UUID jobId) {
    SaleReportRawData data = jobService.result(jobId);
    return ApiResponse.ok(SaleReportRawResponse.of(data, jobService.get(jobId).isTruncated()));
  }

  @GetMapping("/jobs/{jobId}/export")
  public ResponseEntity<byte[]> export(@PathVariable UUID jobId) {
    SaleReportJob job = jobService.get(jobId);
    byte[] csv = jobService.exportCsv(jobId);
    String filename;
    if (job.getQueryType() == SaleReportQueryType.PACKAGE_IDS) {
      filename = "sale-report_packages_" + job.getPackageCount() + ".csv";
    } else {
      filename = "sale-report_" + job.getFromDate() + "_" + job.getToDate() + ".csv";
    }
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
        .body(csv);
  }
}
