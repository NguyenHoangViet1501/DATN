package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierPriceLookup;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceLoader.SupplierPriceWindows;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierPriceCells;
import com.leadsgen.accounting.product.dto.AmountPair;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Nối tầng calc với dữ liệu thật: giá trả sup của MỌI đợt đã nạp sẵn ({@link SupplierPriceWindows})
 * — mỗi dòng tra đúng đợt hiệu lực ở NGÀY GIÁ của nó (payment_date của đơn), giống đối soát doanh
 * thu — cộng resolve zone ship theo membership nguồn {@link PriceSource#SUPPLIER}.
 *
 * <p>Hai thứ đều đắt nếu hỏi lại từng dòng nên cache trong 1 lần chạy: đợt giá theo (variant, ngày)
 * và zone theo (location, country, state).
 */
public class SupplierCostPriceLookup implements SupplierPriceLookup {

  private final SupplierPriceWindows prices;
  private final ShippingZoneResolver zoneResolver;
  private final Map<String, SupplierPriceCells> cellsCache = new HashMap<>();
  private final Map<String, String> zoneCache = new HashMap<>();

  public SupplierCostPriceLookup(SupplierPriceWindows prices, ShippingZoneResolver zoneResolver) {
    this.prices = prices;
    this.zoneResolver = zoneResolver;
  }

  @Override
  public BigDecimal blankPrice(String variantId, LocalDateTime at) {
    return cells(variantId, at).blankPrice();
  }

  @Override
  public BigDecimal printFee(String variantId, String feeType, LocalDateTime at) {
    return cells(variantId, at).printFees().get(feeType);
  }

  @Override
  public BigDecimal[] addon(String variantId, String addonType, LocalDateTime at) {
    return pairOf(cells(variantId, at).addons().get(addonType));
  }

  @Override
  public BigDecimal[] shipping(
      String variantId, ShippingMethod method, String zone, LocalDateTime at) {
    return pairOf(cells(variantId, at).shipping().get(method.name() + "_" + zone));
  }

  @Override
  public String zone(String locationId, String country, String addState) {
    if (locationId == null) {
      return null;
    }
    String key = locationId + "|" + country + "|" + addState;
    return zoneCache.computeIfAbsent(
        key, k -> zoneResolver.resolve(locationId, country, addState, PriceSource.SUPPLIER));
  }

  private SupplierPriceCells cells(String variantId, LocalDateTime at) {
    return cellsCache.computeIfAbsent(variantId + "|" + at, k -> prices.cellsAt(variantId, at));
  }

  private static BigDecimal[] pairOf(AmountPair pair) {
    return pair == null ? null : new BigDecimal[] {pair.first(), pair.adding()};
  }
}
