package com.leadsgen.accounting.pricing.dto;

import java.math.BigDecimal;

/** 1 dòng giá tier 6 đã parse: SKU variant + giá tier 6. */
public record Tier6Row(String sku, BigDecimal price) {}
