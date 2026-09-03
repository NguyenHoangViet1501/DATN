package com.leadsgen.accounting.product;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.product.dto.ProductCatalogPageResponse;
import com.leadsgen.accounting.product.dto.ProductRowResponse;
import java.time.LocalDate;
import java.util.List;

/** Trang quản lý sản phẩm: danh sách product + giá (như bảng giá xlsx) và chi tiết SKU. */
public interface ProductCatalogService {

  /**
   * 20 product/trang; mỗi product gồm các dòng summary (size × location, color "All color") + giá.
   *
   * @param q tìm theo tên/shortcode (null/blank = không lọc)
   * @param tag lọc product có variant ở location thuộc tag này (null/blank = mọi tag)
   * @param source FACTORY (giá xưởng — tab mặc định) hoặc PROMOTION (tab "SP khuyến mãi": chỉ
   *     product có giá KM)
   * @param date xem giá XƯỞNG hiệu lực vào NGÀY này (giá xưởng có thể nhiều cửa sổ thời gian chồng
   *     nhau; chỉ xem theo 1 ngày cụ thể). null = hôm nay. KHÔNG áp dụng cho PROMOTION.
   */
  ProductCatalogPageResponse listCatalog(
      int page, int size, String q, String tag, PriceSource source, LocalDate date);

  /**
   * Chi tiết SKU của đúng 1 dòng (shortcode + size + location): các màu/SKU kèm giá theo nguồn.
   *
   * @param date ngày xem giá — phải TRUYỀN LẠI đúng ngày đang lọc ở bảng ngoài, nếu không chi tiết
   *     SKU sẽ hiện giá của đợt hôm nay trong khi bảng ngoài hiện đợt của ngày khác. null = hôm
   *     nay.
   */
  List<ProductRowResponse> variantsForRow(
      String shortcode, String size, String locationId, PriceSource source, LocalDate date);
}
