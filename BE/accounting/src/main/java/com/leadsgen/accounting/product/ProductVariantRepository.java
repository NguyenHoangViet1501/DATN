package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductVariant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {

  Optional<ProductVariant> findBySku(String sku);

  /** Tra nhiều SKU 1 lần (batch, tránh N+1) — dùng cho đối soát theo lô order. */
  List<ProductVariant> findBySkuIn(Collection<String> skus);

  /** Khớp UNIQUE(sku, location) — dùng để tạo variant idempotent (re-import không trùng key). */
  Optional<ProductVariant> findBySkuAndLocationId(String sku, String locationId);

  /**
   * Định danh LOGIC 1 variant (shortcode + size + màu + location) — sku là thuộc tính có thể đổi
   * nên KHÔNG dùng làm khóa. Dùng cho "Update sản phẩm": tìm đúng variant (kể cả bản do import giá
   * tự tạo với sku đoán) để sửa sku chuẩn. Có thể trả >1 nếu dữ liệu từng bị tạo trùng → gom về 1.
   */
  List<ProductVariant> findByProductShortcodeAndSizeNameAndColorNameAndLocationId(
      String shortcode, String sizeName, String colorName, String locationId);

  /**
   * Khớp màu cụ thể (shortcode + size + color). shortcode loose/không unique → có thể nhiều row.
   */
  List<ProductVariant> findByProductShortcodeAndSizeNameAndColorName(
      String shortcode, String sizeName, String colorName);

  /** Fan-out "All color": mọi màu của 1 (shortcode + size) — dùng khi CSV ghi "All color". */
  List<ProductVariant> findByProductShortcodeAndSizeName(String shortcode, String sizeName);

  /**
   * Fan-out "All color" trong tập location của 1 tag (vd Matterhorn = {TSC, TSC TTS}). 1 file giá
   * có thể phủ nhiều location: hàng UL (US Label) ở location Label, hàng thường ở location chính.
   */
  List<ProductVariant> findByProductShortcodeAndSizeNameAndLocationIdIn(
      String shortcode, String sizeName, Collection<String> locationIds);

  /** Khớp màu cụ thể trong tập location của tag — quyết định có cần tạo orphan variant không. */
  List<ProductVariant> findByProductShortcodeAndSizeNameAndColorNameAndLocationIdIn(
      String shortcode, String sizeName, String colorName, Collection<String> locationIds);

  /**
   * Mọi variant (mọi size/màu) của 1 shortcode trong tập location — dùng khi 1 (shortcode,size)
   * chưa có variant: nếu shortcode đã tồn tại (size khác) thì tạo bù size mới bằng cách copy
   * màu+sku từ size đầy đủ nhất.
   */
  List<ProductVariant> findByProductShortcodeAndLocationIdIn(
      String shortcode, Collection<String> locationIds);

  /** Mọi variant của 1 tập shortcode (cho trang catalog: lấy 20 product/trang rồi nạp variant). */
  List<ProductVariant> findByProductShortcodeIn(Collection<String> shortcodes);

  /** Variant của tập shortcode GIỚI HẠN trong tập location (khi lọc theo tag). */
  List<ProductVariant> findByProductShortcodeInAndLocationIdIn(
      Collection<String> shortcodes, Collection<String> locationIds);

  /** Mọi variant của 1 shortcode (mọi location/size/màu) — dùng cho expand chi tiết SKU. */
  List<ProductVariant> findByProductShortcode(String shortcode);

  /** Variant của đúng 1 dòng (shortcode + size + location) — expand ra các màu/SKU của dòng đó. */
  List<ProductVariant> findByProductShortcodeAndSizeNameAndLocationId(
      String shortcode, String sizeName, String locationId);

  /** Shortcode có variant ở tập location (lọc theo tag → location của tag đó). */
  @Query(
      "select distinct v.productShortcode from ProductVariant v where v.locationId in :locationIds")
  List<String> findDistinctShortcodesByLocationIdIn(
      @org.springframework.data.repository.query.Param("locationIds")
          Collection<String> locationIds);

  /** Shortcode có variant với sku chứa q (tìm kiếm theo SKU). */
  @Query(
      "select distinct v.productShortcode from ProductVariant v"
          + " where lower(v.sku) like lower(concat('%', :q, '%'))")
  List<String> findDistinctShortcodesBySkuLike(
      @org.springframework.data.repository.query.Param("q") String q);

  /** Shortcode có variant với sku chứa q trong tập location (khi lọc xưởng + SKU). */
  @Query(
      "select distinct v.productShortcode from ProductVariant v"
          + " where lower(v.sku) like lower(concat('%', :q, '%'))"
          + " and v.locationId in :locationIds")
  List<String> findDistinctShortcodesBySkuLikeAndLocationIdIn(
      @org.springframework.data.repository.query.Param("q") String q,
      @org.springframework.data.repository.query.Param("locationIds") Collection<String> locationIds);
}
