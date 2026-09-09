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

  /**
   * Giá của variant theo TỪNG ĐỢT (mọi đợt đang active) — dùng khi mỗi dòng cần một mốc ngày khác
   * nhau (đối soát giá vốn tra theo payment_date của từng đơn, như bên doanh thu).
   */
  public record SupplierPriceWindows(
      Map<String, Map<LocalDateTime, SupplierPriceCells>> byVariant,
      Map<String, Map<LocalDateTime, LocalDateTime>> windows) {

    public static SupplierPriceWindows empty() {
      return new SupplierPriceWindows(Map.of(), Map.of());
    }

    /** Giá hiệu lực của variant tại mốc {@code at} (đợt thắng theo {@link PriceWindowResolver}). */
    public SupplierPriceCells cellsAt(String variantId, LocalDateTime at) {
      Map<LocalDateTime, SupplierPriceCells> byWindow = byVariant.get(variantId);
      if (byWindow == null || byWindow.isEmpty()) {
        return EMPTY_CELLS;
      }
      LocalDateTime start = PriceWindowResolver.resolveStart(windows.get(variantId), at);
      SupplierPriceCells cells = start == null ? null : byWindow.get(start);
      return cells == null ? EMPTY_CELLS : cells;
    }

    /**
     * Giá của ĐÚNG đợt {@code applyFrom} — bỏ qua việc suy đợt theo ngày. Dùng khi kế toán chọn
     * "đối soát lại theo bảng giá ngày …": variant không có đợt đó thì rỗng (thiếu giá), KHÔNG lặng
     * lẽ lùi sang đợt khác.
     */
    public SupplierPriceCells cellsAtWindow(String variantId, LocalDateTime applyFrom) {
      Map<LocalDateTime, SupplierPriceCells> byWindow = byVariant.get(variantId);
      SupplierPriceCells cells = byWindow == null ? null : byWindow.get(applyFrom);
      return cells == null ? EMPTY_CELLS : cells;
    }
  }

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
   * Nạp giá của MỌI đợt cho tập variant — caller tự chọn đợt theo ngày của từng dòng. Dùng cho đối
   * soát giá vốn: mỗi đơn tra giá theo payment_date của chính nó.
   */
  public SupplierPriceWindows loadAllWindows(List<String> variantIds) {
    if (variantIds.isEmpty()) {
      return SupplierPriceWindows.empty();
    }
    List<SupplierPriceSheet> sheets = sheetRepository.findByVariantIdIn(variantIds);
    if (sheets.isEmpty()) {
      return SupplierPriceWindows.empty();
    }
    Map<String, Map<String, BigDecimal>> printFees = printFeesByVariantWindow(variantIds);
    Map<String, Map<String, AmountPair>> addons = addonsByVariantWindow(variantIds);
    Map<String, Map<String, AmountPair>> shipping = shippingByVariantWindow(variantIds);

    Map<String, Map<LocalDateTime, SupplierPriceCells>> byVariant = new HashMap<>();
    Map<String, Map<LocalDateTime, LocalDateTime>> windows = new HashMap<>();
    for (SupplierPriceSheet sheet : sheets) {
      LocalDateTime start = sheet.getApplyFrom();
      if (start == null) {
        continue;
      }
      String variantId = sheet.getVariantId();
      String key = variantId + "|" + start;
      byVariant
          .computeIfAbsent(variantId, k -> new HashMap<>())
          .put(
              start,
              new SupplierPriceCells(
                  sheet.getSupBaseCode(),
                  sheet.getWeightOz(),
                  sheet.getWeightGram(),
                  sheet.getBlankPrice(),
                  printFees.getOrDefault(key, Map.of()),
                  addons.getOrDefault(key, Map.of()),
                  shipping.getOrDefault(key, Map.of())));
      windows.computeIfAbsent(variantId, k -> new HashMap<>()).put(start, sheet.getApplyTo());
    }
    return new SupplierPriceWindows(byVariant, windows);
  }

  /** Phí mặt in gom theo khoá {@code variantId|apply_from}. */
  private Map<String, Map<String, BigDecimal>> printFeesByVariantWindow(List<String> variantIds) {
    Map<String, Map<String, BigDecimal>> out = new HashMap<>();
    printFeeRepository
        .findByVariantIdIn(variantIds)
        .forEach(
            f ->
                out.computeIfAbsent(
                        f.getVariantId() + "|" + f.getApplyFrom(), k -> new LinkedHashMap<>())
                    .put(f.getFeeType(), f.getAmount()));
    return out;
  }

  private Map<String, Map<String, AmountPair>> addonsByVariantWindow(List<String> variantIds) {
    Map<String, Map<String, AmountPair>> out = new HashMap<>();
    addonRepository
        .findByVariantIdIn(variantIds)
        .forEach(
            a ->
                out.computeIfAbsent(
                        a.getVariantId() + "|" + a.getApplyFrom(), k -> new LinkedHashMap<>())
                    .put(
                        a.getAddonType(), new AmountPair(a.getFirstAmount(), a.getAddingAmount())));
    return out;
  }

  private Map<String, Map<String, AmountPair>> shippingByVariantWindow(List<String> variantIds) {
    Map<String, Map<String, AmountPair>> out = new HashMap<>();
    shippingRepository
        .findByVariantIdIn(variantIds)
        .forEach(
            s ->
                out.computeIfAbsent(
                        s.getVariantId() + "|" + s.getApplyFrom(), k -> new LinkedHashMap<>())
                    .put(
                        s.getMethod().name() + "_" + s.getZone(),
                        new AmountPair(s.getFirstAmount(), s.getAddingAmount())));
    return out;
  }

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
