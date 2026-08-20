package com.leadsgen.accounting.pricing.domain;

/**
 * Nguồn giá của 1 dòng giá variant: giá xưởng (mặc định) hay giá khuyến mãi (file CTKM). Đối soát
 * tra {@link #PROMOTION} trước, không có mới tới {@link #FACTORY}.
 */
public enum PriceSource {
  FACTORY,
  PROMOTION,
  MERGED,

  /**
   * Giá TRẢ SUP (giá vốn xưởng). CHỈ dùng để phân vùng {@code shipping_zone_members} của bảng giá
   * trả sup — giá nằm ở bộ bảng {@code supplier_*} riêng, KHÔNG bao giờ được ghi vào các bảng
   * {@code variant_*}: đối soát doanh thu nạp giá theo variant rồi coi mọi nguồn khác PROMOTION là
   * FACTORY, nên một dòng variant_* mang nguồn này sẽ lọt vào tiền bán.
   */
  SUPPLIER
}
