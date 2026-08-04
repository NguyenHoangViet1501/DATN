package com.leadsgen.accounting.tax.importtax.domain;

/** Loai muc chi tiet trong 1 job import thue. */
public enum TaxJobDetailType {
  /** Shortcode/base chua co product/variant nao tren DB -> khong ap duoc thue (can tao truoc). */
  PRODUCT_NOT_FOUND,
  /** Dong bi bo qua (tag khong ton tai, hoac khong tim thay variant khop size/mau). */
  SKIPPED
}
