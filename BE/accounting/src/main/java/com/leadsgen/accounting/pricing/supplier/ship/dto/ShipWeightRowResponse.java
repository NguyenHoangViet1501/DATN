package com.leadsgen.accounting.pricing.supplier.ship.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 1 dòng bảng ship theo cân cho FE — dạng RỘNG như file gốc: mỗi bậc là một cột.
 *
 * @param prices khoá = trần cân dạng chuỗi ("249"); bậc xưởng không nhận thì KHÔNG có khoá (FE để
 *     trống, không hiện 0)
 */
public record ShipWeightRowResponse(
    String countryLabel,
    String destCountry,
    String productLabel,
    String productGroup,
    Map<String, BigDecimal> prices) {}
