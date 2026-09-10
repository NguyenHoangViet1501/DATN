package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobPageResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipImportJobResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightImportResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightTableResponse;
import com.leadsgen.accounting.pricing.supplier.ship.dto.ShipWeightWorkshopResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Bảng giá SHIP TRẢ SUP tính theo cân: import + xem. Chạy đồng bộ (file nhỏ) nên trả kết quả ngay,
 * không có job/poll như bảng giá trả sup.
 */
@RestController
@RequestMapping("/api/v1/supplier-ship-prices")
@RequiredArgsConstructor
public class SupplierShipWeightController {

  private static final int MAX_SIZE = 100;

  private final SupplierShipWeightService service;

  /** GET /api/v1/supplier-ship-prices/workshops — xưởng nào đang có giá ship theo cân. */
  @GetMapping("/workshops")
  public ApiResponse<List<ShipWeightWorkshopResponse>> workshops() {
    return ApiResponse.ok(service.listWorkshops());
  }

  /** GET /api/v1/supplier-ship-prices?workshopKey=&date= — bảng giá của xưởng ở đợt theo ngày. */
  @GetMapping
  public ApiResponse<ShipWeightTableResponse> table(
      @RequestParam String workshopKey,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date) {
    return ApiResponse.ok(service.getTable(workshopKey, date));
  }

  /** POST /api/v1/supplier-ship-prices/imports — nạp file; applyFrom bắt buộc, applyTo tuỳ chọn. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/imports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<ShipWeightImportResponse> importSheet(
      @RequestParam("file") MultipartFile file,
      @RequestParam("workshopKey") String workshopKey,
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
    return ApiResponse.ok(
        service.importSheet(
            file.getBytes(),
            file.getOriginalFilename(),
            workshopKey,
            ImportWindow.of(applyFrom, applyTo)));
  }

  /** GET /api/v1/supplier-ship-prices/imports?page=&size=&from=&to=&q= — lịch sử import. */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/imports")
  public ApiResponse<ShipImportJobPageResponse> history(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String q) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(service.history(Math.max(page, 0), safeSize, from, to, q));
  }

  /** POST /api/v1/supplier-ship-prices/imports/{id}/revoke — thu hồi 1 lần import. */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/imports/{id}/revoke")
  public ApiResponse<ShipImportJobResponse> revoke(@PathVariable UUID id) {
    return ApiResponse.ok(service.revoke(id));
  }
}
