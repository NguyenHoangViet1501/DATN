package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.TestcontainersConfiguration;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.product.ProductRepository;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Import fixture inline vào MySQL Testcontainers (Flyway đã seed locations/products/variants
 * V5–V7). Dùng shortcode có thật trong seed: USG5000 (ở TSC) + USMG5000UL (ở TSC TTS) + 1 shortcode
 * chưa có (orphan). Cần Docker chạy.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PriceImportIT {

  /**
   * Tag Matterhorn ứng 2 location (V5__seed_locations.sql): TSC (hàng thường) + TSC TTS (hàng UL).
   */
  private static final String TSC = "feeiFVNPgjmnzB8I";

  private static final String TSC_TTS = "hzxCJqcVBUcMwUSf";
  private static final String FILENAME = "Giá bán Matterhorn - TSC.csv";
  private static final String NEW_SHORTCODE = "ITNEWX1";

  @Autowired private PriceImportService priceImportService;
  @Autowired private VariantPriceSheetRepository sheetRepository;
  @Autowired private VariantTierPriceRepository tierRepository;
  @Autowired private VariantSideFeeRepository sideFeeRepository;
  @Autowired private VariantShippingPriceRepository shippingRepository;
  @Autowired private ProductRepository productRepository;

  private ImportSummaryResponse importFixture() {
    String csv =
        PricingFixtures.standardCsv(
            List.of(
                PricingFixtures.standardRow("USG5000", "L", "All color"), // → TSC
                PricingFixtures.standardRow("USMG5000UL", "L", "All color"), // → TSC TTS
                PricingFixtures.standardRow(NEW_SHORTCODE, "One Size", "Black"))); // → orphan
    ImportWindow window =
        ImportWindow.of(java.time.LocalDateTime.of(2026, 6, 1, 0, 0), null); // window mở từ 1/6
    try (InputStream in = new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8))) {
      return priceImportService.importPriceSheet(
          in, FILENAME, PriceSource.FACTORY, java.util.UUID.randomUUID(), window);
    } catch (java.io.IOException e) {
      throw new IllegalStateException(e);
    }
  }

  @Test
  void import_writesPricesCreatesOrphanAndIsIdempotent() {
    ImportSummaryResponse first = importFixture();

    assertThat(first.variantsPriced()).isGreaterThan(0);
    assertThat(sheetRepository.count()).isGreaterThan(0);
    assertThat(tierRepository.count()).isGreaterThan(0);
    assertThat(sideFeeRepository.count()).isGreaterThan(0);
    assertThat(shippingRepository.count()).isGreaterThan(0);
    // Shortcode chưa có → tạo product orphan
    assertThat(productRepository.findByShortcode(NEW_SHORTCODE)).isNotEmpty();

    long sheets = sheetRepository.count();
    long tiers = tierRepository.count();

    // Import lại → upsert, KHÔNG nhân đôi
    importFixture();
    assertThat(sheetRepository.count()).isEqualTo(sheets);
    assertThat(tierRepository.count()).isEqualTo(tiers);
  }

  @Test
  void import_coversBothLocationsOfTag() {
    importFixture();
    // 1 file phủ CẢ tag Matterhorn: USG5000 → TSC, USMG5000UL → TSC TTS.
    assertThat(sheetRepository.findAll())
        .isNotEmpty()
        .allMatch(
            s ->
                TSC.equals(s.getLocationId())
                    || TSC_TTS.equals(s.getLocationId())
                    || s.getProductShortcode().equals(NEW_SHORTCODE));
    assertThat(sheetRepository.findAll()).anyMatch(s -> TSC.equals(s.getLocationId()));
    assertThat(sheetRepository.findAll()).anyMatch(s -> TSC_TTS.equals(s.getLocationId()));
  }
}
