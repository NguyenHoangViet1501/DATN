package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.dto.PriceImportJobResponse;
import com.leadsgen.accounting.pricing.dto.Tier6DiffPreviewResponse;
import com.leadsgen.accounting.pricing.dto.Tier6OracleUpdateRequest;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Cập nhật giá tier 6 lấy thẳng từ Oracle. {@code /preview} chạy ĐỒNG BỘ và chỉ trả phần CHÊNH LỆCH
 * (Oracle có hơn 20k dòng nhưng gần hết là giữ nguyên); xác nhận thì tạo job ASYNC (§1.21) — worker
 * query lại Oracle rồi ghi giá. Client poll trạng thái ở GET /api/v1/price-imports/{jobId}.
 */
@RestController
@RequestMapping("/api/v1/tier6-price-updates")
@RequiredArgsConstructor
public class Tier6OracleController {

  /**
   * Số dòng CHÊNH LỆCH tối đa trả về khi xem trước (đủ rộng cho một lần cập nhật thật, vẫn chặn
   * payload khổng lồ). Job cập nhật luôn xử lý ĐỦ dù xem trước bị cắt.
   */
  private static final int PREVIEW_CAP = 5000;

  private final Tier6OracleService tier6OracleService;
  private final Tier6OracleJobService jobService;

  /** POST /preview — query Oracle + đối chiếu giá đang lưu, trả số đếm 4 nhóm + dòng chênh lệch. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/preview")
  public ApiResponse<Tier6DiffPreviewResponse> preview(
      @Valid @RequestBody Tier6OracleUpdateRequest request) {
    return ApiResponse.ok(
        tier6OracleService.preview(request.shortcode(), request.tag(), PREVIEW_CAP));
  }

  /** POST / — xác nhận: tạo job async, worker query lại Oracle rồi upsert bậc TIER_6. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping
  public ResponseEntity<ApiResponse<PriceImportJobResponse>> submit(
      @Valid @RequestBody Tier6OracleUpdateRequest request) {
    PriceImportJob job = jobService.submit(request.shortcode(), request.tag());
    URI statusUri =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/v1/price-imports/{id}")
            .buildAndExpand(job.getId())
            .toUri();
    return ResponseEntity.accepted()
        .location(statusUri)
        .body(ApiResponse.ok(PriceImportJobResponse.from(job)));
  }
}
