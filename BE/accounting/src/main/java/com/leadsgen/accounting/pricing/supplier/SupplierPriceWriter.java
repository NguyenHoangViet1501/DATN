package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierAddonFee;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceSheet;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPrintFee;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierShippingPrice;
import com.leadsgen.accounting.pricing.supplier.parse.ParsedSupplierRow;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Ghi 1 dòng giá trả sup xuống 4 bảng supplier_* theo cửa sổ hiệu lực. Tách khỏi service điều phối
 * để service không phải ôm cả 4 repository (§1.9 ngưỡng dependency).
 *
 * <p>Quy ước version như giá xưởng: bản cũ CÙNG (variant, window) bị soft-delete (active=0, giữ
 * lịch sử) trước khi ghi bản mới; mọi dòng mang {@code batch_id} = jobId để thu hồi theo lô. Tiền 2
 * chữ số thập phân, HALF_UP (§1.8).
 */
@Component
@RequiredArgsConstructor
public class SupplierPriceWriter {

  private final SupplierPriceSheetRepository sheetRepository;
  private final SupplierPrintFeeRepository printFeeRepository;
  private final SupplierAddonFeeRepository addonRepository;
  private final SupplierShippingPriceRepository shippingRepository;

  /**
   * Tắt (active=0) mọi bản giá CÙNG WINDOW của 1 variant — bulk UPDATE chạy ngay để đẩy xuống DB
   * trước các INSERT bản mới (tránh đụng unique 1-active-per-key). Window khác giữ nguyên.
   */
  public void deactivateWindow(String variantId, LocalDateTime applyFrom) {
    sheetRepository.deactivateActive(variantId, applyFrom);
    printFeeRepository.deactivateActive(variantId, applyFrom);
    addonRepository.deactivateActive(variantId, applyFrom);
    shippingRepository.deactivateActive(variantId, applyFrom);
  }

  /** Thu hồi 1 lần import: tắt active toàn bộ giá của batch (giữ lịch sử). Trả số dòng đã tắt. */
  public int deactivateBatch(UUID batchId) {
    return sheetRepository.deactivateByBatchId(batchId)
        + printFeeRepository.deactivateByBatchId(batchId)
        + addonRepository.deactivateByBatchId(batchId)
        + shippingRepository.deactivateByBatchId(batchId);
  }

  /**
   * @return true nếu variant CHƯA có bản giá active ở window này (dòng đầu chạm variant trong lần
   *     import) → các upsert con insert thẳng, bỏ được truy vấn tìm bản cũ.
   */
  public boolean upsertSheet(
      ProductVariant variant, ParsedSupplierRow row, SupplierWriteContext ctx) {
    SupplierPriceSheet sheet =
        sheetRepository.findByVariantIdAndApplyFrom(variant.getId(), ctx.applyFrom()).orElse(null);
    boolean fresh = sheet == null;
    if (fresh) {
      sheet =
          SupplierPriceSheet.builder()
              .variantId(variant.getId())
              .applyFrom(ctx.applyFrom())
              .build();
    }
    sheet.setLocationId(variant.getLocationId());
    sheet.setProductShortcode(variant.getProductShortcode());
    sheet.setSupBaseCode(row.supBaseCode());
    sheet.setWeightOz(scale3(row.weightOz()));
    sheet.setWeightGram(scale2(row.weightGram()));
    sheet.setBlankPrice(scale2(row.blankPrice()));
    sheet.setApplyTo(ctx.applyTo());
    sheet.setSourceFile(ctx.sourceFile());
    sheet.setBatchId(ctx.jobId());
    sheetRepository.save(sheet);
    return fresh;
  }

  public void upsertPrintFees(
      String variantId, Map<String, BigDecimal> fees, SupplierWriteContext ctx, boolean fresh) {
    fees.forEach(
        (type, amount) -> {
          if (amount == null) {
            return;
          }
          SupplierPrintFee entity =
              (fresh
                      ? Optional.<SupplierPrintFee>empty()
                      : printFeeRepository.findByVariantIdAndFeeTypeAndApplyFrom(
                          variantId, type, ctx.applyFrom()))
                  .orElseGet(
                      () ->
                          SupplierPrintFee.builder()
                              .variantId(variantId)
                              .feeType(type)
                              .applyFrom(ctx.applyFrom())
                              .build());
          entity.setAmount(scale2(amount));
          entity.setBatchId(ctx.jobId());
          printFeeRepository.save(entity);
        });
  }

  public void upsertAddons(
      String variantId, List<AddonValue> addons, SupplierWriteContext ctx, boolean fresh) {
    for (AddonValue addon : addons) {
      SupplierAddonFee entity =
          (fresh
                  ? Optional.<SupplierAddonFee>empty()
                  : addonRepository.findByVariantIdAndAddonTypeAndApplyFrom(
                      variantId, addon.type(), ctx.applyFrom()))
              .orElseGet(
                  () ->
                      SupplierAddonFee.builder()
                          .variantId(variantId)
                          .addonType(addon.type())
                          .applyFrom(ctx.applyFrom())
                          .build());
      entity.setFirstAmount(scale2(addon.firstAmount()));
      entity.setAddingAmount(scale2(addon.addingAmount()));
      entity.setBatchId(ctx.jobId());
      addonRepository.save(entity);
    }
  }

  public void upsertShipping(
      String variantId, List<ShippingValue> prices, SupplierWriteContext ctx, boolean fresh) {
    for (ShippingValue ship : prices) {
      SupplierShippingPrice entity =
          (fresh
                  ? Optional.<SupplierShippingPrice>empty()
                  : shippingRepository.findByVariantIdAndMethodAndZoneAndApplyFrom(
                      variantId, ship.method(), ship.zone(), ctx.applyFrom()))
              .orElseGet(
                  () ->
                      SupplierShippingPrice.builder()
                          .variantId(variantId)
                          .method(ship.method())
                          .zone(ship.zone())
                          .applyFrom(ctx.applyFrom())
                          .build());
      entity.setFirstAmount(scale2(ship.firstAmount()));
      entity.setAddingAmount(scale2(ship.addingAmount()));
      entity.setBatchId(ctx.jobId());
      shippingRepository.save(entity);
    }
  }

  private static BigDecimal scale2(BigDecimal v) {
    return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
  }

  /** Weight (oz) có 2-3 chữ số thập phân trong file (vd 3.36) → giữ 3. */
  private static BigDecimal scale3(BigDecimal v) {
    return v == null ? null : v.setScale(3, RoundingMode.HALF_UP);
  }
}
