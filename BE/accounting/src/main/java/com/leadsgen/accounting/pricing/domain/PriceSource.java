package com.leadsgen.accounting.pricing.domain;

/**
 * Nguồn giá của 1 dòng giá variant: giá xưởng (mặc định) hay giá khuyến mãi (file CTKM). Đối soát
 * tra {@link #PROMOTION} trước, không có mới tới {@link #FACTORY}.
 */
public enum PriceSource {
  FACTORY,
  PROMOTION,
  MERGED
}
