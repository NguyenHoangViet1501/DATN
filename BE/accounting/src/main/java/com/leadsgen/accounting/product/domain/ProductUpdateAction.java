package com.leadsgen.accounting.product.domain;

/** Loại thay đổi 1 dòng lịch sử update sản phẩm — để biết "đã update cái gì". */
public enum ProductUpdateAction {
  /** Tạo variant mới (kèm bù product/category/location nếu thiếu). */
  VARIANT_CREATED,
  /** Xoá variant (bản trùng dư không giá, hoặc cleanup khác location cùng tag). */
  VARIANT_DELETED,
  /** Đổi SKU của variant đã có (field=sku, old→new). */
  SKU_UPDATED,
  /** Tạo location mới từ file master. */
  LOCATION_CREATED,
  /** Đổi thuộc tính location (field=name/info/tag, old→new). */
  LOCATION_UPDATED,
  /** Tạo product mới (shortcode chưa có). */
  PRODUCT_CREATED,
  /** Tạo category mới. */
  CATEGORY_CREATED,
  /** Dòng bị bỏ qua (kèm lý do ở note). */
  SKIPPED
}
