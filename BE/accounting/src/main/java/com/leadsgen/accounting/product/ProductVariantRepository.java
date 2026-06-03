package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductVariant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {

  Optional<ProductVariant> findBySku(String sku);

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
}
