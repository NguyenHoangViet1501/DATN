package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipWeightPrice;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Nạp TOÀN BỘ giá ship theo bậc cân (mọi xưởng, mọi đợt) một lần cho một lần chạy đối soát.
 *
 * <p>Nạp hết chứ không lọc theo xưởng: bảng này rất nhỏ (một xưởng ~300 dòng) vì giá không phụ
 * thuộc variant, nên một query gọn hơn nhiều lần hỏi lẻ — và tầng calc khỏi cần repository
 * (§1.5.1).
 */
@Component
@RequiredArgsConstructor
public class SupplierShipWeightLoader {

  private final SupplierShipWeightPriceRepository repository;

  /**
   * Bậc cân theo (xưởng, đợt, nước, nhóm SP) + danh sách đợt của từng xưởng, để mỗi đơn tra đúng
   * đợt của NGÀY THANH TOÁN mình — cùng thuật toán chọn đợt với bảng giá trả sup.
   *
   * @param windowsByWorkshop workshopKey → (apply_from → apply_to)
   * @param tiers khoá {@code workshop|apply_from|dest|group} → (trần cân → giá), sắp tăng dần
   */
  public record ShipWeightWindows(
      Map<String, Map<LocalDateTime, LocalDateTime>> windowsByWorkshop,
      Map<String, NavigableMap<Integer, BigDecimal>> tiers) {

    private static final NavigableMap<Integer, BigDecimal> NO_TIERS =
        Collections.unmodifiableNavigableMap(new TreeMap<>());

    public static ShipWeightWindows empty() {
      return new ShipWeightWindows(Map.of(), Map.of());
    }

    /**
     * Bậc cân của (xưởng, nước, nhóm SP) ở đợt hiệu lực tại {@code at}. Rỗng = xưởng/nước/nhóm đó
     * không có giá — caller tự quyết định fallback (vd nhóm riêng → {@code ALL}).
     */
    public NavigableMap<Integer, BigDecimal> tiersAt(
        String workshopKey, String destCountry, String productGroup, LocalDateTime at) {
      if (workshopKey == null || destCountry == null || productGroup == null) {
        return NO_TIERS;
      }
      LocalDateTime start =
          PriceWindowResolver.resolveStart(windowsByWorkshop.get(workshopKey), at);
      if (start == null) {
        return NO_TIERS;
      }
      NavigableMap<Integer, BigDecimal> found =
          tiers.get(key(workshopKey, start, destCountry, productGroup));
      return found == null ? NO_TIERS : found;
    }

    private static String key(
        String workshopKey, LocalDateTime applyFrom, String destCountry, String productGroup) {
      return workshopKey + "|" + applyFrom + "|" + destCountry + "|" + productGroup;
    }
  }

  public ShipWeightWindows loadAll() {
    Map<String, Map<LocalDateTime, LocalDateTime>> windows = new HashMap<>();
    Map<String, NavigableMap<Integer, BigDecimal>> tiers = new HashMap<>();
    for (SupplierShipWeightPrice p : repository.findAll()) {
      windows
          .computeIfAbsent(p.getWorkshopKey(), k -> new HashMap<>())
          .put(p.getApplyFrom(), p.getApplyTo());
      tiers
          .computeIfAbsent(
              ShipWeightWindows.key(
                  p.getWorkshopKey(), p.getApplyFrom(), p.getDestCountry(), p.getProductGroup()),
              k -> new TreeMap<>())
          .put(p.getWeightGMax(), p.getPrice());
    }
    return new ShipWeightWindows(windows, tiers);
  }
}
