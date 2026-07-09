package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxCatalogPageResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxProductRowResponse;
import com.leadsgen.accounting.tax.importtax.dto.ImportTaxSummaryResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Controller exposed cac API endpoint quan ly thue nhap khau US/WW theo variant.
 */
@RestController
@RequestMapping("/api/v1/tax/import-taxes")
@RequiredArgsConstructor
public class ImportTaxController {

  private final ImportTaxService service;

  /**
   * Lay danh sach thue nhap khau phan trang (nhom theo product).
   */
  @GetMapping
  public ApiResponse<ImportTaxCatalogPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String tag) {
    return ApiResponse.ok(service.list(page, size, q, tag));
  }

  /**
   * Lay danh sach cac SKU chi tiet (variants) cua mot dong san pham.
   */
  @GetMapping("/{shortcode}/variants")
  public ApiResponse<List<ImportTaxProductRowResponse>> variants(
      @PathVariable String shortcode,
      @RequestParam String size,
      @RequestParam String locationId) {
    return ApiResponse.ok(service.listVariants(shortcode, size, locationId));
  }

  /**
   * Import thue nhap khau tu file CSV.
   */
  @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ApiResponse<ImportTaxSummaryResponse> importTax(
      @RequestParam("file") MultipartFile file) throws IOException {
    return ApiResponse.ok(service.importTax(file.getBytes()));
  }

  /**
   * Xoa mot cau hinh thue theo ID.
   */
  @DeleteMapping("/{id}")
  public ApiResponse<Void> delete(@PathVariable Long id) {
    service.delete(id);
    return ApiResponse.ok(null);
  }
}
