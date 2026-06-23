package com.leadsgen.accounting.pricing.parse;

import com.leadsgen.accounting.pricing.domain.TierCode;
import java.math.BigDecimal;
import java.time.LocalDate;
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
    List<ShippingValue> shippingPrices,
    /**
     * Cửa sổ hiệu lực KM đọc từ note "Apply from" (cột note mới nhất thắng). NULL = không giới hạn.
     */
    LocalDate applyFrom,
    LocalDate applyTo) {

  /**
   * Constructor không có cửa sổ apply (applyFrom/applyTo = null) — cho parser xưởng riêng
   * (Moraine/Snowdon/...) và test; chỉ file CTKM qua parser chuẩn mới bóc được "Apply from".
   */
  public ParsedPriceRow(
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
    this(
        rowNumber,
        category,
        product,
        sizeNames,
        color,
        shortcode,
        locationLabel,
        point,
        markupRate,
        tax,
        shippingGroup,
        tierPrices,
        sideFees,
        addons,
        shippingPrices,
        null,
        null);
  }

  /**
   * Color "All color" → fan-out mọi màu của (shortcode, size). Chấp nhận cả số ít/số nhiều ("All
   * color"/"All colors") vì file mỗi xưởng ghi khác nhau (vd Sierra ghi "All colors").
   */
  public boolean isAllColor() {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("All color") || c.equalsIgnoreCase("All colors");
  }

  /**
   * Color "The rest color" → fan-out các màu của (shortcode, size) CHƯA được dòng màu-cụ-thể nào
   * liệt kê (phần còn lại). Khác "All color" ở chỗ loại trừ các màu đã có giá riêng. Chấp nhận cả
   * số ít/số nhiều.
   */
  public boolean isRestColor() {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("The rest color")
        || c.equalsIgnoreCase("The rest colors")
        || c.equalsIgnoreCase("Rest color")
        || c.equalsIgnoreCase("Rest colors");
  }

  /**
   * Bản sao đổi color — dùng khi 1 dòng liệt kê nhiều màu "A,B,C" → tách thành nhiều dòng 1 màu.
   */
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
        shippingPrices,
        applyFrom,
        applyTo);
  }
}
