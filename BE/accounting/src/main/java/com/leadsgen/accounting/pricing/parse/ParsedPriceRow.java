package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.TierCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 1 dòng giá đã parse (chưa resolve variant). {@code sizeNames} đã tách từ size gộp ("S,M,L,XL").
 * {@code locationLabel} là cột Location trong file = TAG (vd "Matterhorn"), service sẽ resolve →
 * location_id. Giá trị null = "Na"/rỗng (không áp dụng).
 */
public record ParsedPriceRow(
    int rowNumber,
    String category,
    String product,
    List<String> sizeNames,
    String color,
    String shortcode,
    String locationLabel,
    BigDecimal point,
    BigDecimal markupRate,
    String tax,
    String shippingGroup,
    Map<TierCode, BigDecimal> tierPrices,
    Map<String, BigDecimal> sideFees,
    List<AddonValue> addons,
    List<ShippingValue> shippingPrices) {

  /** Color "All color" → fan-out mọi màu của (shortcode, size). */
  public boolean isAllColor() {
    return color != null && color.trim().equalsIgnoreCase("All color");
  }

  /**
   * Color "The rest color" → fan-out các màu của (shortcode, size) CHƯA được dòng màu-cụ-thể nào
   * liệt kê (phần còn lại). Khác "All color" ở chỗ loại trừ các màu đã có giá riêng.
   */
  public boolean isRestColor() {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("The rest color") || c.equalsIgnoreCase("Rest color");
  }

  /** Bản sao đổi color — dùng khi 1 dòng liệt kê nhiều màu "A,B,C" → tách thành nhiều dòng 1 màu. */
  public ParsedPriceRow withColor(String newColor) {
    return new ParsedPriceRow(
        rowNumber,
        category,
        product,
        sizeNames,
        newColor,
        shortcode,
        locationLabel,
        point,
        markupRate,
        tax,
        shippingGroup,
        tierPrices,
        sideFees,
        addons,
        shippingPrices);
  }
}
