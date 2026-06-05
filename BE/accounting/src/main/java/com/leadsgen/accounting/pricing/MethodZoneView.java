package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;

/** Projection (method, zone) distinct của shipping — dựng bộ cột shipping cố định toàn cục. */
public interface MethodZoneView {
  ShippingMethod getMethod();

  String getZone();
}
