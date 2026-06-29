package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;

/**
 * Giá ship parse từ 1 dòng cho 1 (method, zone). zone = key động theo file (US/US_STATE/WW/C_...).
 */
public record ShippingValue(
    ShippingMethod method, String zone, BigDecimal firstAmount, BigDecimal addingAmount) {}
