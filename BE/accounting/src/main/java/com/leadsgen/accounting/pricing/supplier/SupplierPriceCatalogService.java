package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.dto.SupplierCatalogPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierRowResponse;
import java.time.LocalDate;
import java.util.List;

/** Trang BẢNG GIÁ TRẢ SUP: danh sách sản phẩm có giá trả sup + giá, và chi tiết SKU khi expand. */
public interface SupplierPriceCatalogService {

  /**
   * 20 product/trang; mỗi product gồm các dòng summary (size × location, color "All color") + giá.
   * CHỈ product đang có giá trả sup.
   *
   * @param q tìm theo tên / shortcode / SKU (null/blank = không lọc)
   * @param tag lọc theo xưởng (tag của location); null/blank = mọi xưởng
   * @param date xem giá hiệu lực vào NGÀY này (nhiều đợt giá có thể chồng nhau); null = hôm nay
   */
  SupplierCatalogPageResponse listCatalog(int page, int size, String q, String tag, LocalDate date);

  /** Chi tiết SKU của đúng 1 dòng (shortcode + size + location) kèm giá trả sup. */
  List<SupplierRowResponse> variantsForRow(
      String shortcode, String size, String locationId, LocalDate date);
}
