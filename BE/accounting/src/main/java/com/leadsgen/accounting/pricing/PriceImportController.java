package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.dto.PriceImportJobResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
 * Import file "Giá bán" theo cơ chế ASYNC (§1.21): POST nhận file → trả ngay 202 + job_id, việc
 * import chạy nền. Client poll GET /{jobId} để xem tiến độ/kết quả. Location tự suy từ file.
 */
@RestController
@RequestMapping("/api/v1/price-imports")
@RequiredArgsConstructor
public class PriceImportController {

  private final PriceImportJobService jobService;

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<PriceImportJobResponse>> submit(
      @RequestParam("file") MultipartFile file) throws IOException {
    PriceImportJob job = jobService.submit(file.getBytes(), file.getOriginalFilename());
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(PriceImportJobResponse.from(job)));
  }

  @GetMapping("/{jobId}")
  public ApiResponse<PriceImportJobResponse> status(@PathVariable UUID jobId) {
    return ApiResponse.ok(
        PriceImportJobResponse.from(jobService.get(jobId), jobService.details(jobId)));
  }
}
