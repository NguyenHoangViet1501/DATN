package com.leadsgen.accounting.pricing.domain;

/**
 * Additional Service. PRIORITY và ORDER_WITH_LABEL có cặp 1st/adding; PROACTIVE_TRACKING chỉ dùng
 * first_amount (cột "Surcharge/Package").
 */
public enum AddonType {
  PRIORITY,
  ORDER_WITH_LABEL,
  PROACTIVE_TRACKING
}
