package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import java.util.UUID;

/** Đối chiếu file master "Update sản phẩm" → tạo bản ghi còn thiếu + update SKU variant đã có. */
public interface ProductUpdateService {

  /**
   * Import file master: với mỗi dòng, variant CHƯA có → tạo mới (kèm product/category/location còn
   * thiếu); variant ĐÃ có (khớp id + size + màu) → đổi SKU mới. KHÔNG đụng bảng giá của variant.
   */
  ProductUpdateSummary importProductUpdate(byte[] content, String sourceFile, UUID jobId);

  /**
   * Đối chiếu trực tiếp từ {@link ParsedProductSheet} đã có sẵn (vd query từ Oracle, không qua file
   * CSV). Cùng luồng xử lý với {@link #importProductUpdate} — chỉ khác nguồn dòng dữ liệu.
   */
  ProductUpdateSummary importParsedSheet(ParsedProductSheet sheet, String sourceFile, UUID jobId);
}
