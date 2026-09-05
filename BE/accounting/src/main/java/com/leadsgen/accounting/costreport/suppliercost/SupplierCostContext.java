package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierImportTaxLookup;
import com.leadsgen.accounting.costreport.calc.SupplierPriceLookup;
import com.leadsgen.accounting.costreport.calc.SupplierTaxOrderInfo;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Toàn bộ dữ liệu tra cứu của MỘT lần đối soát giá vốn, nạp sẵn 1 lần (tránh N+1) rồi truyền xuống
 * tầng calc.
 *
 * @param variantBySku khoá {@code sku|locationId} và {@code sku} (fallback) → variant, đúng luật
 *     resolve của đối soát doanh thu
 * @param prices giá trả sup của đợt hiệu lực + resolve zone
 * @param importTax cổng tra thuế nhập khẩu theo variant + ngày + vùng
 * @param euTaxRates ISO-2 → thuế suất (EU và UK)
 * @param exemptSellerIds seller được duyệt miễn VAT
 * @param locations locationId → location (để biết xưởng thuộc EU/UK)
 * @param partnerByLocation locationId → tên xưởng ĐÃ GOM nhóm (TSC TTS → TSC, mọi MadEngine →
 *     MadEngine); nạp sẵn từ {@code FactorySupResolver} để tầng này không phải hỏi lại DB
 */
public record SupplierCostContext(
    Map<String, ProductVariant> variantBySku,
    SupplierPriceLookup prices,
    SupplierImportTaxLookup importTax,
    Map<String, BigDecimal> euTaxRates,
    Set<String> exemptSellerIds,
    Map<String, Location> locations,
    Map<String, String> partnerByLocation,
    Map<String, String> productNameByShortcode) {

  /** Tên sản phẩm theo shortcode — Hatta phân nhóm ship mug/hàng khác theo TÊN, xem calculator. */
  public String productName(String shortcode) {
    return shortcode == null ? null : productNameByShortcode.get(shortcode);
  }

  /** Variant theo SKU: ưu tiên đúng xưởng của dòng, không có thì lấy variant cùng SKU bất kỳ. */
  public ProductVariant variantOf(String sku, String ffSku, String locationId) {
    String loc = locationId != null ? locationId : "";
    ProductVariant bySku = lookup(sku, loc);
    return bySku != null ? bySku : lookup(ffSku, loc);
  }

  private ProductVariant lookup(String sku, String loc) {
    if (sku == null || sku.isBlank()) {
      return null;
    }
    ProductVariant exact = variantBySku.get(sku + "|" + loc);
    return exact != null ? exact : variantBySku.get(sku);
  }

  /** Dữ kiện thuế mức ĐƠN (mọi dòng cùng nước nhận + cùng seller). */
  public SupplierTaxOrderInfo taxInfoFor(String country, String iso2, String sellerId) {
    if (iso2 == null) {
      return SupplierTaxOrderInfo.noTax();
    }
    boolean shipToUk = "GB".equals(iso2);
    boolean shipToEu = !shipToUk && euTaxRates.containsKey(iso2);
    return new SupplierTaxOrderInfo(
        euTaxRates.get(iso2), shipToEu, shipToUk, exemptSellerIds.contains(sellerId), iso2);
  }

  public boolean workshopInEu(String locationId) {
    Location location = locationId == null ? null : locations.get(locationId);
    return location != null && location.isEu();
  }

  public boolean workshopInUk(String locationId) {
    Location location = locationId == null ? null : locations.get(locationId);
    return location != null && location.isUk();
  }

  /** Tag xưởng của location (chọn công thức tính); null nếu không biết location. */
  public String workshopTagOf(String locationId) {
    Location location = locationId == null ? null : locations.get(locationId);
    return location == null ? null : location.getTag();
  }

  /**
   * TÊN location (vd "Champy") — dùng để chọn công thức khi nhiều xưởng KHÁC NHAU dùng chung một
   * tag. Tag {@code China} có 5 location (Champy, EffiPrint, Xufa, Tayna, TianLong) là 5 xưởng
   * riêng với bảng giá riêng, nên chọn công thức theo tag sẽ gộp sai. Xem {@code
   * SupplierCostCalculationService#workshopKeyOf}.
   */
  public String workshopNameOf(String locationId) {
    Location location = locationId == null ? null : locations.get(locationId);
    return location == null ? null : location.getName();
  }

  /**
   * Tên xưởng (Partner) ĐÃ GOM nhóm của location — suy từ SKU của dòng, KHÔNG đọc cột Partner của
   * file xưởng. Gom theo đúng quy tắc dùng chung với Check detail / báo cáo nhóm xưởng: biến thể "…
   * TTS" gộp về tên gốc (TSC TTS → TSC), tag Grand gom mọi MadEngine con.
   *
   * <p>Dòng chưa resolve được variant → null (FE hiện "—"); {@code SupplierCostPackageRecalculator}
   * sẽ lấp bằng partner của dòng khác trong cùng package.
   */
  public String partnerOf(String locationId) {
    return locationId == null ? null : partnerByLocation.get(locationId);
  }
}
