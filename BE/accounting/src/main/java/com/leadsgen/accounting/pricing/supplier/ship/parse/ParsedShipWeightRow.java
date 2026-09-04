package com.leadsgen.accounting.pricing.supplier.ship.parse;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 1 dòng bảng giá ship theo cân đã parse: một nước × một nhóm sản phẩm, kèm giá của TỪNG BẬC.
 *
 * @param countryLabel tên nước trong file (chỉ để hiển thị)
 * @param destCountry ISO2 lấy từ cột "Code/Weight (gr)"
 * @param productLabel nhãn cột Product ("All", "Poster", "Other Products")
 * @param productGroup nhãn đã chuẩn hoá ({@code ALL}, {@code POSTER}, {@code OTHER_PRODUCTS})
 * @param prices trần cân (gram) → giá; bậc bỏ trống trong file KHÔNG có mặt ở map
 */
public record ParsedShipWeightRow(
    int rowNumber,
    String countryLabel,
    String destCountry,
    String productLabel,
    String productGroup,
    Map<Integer, BigDecimal> prices) {}
