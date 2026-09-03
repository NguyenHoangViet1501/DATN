package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.dto.SupplierCatalogPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierRowResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Xem BẢNG GIÁ TRẢ SUP: danh sách sản phẩm + giá (20/trang) và chi tiết SKU khi expand. */
@RestController
@RequestMapping("/api/v1/supplier-prices")
@RequiredArgsConstructor
public class SupplierPriceCatalogController {

  private static final int MAX_SIZE = 100;

  private final SupplierPriceCatalogService catalogService;

  /** GET /api/v1/supplier-prices?page=&size=&q=&tag=&date= — bảng giá trả sup theo trang. */
  @GetMapping
  public ApiResponse<SupplierCatalogPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String tag,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(catalogService.listCatalog(Math.max(page, 0), safeSize, q, tag, date));
  }

  /** GET /api/v1/supplier-prices/{shortcode}/variants?size=&locationId=&date= — SKU của 1 dòng. */
  @GetMapping("/{shortcode}/variants")
  public ApiResponse<List<SupplierRowResponse>> variants(
      @PathVariable String shortcode,
      @RequestParam String size,
      @RequestParam String locationId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date) {
    return ApiResponse.ok(catalogService.variantsForRow(shortcode, size, locationId, date));
  }
}
