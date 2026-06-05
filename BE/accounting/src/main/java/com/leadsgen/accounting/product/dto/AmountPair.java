package com.leadsgen.accounting.product.dto;

import java.math.BigDecimal;

/** Cặp phí (item đầu / item thêm) cho addon &amp; shipping. null nếu "Na". */
public record AmountPair(BigDecimal first, BigDecimal adding) {}
