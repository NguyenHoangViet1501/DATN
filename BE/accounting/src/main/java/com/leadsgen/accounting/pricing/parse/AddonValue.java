package com.leadsgen.accounting.pricing.parse;

import java.math.BigDecimal;

/**
 * Giá trị addon parse từ 1 dòng (first/adding; ProActive chỉ có first). {@code type} là key
 * long-format dạng String (xem {@link com.leadsgen.accounting.pricing.domain.AddonType}) — cột
 * Additional Service mới của xưởng tự sinh key, không cần khai trước.
 */
public record AddonValue(String type, BigDecimal firstAmount, BigDecimal addingAmount) {}
