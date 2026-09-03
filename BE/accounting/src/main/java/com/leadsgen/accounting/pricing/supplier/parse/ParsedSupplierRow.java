package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ParsedPriceRow;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 1 dòng bảng giá TRẢ SUP đã parse (chưa resolve variant). {@code sizeNames} đã tách từ size gộp
 * ("S,M,L"); {@code locationLabel} là cột Location = TAG (vd "Matterhorn"). Giá trị null =
 * "Na"/rỗng (không áp dụng).
 *
 * @param supBaseCode cột "Mã Sup base" ("Na" → null).
 * @param blankPrice cột "Blank Price" — giá trả sup chỉ 1 mức, không chia bậc tier.
 * @param printFees phí mặt in theo key long-format (FRONT_PRINT, BACK_PRINT…).
 */
public record ParsedSupplierRow(
    int rowNumber,
    String category,
    String product,
    List<String> sizeNames,
    String color,
    String shortcode,
    String locationLabel,
    String supBaseCode,
    BigDecimal weightOz,
    BigDecimal weightGram,
    BigDecimal blankPrice,
    Map<String, BigDecimal> printFees,
    List<AddonValue> addons,
    List<ShippingValue> shippingPrices) {

  /**
   * Chuyển sang {@link ParsedPriceRow} CHỈ gồm phần định danh (category/product/size/color/
   * shortcode/location) để dùng lại {@code VariantResolver} — bộ fan-out "All color" / nhiều size /
   * tạo variant thiếu của bảng giá bán. Phần GIÁ không map sang: giá trả sup ghi vào bảng riêng.
   */
  public ParsedPriceRow toVariantRow() {
    return new ParsedPriceRow(
        rowNumber,
        category,
        product,
        sizeNames,
        color,
        shortcode,
        locationLabel,
        null,
        null,
        null,
        null,
        Map.of(),
        Map.of(),
        List.of(),
        List.of());
  }
}
