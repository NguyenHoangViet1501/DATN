package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.PriceWindowResolver;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceSheet;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierPriceCells;
import com.leadsgen.accounting.product.dto.AmountPair;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Nạp giá trả sup của 1 tập variant theo LÔ (4 bảng, tránh N+1) và chỉ giữ dòng của ĐỢT GIÁ hiệu
 * lực vào mốc xem — dùng chung thuật toán chọn window với giá xưởng ({@link PriceWindowResolver}).
 */
@Component
@RequiredArgsConstructor
public class SupplierPriceLoader {

  private final SupplierPriceSheetRepository sheetRepository;
  private final SupplierPrintFeeRepository printFeeRepository;
  private final SupplierAddonFeeRepository addonRepository;
  private final SupplierShippingPriceRepository shippingRepository;

  /** Giá theo variant + đợt giá đã chọn. Rỗng = variant chưa có giá trả sup ở mốc xem. */
  public record SupplierPriceMaps(
      Map<String, SupplierPriceCells> cells, Map<String, LocalDate[]> window) {

    public static SupplierPriceMaps empty() {
      return new SupplierPriceMaps(Map.of(), Map.of());
    }

    public SupplierPriceCells cellsFor(String variantId) {
      return cells.getOrDefault(variantId, EMPTY_CELLS);
    }
  }

  private static final SupplierPriceCells EMPTY_CELLS =
      new SupplierPriceCells(null, null, null, null, Map.of(), Map.of(), Map.of());

  /**
   * @param at mốc xem (đầu ngày được chọn); null = dùng đợt giá nền (apply_from nhỏ nhất).
   */
  public SupplierPriceMaps load(List<String> variantIds, LocalDateTime at) {
    if (variantIds.isEmpty()) {
      return SupplierPriceMaps.empty();
    }
    List<SupplierPriceSheet> sheets = sheetRepository.findByVariantIdIn(variantIds);
    if (sheets.isEmpty()) {
      return SupplierPriceMaps.empty();
    }
    Map<String, LocalDateTime> chosenStart = chosenStart(sheets, at);
    Map<String, Map<String, BigDecimal>> printFees = new HashMap<>();
    printFeeRepository.findByVariantIdIn(variantIds).stream()
        .filter(f -> inWindow(chosenStart, f.getVariantId(), f.getApplyFrom()))
        .forEach(
            f ->
                printFees
                    .computeIfAbsent(f.getVariantId(), k -> new LinkedHashMap<>())
                    .put(f.getFeeType(), f.getAmount()));
    Map<String, Map<String, AmountPair>> addons = new HashMap<>();
    addonRepository.findByVariantIdIn(variantIds).stream()
        .filter(a -> inWindow(chosenStart, a.getVariantId(), a.getApplyFrom()))
        .forEach(
            a ->
                addons
                    .computeIfAbsent(a.getVariantId(), k -> new LinkedHashMap<>())
                    .put(
                        a.getAddonType(), new AmountPair(a.getFirstAmount(), a.getAddingAmount())));
    Map<String, Map<String, AmountPair>> shipping = new HashMap<>();
    shippingRepository.findByVariantIdIn(variantIds).stream()
        .filter(s -> inWindow(chosenStart, s.getVariantId(), s.getApplyFrom()))
        .forEach(
            s ->
                shipping
                    .computeIfAbsent(s.getVariantId(), k -> new LinkedHashMap<>())
                    .put(
                        s.getMethod().name() + "_" + s.getZone(),
                        new AmountPair(s.getFirstAmount(), s.getAddingAmount())));

    Map<String, SupplierPriceCells> cells = new HashMap<>();
    Map<String, LocalDate[]> window = new HashMap<>();
    for (SupplierPriceSheet sheet : sheets) {
      String variantId = sheet.getVariantId();
      if (!Objects.equals(chosenStart.get(variantId), sheet.getApplyFrom())) {
        continue; // dòng của đợt giá khác
      }
      cells.put(
          variantId,
          new SupplierPriceCells(
              sheet.getSupBaseCode(),
              sheet.getWeightOz(),
              sheet.getWeightGram(),
              sheet.getBlankPrice(),
              printFees.getOrDefault(variantId, Map.of()),
              addons.getOrDefault(variantId, Map.of()),
              shipping.getOrDefault(variantId, Map.of())));
      window.put(
          variantId,
          new LocalDate[] {
            sheet.getApplyFrom() == null ? null : sheet.getApplyFrom().toLocalDate(),
            sheet.getApplyTo() == null ? null : sheet.getApplyTo().toLocalDate()
          });
    }
    return new SupplierPriceMaps(cells, window);
  }

  /** apply_from của đợt giá thắng ở mốc {@code at} cho từng variant. */
  private static Map<String, LocalDateTime> chosenStart(
      List<SupplierPriceSheet> sheets, LocalDateTime at) {
    Map<String, Map<LocalDateTime, LocalDateTime>> byVariant = new HashMap<>();
    for (SupplierPriceSheet sheet : sheets) {
      if (sheet.getApplyFrom() != null) {
        byVariant
            .computeIfAbsent(sheet.getVariantId(), k -> new HashMap<>())
            .put(sheet.getApplyFrom(), sheet.getApplyTo());
      }
    }
    Map<String, LocalDateTime> chosen = new HashMap<>();
    byVariant.forEach(
        (variantId, windows) -> {
          LocalDateTime start = PriceWindowResolver.resolveStart(windows, at);
          if (start != null) {
            chosen.put(variantId, start);
          }
        });
    return chosen;
  }

  private static boolean inWindow(
      Map<String, LocalDateTime> chosenStart, String variantId, LocalDateTime rowApplyFrom) {
    return Objects.equals(chosenStart.get(variantId), rowApplyFrom);
  }
}
