package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;

/**
 * 1 dòng Sale report đã chuẩn bị sẵn cho việc TÍNH giá vốn: variant đã resolve, số mặt in đã tách,
 * cờ dịch vụ và dữ kiện thuế đã đọc sẵn. Tầng calc chỉ nhận record này — không đụng DB, không parse
 * file (§1.5.1).
 *
 * <p>Trạng thái đơn (refund / not processed) KHÔNG có ở đây: giá vốn chỉ cần package có SKU hợp lệ
 * và có giá, hai trạng thái đó không làm đổi số tiền phải trả xưởng.
 *
 * @param lineKey khoá để map ngược kết quả về đúng dòng của caller (order|package|seq|sku)
 * @param shipmentKey khoá gom ship/label: shipping_group nếu có, không thì package/order — cùng
 *     khoá = 1 lần thu phí "first"
 * @param variantId variant đã resolve theo SKU; {@code null} = không tra được giá cho dòng này
 * @param productShortcode shortcode sản phẩm của variant — chỉ xưởng có luật riêng theo shortcode
 *     mới cần (xem {@code XufaSupplierCostCalculator}); {@code null} khi chưa resolve được variant
 */
public record SupplierCostLine(
    String lineKey,
    String orderId,
    String packageId,
    String shipmentKey,
    String variantId,
    String locationId,
    int qty,
    SupplierCostSides sides,
    SupplierCostServices services,
    String country,
    String addState,
    ShippingMethod shippingMethod,
    SupplierTaxLineInfo tax,
    String productShortcode,
    String productName) {

  /** Dòng có shortcode nhưng chưa cần TÊN sản phẩm (chỉ Hatta phân nhóm mug theo tên). */
  public SupplierCostLine(
      String lineKey,
      String orderId,
      String packageId,
      String shipmentKey,
      String variantId,
      String locationId,
      int qty,
      SupplierCostSides sides,
      SupplierCostServices services,
      String country,
      String addState,
      ShippingMethod shippingMethod,
      SupplierTaxLineInfo tax,
      String productShortcode) {
    this(
        lineKey,
        orderId,
        packageId,
        shipmentKey,
        variantId,
        locationId,
        qty,
        sides,
        services,
        country,
        addState,
        shippingMethod,
        tax,
        productShortcode,
        null);
  }

  /** Dòng của xưởng KHÔNG có luật riêng theo shortcode — khỏi phải truyền null ở mọi chỗ gọi. */
  public SupplierCostLine(
      String lineKey,
      String orderId,
      String packageId,
      String shipmentKey,
      String variantId,
      String locationId,
      int qty,
      SupplierCostSides sides,
      SupplierCostServices services,
      String country,
      String addState,
      ShippingMethod shippingMethod,
      SupplierTaxLineInfo tax) {
    this(
        lineKey,
        orderId,
        packageId,
        shipmentKey,
        variantId,
        locationId,
        qty,
        sides,
        services,
        country,
        addState,
        shippingMethod,
        tax,
        null,
        null);
  }

  /**
   * NGÀY GIÁ của dòng = payment_date của đơn (như đối soát doanh thu) → chọn đúng đợt giá trả sup.
   * null (report thiếu ngày) → tầng dưới lấy đợt giá nền.
   */
  public java.time.LocalDateTime priceAt() {
    return tax() == null ? null : tax().paymentDate();
  }

  /** Số lượng an toàn (report thiếu/0 → 1) để không nhân ra 0 tiền. */
  public int safeQty() {
    return Math.max(qty, 1);
  }

  /** Bản sao gắn thuế nhập khẩu — khoản này chỉ chốt được sau khi xét cả đơn (1 lần/package). */
  public SupplierCostLine withImportSurcharge(java.math.BigDecimal surcharge) {
    SupplierTaxLineInfo t = tax();
    return new SupplierCostLine(
        lineKey,
        orderId,
        packageId,
        shipmentKey,
        variantId,
        locationId,
        qty,
        sides,
        services,
        country,
        addState,
        shippingMethod,
        new SupplierTaxLineInfo(
            t.paymentDate(),
            t.workshopInEu(),
            t.workshopInUk(),
            t.iossExempt(),
            t.reportHasTax(),
            surcharge),
        productShortcode,
        productName);
  }
}
