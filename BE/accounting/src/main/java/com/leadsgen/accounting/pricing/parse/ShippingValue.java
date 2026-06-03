package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZone;
import java.math.BigDecimal;

/** Giá ship parse từ 1 dòng cho 1 (method, zone). */
public record ShippingValue(
    ShippingMethod method, ShippingZone zone, BigDecimal firstAmount, BigDecimal addingAmount) {}
