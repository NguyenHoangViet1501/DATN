package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Bảng giá trả sup dựng tay cho test — thay cho việc nạp từ DB. Mặc định 1 đợt giá duy nhất (bỏ qua
 * mốc ngày); dùng {@link #from(LocalDateTime)} để khai giá cho MỘT đợt bắt đầu từ mốc đó, khi cần
 * kiểm tra việc tra giá theo payment_date.
 */
class FakeSupplierPrices implements SupplierPriceLookup {

  private final Map<String, BigDecimal> blank = new HashMap<>();
  private final Map<String, BigDecimal> weights = new HashMap<>();
  private final Map<String, BigDecimal> print = new HashMap<>();
  private final Map<String, BigDecimal[]> addons = new HashMap<>();
  private final Map<String, BigDecimal[]> shipping = new HashMap<>();

  /** Bậc ship theo cân: khoá "workshop|country|group" → (trần gram → giá). */
  private final Map<String, NavigableMap<Integer, BigDecimal>> weightShip = new HashMap<>();

  private String zone = "US";

  /** Mốc bắt đầu của đợt giá đang khai; null = đợt "mọi lúc". */
  private LocalDateTime windowStart;

  /** Giá khai sau lời gọi này thuộc đợt bắt đầu từ {@code start}. */
  FakeSupplierPrices from(LocalDateTime start) {
    this.windowStart = start;
    return this;
  }

  /** Khoá tra: đợt "mọi lúc" khớp mọi ngày; đợt có mốc chỉ khớp dòng có ngày >= mốc đó. */
  private String key(String base, LocalDateTime at) {
    if (windowStart != null) {
      return base + "@" + windowStart;
    }
    return at == null ? base : base;
  }

  /**
   * Soi gương {@link com.leadsgen.accounting.pricing.PriceWindowResolver}: đợt THẮNG là mốc lớn
   * nhất còn {@code <= at}; dòng có ngày TRƯỚC mọi đợt thì lùi về đợt SỚM NHẤT (nền) để không mất
   * giá. Không mô phỏng nhánh nền thì test tưởng là "thiếu giá" trong khi thật ra vẫn tra ra tiền.
   */
  private String lookupKey(String base, LocalDateTime at) {
    LocalDateTime best = null;
    LocalDateTime earliest = null;
    for (String k : allKeys()) {
      int idx = k.indexOf('@');
      if (idx < 0 || !k.substring(0, idx).equals(base)) {
        continue;
      }
      LocalDateTime start = LocalDateTime.parse(k.substring(idx + 1));
      if (earliest == null || start.isBefore(earliest)) {
        earliest = start;
      }
      if (at != null && !start.isAfter(at) && (best == null || start.isAfter(best))) {
        best = start;
      }
    }
    if (best == null) {
      best = earliest;
    }
    return best == null ? base : base + "@" + best;
  }

  private java.util.Set<String> allKeys() {
    java.util.Set<String> keys = new java.util.HashSet<>(blank.keySet());
    keys.addAll(print.keySet());
    keys.addAll(addons.keySet());
    keys.addAll(shipping.keySet());
    return keys;
  }

  FakeSupplierPrices blank(String variantId, String price) {
    blank.put(key(variantId, null), new BigDecimal(price));
    return this;
  }

  FakeSupplierPrices print(String variantId, String feeType, String amount) {
    print.put(key(variantId + "|" + feeType, null), new BigDecimal(amount));
    return this;
  }

  FakeSupplierPrices addon(String variantId, String type, String first, String adding) {
    addons.put(
        key(variantId + "|" + type, null),
        new BigDecimal[] {new BigDecimal(first), adding == null ? null : new BigDecimal(adding)});
    return this;
  }

  /**
   * {@code adding = null} = cột "adding" của bảng giá để TRỐNG (vd Nevis) — không phải 0 do khai.
   */
  FakeSupplierPrices ship(
      String variantId, ShippingMethod method, String zoneKey, String first, String adding) {
    shipping.put(
        key(variantId + "|" + method + "|" + zoneKey, null),
        new BigDecimal[] {amount(first), amount(adding)});
    return this;
  }

  private static BigDecimal amount(String value) {
    return value == null ? null : new BigDecimal(value);
  }

  FakeSupplierPrices zone(String value) {
    this.zone = value;
    return this;
  }

  @Override
  public BigDecimal blankPrice(String variantId, LocalDateTime at) {
    return blank.get(lookupKey(variantId, at));
  }

  @Override
  public BigDecimal printFee(String variantId, String feeType, LocalDateTime at) {
    return print.get(lookupKey(variantId + "|" + feeType, at));
  }

  @Override
  public BigDecimal[] addon(String variantId, String addonType, LocalDateTime at) {
    return addons.get(lookupKey(variantId + "|" + addonType, at));
  }

  @Override
  public BigDecimal[] shipping(
      String variantId, ShippingMethod method, String zoneKey, LocalDateTime at) {
    return shipping.get(lookupKey(variantId + "|" + method + "|" + zoneKey, at));
  }

  /** Cân nặng khai theo variant (gram) — chỉ xưởng tính ship theo cân mới cần. */
  FakeSupplierPrices weight(String variantId, String gram) {
    weights.put(variantId, new BigDecimal(gram));
    return this;
  }

  @Override
  public BigDecimal weightGram(String variantId, LocalDateTime at) {
    return weights.get(variantId);
  }

  @Override
  public String zone(String variantId, String locationId, String country, String addState) {
    return zone;
  }

  /**
   * Khai bậc ship theo cân của (xưởng, nước, nhóm SP): {@code shipWeight("Rocky", "GB", "POSTER",
   * 249, "6.50")}. Gọi nhiều lần để thêm bậc.
   */
  FakeSupplierPrices shipWeight(
      String workshopKey, String country, String productGroup, int weightGMax, String price) {
    weightShip
        .computeIfAbsent(workshopKey + "|" + country + "|" + productGroup, k -> new TreeMap<>())
        .put(weightGMax, new BigDecimal(price));
    return this;
  }

  @Override
  public NavigableMap<Integer, BigDecimal> weightShipTiers(
      String workshopKey, String country, String productGroup, LocalDateTime at) {
    NavigableMap<Integer, BigDecimal> tiers =
        weightShip.get(workshopKey + "|" + country + "|" + productGroup);
    return tiers == null ? new TreeMap<>() : tiers;
  }
}
