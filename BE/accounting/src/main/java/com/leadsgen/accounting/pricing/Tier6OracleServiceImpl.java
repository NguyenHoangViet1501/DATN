package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.calc.Tier6Diff;
import com.leadsgen.accounting.pricing.calc.Tier6DiffCalculator;
import com.leadsgen.accounting.pricing.calc.VariantTier6Snapshot;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.pricing.dto.OracleTier6Row;
import com.leadsgen.accounting.pricing.dto.Tier6DiffPreviewResponse;
import com.leadsgen.accounting.pricing.dto.Tier6ImportResultResponse;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Điều phối luồng "tự động cập nhật giá tier 6": query Oracle → nạp giá đang lưu → gọi {@link
 * Tier6DiffCalculator} (thuần tính toán) → trả xem trước, hoặc ghi thật qua {@link
 * Tier6ImportService} (dùng chung đường ghi với import file, §1.5.2).
 *
 * <p>Nạp giá hiện tại theo LÔ {@link #CHUNK_SIZE} SKU để không bao giờ {@code findAll()} hay bắn IN
 * hai chục nghìn phần tử (§1.11).
 */
@Service
@RequiredArgsConstructor
public class Tier6OracleServiceImpl implements Tier6OracleService {

  private static final Logger log = LoggerFactory.getLogger(Tier6OracleServiceImpl.class);
  private static final int CHUNK_SIZE = 500;

  private final OracleTier6Source oracleTier6Source;
  private final ProductVariantRepository variantRepository;
  private final VariantTierPriceRepository tierRepository;
  private final Tier6ImportService tier6ImportService;
  private final Tier6DiffCalculator calculator = new Tier6DiffCalculator();

  // Cố ý KHÔNG @Transactional: query Oracle (datasource khác, có thể vài phút) mà nằm trong
  // transaction MySQL sẽ giữ connection pool chờ suốt thời gian đó (§1.11 / §1.21 #9).
  @Override
  public Tier6DiffPreviewResponse preview(String shortcode, String tag, int cap) {
    List<OracleTier6Row> rows = oracleTier6Source.query(shortcode, tag);
    List<String> skus = new ArrayList<>(calculator.pricesBySku(rows).keySet());
    Tier6Diff diff = calculator.diff(rows, loadSnapshots(skus));
    log.info(
        "Xem trước giá tier 6 (shortcode={}, tag={}): đổi={} thêm={} giữ nguyên={} khôngKhớp={}",
        shortcode,
        tag,
        diff.changed(),
        diff.added(),
        diff.unchanged(),
        diff.skuNotFound());
    return Tier6DiffPreviewResponse.from(diff, cap);
  }

  @Override
  public Tier6ImportResultResponse apply(String shortcode, String tag) {
    List<OracleTier6Row> rows = oracleTier6Source.query(shortcode, tag);
    return tier6ImportService.applyPrices(
        calculator.pricesBySku(rows), rows.size(), calculator.countSkipped(rows));
  }

  /** Nạp variant + giá TIER_6/FACTORY hiện tại của danh sách SKU, gom theo SKU (theo lô). */
  private Map<String, List<VariantTier6Snapshot>> loadSnapshots(List<String> skus) {
    Map<String, List<VariantTier6Snapshot>> bySku = new HashMap<>();
    for (int from = 0; from < skus.size(); from += CHUNK_SIZE) {
      List<String> chunk = skus.subList(from, Math.min(from + CHUNK_SIZE, skus.size()));
      collectChunk(chunk, bySku);
    }
    return bySku;
  }

  private void collectChunk(List<String> skus, Map<String, List<VariantTier6Snapshot>> bySku) {
    List<ProductVariant> variants = variantRepository.findBySkuIn(skus);
    if (variants.isEmpty()) {
      return;
    }
    Map<String, BigDecimal> priceByVariant = currentTier6Prices(variants);
    for (ProductVariant variant : variants) {
      bySku.computeIfAbsent(variant.getSku(), key -> new ArrayList<>())
          .add(
              new VariantTier6Snapshot(
                  variant.getId(),
                  variant.getSku(),
                  variant.getLocationId(),
                  priceByVariant.get(variant.getId())));
    }
  }

  /** Giá TIER_6/FACTORY đang active theo variantId (1 query cho cả lô — tránh N+1, §1.11). */
  private Map<String, BigDecimal> currentTier6Prices(List<ProductVariant> variants) {
    List<String> variantIds = variants.stream().map(ProductVariant::getId).toList();
    Map<String, BigDecimal> priceByVariant = new HashMap<>();
    for (VariantTierPrice tier :
        tierRepository.findByVariantIdInAndPriceSource(variantIds, PriceSource.FACTORY)) {
      if (tier.getTierCode() == TierCode.TIER_6) {
        priceByVariant.put(tier.getVariantId(), tier.getPrice());
      }
    }
    return priceByVariant;
  }
}
