package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import com.leadsgen.accounting.pricing.dto.Tier6Row;
import com.leadsgen.accounting.pricing.parse.Tier6SheetParser;
import com.leadsgen.accounting.pricing.parse.Tier6SheetParser.ParsedTier6Sheet;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Nạp giá tier 6: parse file → gom theo SKU (dòng sau ghi đè dòng trước cùng SKU) → match variant
 * theo SKU → upsert {@link VariantTierPrice}(TIER_6, FACTORY). Ghi theo LÔ {@link #CHUNK_SIZE} SKU
 * = 1 transaction (không giữ connection lâu, §1.11/§1.21). KHÔNG đụng các tier khác cũng như parser
 * giá xưởng/CTKM (tránh lỗi chéo).
 */
@Service
@RequiredArgsConstructor
public class Tier6ImportServiceImpl implements Tier6ImportService {

  private static final Logger log = LoggerFactory.getLogger(Tier6ImportServiceImpl.class);
  private static final int CHUNK_SIZE = 500;

  private final Tier6SheetParser parser;
  private final ProductVariantRepository variantRepository;
  private final VariantTierPriceRepository tierRepository;
  private final PlatformTransactionManager transactionManager;

  @Override
  public Tier6ImportResultResponse importTier6(byte[] content) {
    ParsedTier6Sheet parsed = parser.parse(content);
    int rowsTotal = parsed.rows().size() + parsed.skipped();

    // Gom theo SKU (giữ thứ tự, dòng sau cùng SKU ghi đè) → mỗi SKU 1 giá tier 6.
    Map<String, BigDecimal> priceBySku = new LinkedHashMap<>();
    for (Tier6Row row : parsed.rows()) {
      priceBySku.put(row.sku(), row.price());
    }
    return applyPrices(priceBySku, rowsTotal, parsed.skipped());
  }

  @Override
  public Tier6ImportResultResponse applyPrices(
      Map<String, BigDecimal> priceBySku, int rowsTotal, int rowsSkipped) {
    List<String> skus = new ArrayList<>(priceBySku.keySet());
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    int priced = 0;
    int matchedSkus = 0;
    for (int from = 0; from < skus.size(); from += CHUNK_SIZE) {
      List<String> chunk = skus.subList(from, Math.min(from + CHUNK_SIZE, skus.size()));
      int[] chunkResult = tx.execute(s -> upsertChunk(chunk, priceBySku));
      priced += chunkResult[0];
      matchedSkus += chunkResult[1];
    }

    int skuNotFound = skus.size() - matchedSkus;
    log.info(
        "Nạp giá tier 6: rows={} skipped={} priced={} skuNotFound={}",
        rowsTotal,
        rowsSkipped,
        priced,
        skuNotFound);
    return new Tier6ImportResultResponse(rowsTotal, rowsSkipped, priced, skuNotFound);
  }

  /** Upsert 1 lô. Trả [số variant gán giá, số SKU khớp variant]. */
  private int[] upsertChunk(List<String> skus, Map<String, BigDecimal> priceBySku) {
    List<ProductVariant> variants = variantRepository.findBySkuIn(skus);
    if (variants.isEmpty()) {
      return new int[] {0, 0};
    }
    List<String> variantIds = variants.stream().map(ProductVariant::getId).toList();
    // Map sẵn các dòng TIER_6/FACTORY hiện có (1 query) để tránh N+1 khi upsert.
    Map<String, VariantTierPrice> existing = new LinkedHashMap<>();
    for (VariantTierPrice t :
        tierRepository.findByVariantIdInAndPriceSource(variantIds, PriceSource.FACTORY)) {
      if (t.getTierCode() == TierCode.TIER_6) {
        existing.put(t.getVariantId(), t);
      }
    }
    List<VariantTierPrice> toSave = new ArrayList<>(variants.size());
    long matchedSkus = variants.stream().map(ProductVariant::getSku).distinct().count();
    for (ProductVariant v : variants) {
      BigDecimal price = priceBySku.get(v.getSku());
      if (price == null) {
        continue; // variant trùng SKU khác location nhưng SKU không có trong file (an toàn)
      }
      VariantTierPrice entity =
          existing.getOrDefault(
              v.getId(),
              VariantTierPrice.builder()
                  .variantId(v.getId())
                  .tierCode(TierCode.TIER_6)
                  .priceSource(PriceSource.FACTORY)
                  .build());
      entity.setPrice(price.setScale(2, RoundingMode.HALF_UP));
      toSave.add(entity);
    }
    tierRepository.saveAll(toSave);
    return new int[] {toSave.size(), (int) matchedSkus};
  }
}
