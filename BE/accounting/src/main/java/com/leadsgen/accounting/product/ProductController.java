package com.leadsgen.accounting.product;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.product.dto.ProductCatalogPageResponse;
import com.leadsgen.accounting.product.dto.ProductRowResponse;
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

/** Trang quản lý sản phẩm: danh sách product + giá (20/trang) và chi tiết SKU khi expand. */
@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

  private static final int MAX_SIZE = 100;

  private final ProductCatalogService productCatalogService;

  /** GET /api/v1/products?page=0&size=20 — 20 product/trang, kèm giá summary. */
  @GetMapping
  public ApiResponse<ProductCatalogPageResponse> list(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) String q,
      @RequestParam(required = false) String tag,
      @RequestParam(defaultValue = "FACTORY") PriceSource source,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date) {
    int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
    return ApiResponse.ok(
        productCatalogService.listCatalog(Math.max(page, 0), safeSize, q, tag, source, date));
  }

  /**
   * GET /api/v1/products/{shortcode}/variants?size=&locationId=&source=&date= — SKU của đúng 1
   * dòng. {@code date} = ngày xem giá (đợt hiệu lực), bỏ trống là hôm nay.
   */
  @GetMapping("/{shortcode}/variants")
  public ApiResponse<List<ProductRowResponse>> variants(
      @PathVariable String shortcode,
      @RequestParam String size,
      @RequestParam String locationId,
      @RequestParam(defaultValue = "FACTORY") PriceSource source,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate date) {
    return ApiResponse.ok(
        productCatalogService.variantsForRow(shortcode, size, locationId, source, date));
  }
}
