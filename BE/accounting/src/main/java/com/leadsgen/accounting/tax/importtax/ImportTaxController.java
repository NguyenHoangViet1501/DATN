package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxJobResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Controller exposed cac API endpoint quan ly thue nhap khau US/WW/EU theo variant.
 */
@RestController
@RequestMapping("/api/v1/tax/import-taxes")
@RequiredArgsConstructor
public class ImportTaxController {

  private static final int MAX_SIZE = 100;

  private final ImportTaxService service;

  /**
   * Lich su import thue phan trang (moi nhat truoc), loc theo ngay created_at.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/imports")
  public ApiResponse<ImportTaxJobPageResponse> listImports(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String q) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(service.listJobs(Math.max(page, 0), safeSize, from, to, q));
  }

  /**
   * Chi tiet 1 job import thue (kem canh bao/dong bi bo).
   */
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("/imports/{jobId}")
  public ApiResponse<ImportTaxJobResponse> importDetail(@PathVariable UUID jobId) {
    return ApiResponse.ok(service.getJob(jobId));
  }

  /**
   * Thu hoi 1 lan import: xoa mem toan bo thue duoc import trong cung file (batch).
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("/imports/{jobId}/revoke")
  public ApiResponse<ImportTaxJobResponse> revokeImport(@PathVariable UUID jobId) {
    return ApiResponse.ok(service.revoke(jobId));
  }

  /**
   * Lay danh sach thue nhap khau phan trang (nhom theo product).
   */
  @GetMapping
  public ApiResponse<ImportTaxCatalogPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String tag,
      @RequestParam(defaultValue = "quantity") String calcType,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate at) {
    return ApiResponse.ok(service.list(page, size, q, tag, calcType, at));
  }

  /**
   * Lay danh sach cac SKU chi tiet (variants) cua mot dong san pham.
   */
  @GetMapping("/{shortcode}/variants")
  public ApiResponse<List<ImportTaxProductRowResponse>> variants(
      @PathVariable String shortcode,
      @RequestParam String size,
      @RequestParam String locationId,
      @RequestParam(defaultValue = "quantity") String calcType,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate at) {
    return ApiResponse.ok(service.listVariants(shortcode, size, locationId, calcType, at));
  }

  /**
   * Import thue nhap khau tu file CSV cho 1 CUA SO hieu luc: {@code applyFrom} bat buoc,
   * {@code applyTo} tuy chon (bo trong = cua so mo).
   */
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<ImportTaxSummaryResponse> importTax(
      @RequestParam("file") MultipartFile file,
      @RequestParam("calcType") String calcType,
      @RequestParam("applyFrom")
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyFrom,
      @RequestParam(value = "applyTo", required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime applyTo)
      throws IOException {
    return ApiResponse.ok(
        service.importTax(
            file.getBytes(), file.getOriginalFilename(), calcType, applyFrom, applyTo));
  }

  /**
   * Xoa mot cau hinh thue theo ID.
   */
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping("/{id}")
  public ApiResponse<Void> delete(@PathVariable Long id) {
    service.delete(id);
    return ApiResponse.ok(null);
  }
}
