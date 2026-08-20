package com.leadsgen.accounting.pricing.supplier.dto;

import com.leadsgen.accounting.product.dto.AmountPair;
import java.math.BigDecimal;
import java.util.Map;

/**
 * Các ô của 1 dòng bảng giá TRẢ SUP: thuộc tính base (mã sup, weight) + blank price + phí mặt in +
 * dịch vụ thêm + ship. Map để FE dựng cột động; rỗng = xưởng không có mục đó ("Na").
 *
 * @param printFees key = fee_type (FRONT_PRINT, BACK_PRINT…)
 * @param addons key = addon_type (PRIORITY, ORDER_WITH_LABEL…) — cặp 1st/adding
 * @param shipping key = "&lt;METHOD&gt;_&lt;ZONE&gt;" (vd STANDARD_US_STATE)
 */
public record SupplierPriceCells(
    String supBaseCode,
    BigDecimal weightOz,
    BigDecimal weightGram,
    BigDecimal blankPrice,
    Map<String, BigDecimal> printFees,
    Map<String, AmountPair> addons,
    Map<String, AmountPair> shipping) {}
