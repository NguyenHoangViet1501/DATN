package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import java.util.UUID;

/** Đối chiếu file master "Update sản phẩm" → tạo bản ghi còn thiếu + update SKU variant đã có. */
public interface ProductUpdateService {

  /**
   * Import file master: với mỗi dòng, variant CHƯA có → tạo mới (kèm product/category/location còn
   * thiếu); variant ĐÃ có (khớp id + size + màu) → đổi SKU mới. KHÔNG đụng bảng giá của variant.
   */
  ProductUpdateSummary importProductUpdate(byte[] content, String sourceFile, UUID jobId);
}
