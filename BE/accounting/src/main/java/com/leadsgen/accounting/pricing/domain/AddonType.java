package com.leadsgen.accounting.pricing.domain;

/**
 * Additional Service. PRIORITY và ORDER_WITH_LABEL có cặp 1st/adding; PROACTIVE_TRACKING và
 * DESIGN_FEE chỉ dùng first_amount (1 cột đơn giá trị — "Surcharge/Package", "Design fee").
 */
public enum AddonType {
  PRIORITY,
  ORDER_WITH_LABEL,
  PROACTIVE_TRACKING,
  DESIGN_FEE,
  SLEEVE_PRINTING,
  EMBROIDERY_5K
}
