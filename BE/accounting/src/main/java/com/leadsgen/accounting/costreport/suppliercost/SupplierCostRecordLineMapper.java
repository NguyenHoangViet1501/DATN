package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostServices;
import com.leadsgen.accounting.costreport.calc.SupplierCostSides;
import com.leadsgen.accounting.costreport.calc.SupplierTaxLineInfo;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dựng lại dòng để TÍNH LẠI từ bản ghi đã lưu — dùng khi kế toán bấm "đối soát lại theo bảng giá
 * ngày …". Không cần file Sale report gốc: {@code supplier_cost_records} đã giữ đủ mọi đầu vào mà
 * công thức từng dùng (SKU · variant · qty · số mặt in · cờ dịch vụ · nước/bang · method · nhóm
 * ship · payment_date · 2 cờ thuế).
 *
 * <p>Cố ý KHÔNG resolve lại variant/xưởng từ SKU: phải tính lại trên ĐÚNG variant mà lần đầu đã
 * dùng, nếu không đổi bảng giá lại kèm đổi cả variant thì không ai truy được số.
 *
 * <p>Hai cờ thuế của dòng cũ (import trước khi có cột) là NULL → coi như <b>không miễn IOSS</b> và
 * <b>report có thuế</b>; số dòng phải đoán được trả về cho người dùng biết, xem {@link
 * SupplierCostReconService}.
 */
final class SupplierCostRecordLineMapper {

  /** Nhóm "BGP-SG-&lt;số&gt;-&lt;xưởng&gt;": đuôi xưởng KHÔNG tạo shipping group mới. */
  private static final Pattern SHIPPING_GROUP_WORKSHOP =
      Pattern.compile("^(BGP-SG-[A-Za-z0-9]+)-.+$", Pattern.CASE_INSENSITIVE);

  private SupplierCostRecordLineMapper() {}

  /** Dòng cũ thiếu cờ IOSS/cờ thuế report → phải đoán (đếm để báo lại người dùng). */
  static boolean guessedTaxFlags(SupplierCostRecord record) {
    return record.getIossExempt() == null || record.getReportHasTax() == null;
  }

  static SupplierCostLine toLine(SupplierCostRecord record, SupplierCostContext ctx) {
    String locationId = record.getLocationId();
    // Shortcode/tên sản phẩm không lưu trong bản ghi → tra lại theo SKU. Còn variantId thì LẤY
    // TỪ BẢN GHI (không resolve lại): phải tính trên đúng variant lần đầu đã dùng.
    ProductVariant variant = ctx.variantOf(record.getSku(), record.getFfSku(), locationId);
    String shortcode = variant == null ? null : variant.getProductShortcode();
    return new SupplierCostLine(
        lineKey(record),
        record.getOrderId(),
        nz(record.getPackageId()),
        shipmentKey(record),
        record.getVariantId(),
        locationId,
        record.getQty(),
        new SupplierCostSides(record.getSideFront(), record.getSideBack(), record.getSideOther()),
        new SupplierCostServices(
            record.isSvcPriority(), record.isSvcLabel(), record.isSvcProactive()),
        record.getCountry(),
        record.getAddState(),
        methodOf(record.getShippingMethod()),
        new SupplierTaxLineInfo(
            record.getPaymentDate(),
            ctx.workshopInEu(locationId),
            ctx.workshopInUk(locationId),
            Boolean.TRUE.equals(record.getIossExempt()),
            record.getReportHasTax() == null || record.getReportHasTax(),
            BigDecimal.ZERO),
        shortcode,
        ctx.productName(shortcode));
  }

  /** Khoá dòng — CÙNG dạng với {@code SupplierCostLineMapper.lineKey} để map kết quả về bản ghi. */
  static String lineKey(SupplierCostRecord record) {
    return nz(record.getOrderId())
        + "|"
        + nz(record.getPackageId())
        + "|"
        + nz(record.getShippingSeq())
        + "|"
        + nz(record.getSku());
  }

  /** Có shipping_group → gom theo group (bỏ đuôi xưởng); không có → gom theo package/order. */
  private static String shipmentKey(SupplierCostRecord record) {
    String group = nz(record.getShippingGroup()).trim();
    if (!group.isEmpty()) {
      Matcher m = SHIPPING_GROUP_WORKSHOP.matcher(group);
      return "G|" + (m.matches() ? m.group(1) : group);
    }
    String delivery =
        nz(record.getPackageId()).isBlank() ? nz(record.getOrderId()) : nz(record.getPackageId());
    return "P|" + delivery;
  }

  private static ShippingMethod methodOf(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    String key = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    for (ShippingMethod method : ShippingMethod.values()) {
      if (method.name().equals(key)) {
        return method;
      }
    }
    return null;
  }

  private static String nz(String s) {
    return s == null ? "" : s;
  }
}
