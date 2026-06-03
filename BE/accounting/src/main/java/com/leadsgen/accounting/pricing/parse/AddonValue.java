package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.AddonType;
import java.math.BigDecimal;

/** Giá trị addon parse từ 1 dòng (first/adding; ProActive chỉ có first). */
public record AddonValue(AddonType type, BigDecimal firstAmount, BigDecimal addingAmount) {}
