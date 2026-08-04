package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.costreport.CostReportImportService;
import com.leadsgen.accounting.pricing.PriceImportService;
import com.leadsgen.accounting.pricing.PricingFixtures;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.salereport.SaleReportRecordRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Benchmark thời gian thực (MySQL Testcontainers) cho các luồng import nặng: đối soát doanh thu
 * (~6000 dòng), import giá vốn (~6000 dòng), import bảng giá (~800 dòng). In số ms qua log. Cần
 * Docker. Không phải test khớp/sai — chỉ đo thời gian + đảm bảo có ghi dữ liệu.
 */
@org.junit.jupiter.api.Disabled(
    "Benchmark đo thời gian thủ công (cần Docker, ~1-2 phút/test). Xoá @Disabled để chạy tay khi đo.")
@Import(PerfTestcontainersConfiguration.class)
@SpringBootTest
class ReconcilePerfIT {

  private static final Logger log = LoggerFactory.getLogger(ReconcilePerfIT.class);

  private static final int VARIANTS = 800;
  private static final int RECON_ROWS = 6000;
  private static final int COST_ROWS = 6000;
  private static final int PRICE_ROWS = 800;
  private static final LocalDateTime PAY = LocalDateTime.of(2026, 6, 5, 0, 0, 0);
  // Cửa sổ giá xưởng phải mở TRƯỚC payment_date (resolveFactoryWindow: payment_date > apply_from).
  private static final LocalDateTime APPLY_FROM = LocalDateTime.of(2026, 1, 1, 0, 0);

  @Autowired private SaleReportRecordRepository recordRepository;
  @Autowired private ProductVariantRepository variantRepository;
  @Autowired private VariantTierPriceRepository tierRepository;
  @Autowired private VariantShippingPriceRepository shippingRepository;
  @Autowired private RevenueReconciliationService reconciliationService;
  @Autowired private OrderReconciliationResultRepository resultRepository;
  @Autowired private CostReportImportService costReportImportService;
  @Autowired private PriceImportService priceImportService;

  @Test
  void bench_reconcileAndPersist_6000rows() {
    seedCatalog();
    UUID jobId = UUID.randomUUID();
    List<SaleReportRecord> records = new ArrayList<>(RECON_ROWS);
    for (int i = 0; i < RECON_ROWS; i++) {
      records.add(saleRecord(jobId, i));
    }
    long seedStart = System.currentTimeMillis();
    recordRepository.saveAll(records);
    log.info(
        "BENCH seed: {} variants + {} sale rows in {} ms",
        VARIANTS,
        RECON_ROWS,
        System.currentTimeMillis() - seedStart);

    long t0 = System.currentTimeMillis();
    reconciliationService.reconcileAndPersist(jobId);
    long ms = System.currentTimeMillis() - t0;

    long persisted = resultRepository.count();
    log.info(
        "BENCH RESULT reconcileAndPersist: {} rows / {} variants -> {} ms ({} order snapshots)",
        RECON_ROWS,
        VARIANTS,
        ms,
        persisted);
    logFingerprint(jobId);
    assertThat(persisted).isGreaterThan(0);
  }

  /** "Vân tay" kết quả để so bản CŨ vs MỚI: nếu trùng khít = tối ưu KHÔNG đổi hành vi. */
  private void logFingerprint(UUID jobId) {
    List<OrderReconciliationResult> saved = resultRepository.findByJobId(jobId);
    java.util.Map<String, Long> byStatus =
        saved.stream()
            .collect(
                java.util.stream.Collectors.groupingBy(
                    OrderReconciliationResult::getStatus, java.util.stream.Collectors.counting()));
    BigDecimal sumSelf =
        saved.stream().map(r -> nz(r.getSelfTotal())).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal sumTax =
        saved.stream().map(r -> nz(r.getTaxSelf())).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal sumDiff =
        saved.stream().map(r -> nz(r.getDiff())).reduce(BigDecimal.ZERO, BigDecimal::add);
    log.info(
        "BENCH FINGERPRINT: n={} byStatus={} sumSelfTotal={} sumTax={} sumDiff={}",
        saved.size(),
        byStatus,
        sumSelf,
        sumTax,
        sumDiff);
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  @Test
  void bench_costReportImport_6000rows() {
    UUID jobId = UUID.randomUUID();
    byte[] csv = costCsv(COST_ROWS).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    long t0 = System.currentTimeMillis();
    var summary = costReportImportService.importCostReport(csv, "bench-cost.csv", jobId);
    long ms = System.currentTimeMillis() - t0;
    log.info(
        "BENCH RESULT costReportImport: {} rows -> {} ms (imported {})",
        COST_ROWS,
        ms,
        summary.rowsImported());
    assertThat(summary.rowsImported()).isGreaterThan(0);
  }

  @Test
  void bench_priceSheetImport_800rows() {
    List<String[]> rows = new ArrayList<>(PRICE_ROWS);
    for (int i = 0; i < PRICE_ROWS; i++) {
      rows.add(PricingFixtures.standardRow("BENCHSC" + i, "M", "Black"));
    }
    byte[] csv = PricingFixtures.standardCsv(rows).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    long t0 = System.currentTimeMillis();
    var summary =
        priceImportService.importPriceSheet(
            new ByteArrayInputStream(csv),
            "bench-price.csv",
            PriceSource.FACTORY,
            UUID.randomUUID(),
            null);
    long ms = System.currentTimeMillis() - t0;
    log.info(
        "BENCH RESULT priceSheetImport: {} rows -> {} ms (rowsTotal {}, variantsPriced {})",
        PRICE_ROWS,
        ms,
        summary.rowsTotal(),
        summary.variantsPriced());
    assertThat(summary.rowsTotal()).isGreaterThan(0);
  }

  // ----- seeding -----

  private void seedCatalog() {
    List<ProductVariant> variants = new ArrayList<>(VARIANTS);
    List<VariantTierPrice> tiers = new ArrayList<>(VARIANTS);
    List<VariantShippingPrice> ships = new ArrayList<>(VARIANTS);
    for (int i = 0; i < VARIANTS; i++) {
      String vid = "pv" + i;
      variants.add(
          ProductVariant.builder()
              .id(vid)
              .productShortcode("SC" + (i % 50))
              .locationId("L1")
              .sku("BSKU" + i)
              .sizeName("M")
              .colorName("Black")
              .active(true)
              .build());
      tiers.add(
          VariantTierPrice.builder()
              .variantId(vid)
              .tierCode(TierCode.STARTER)
              .priceSource(PriceSource.FACTORY)
              .price(new BigDecimal("5.00"))
              .applyFrom(APPLY_FROM)
              .active(true)
              .build());
      ships.add(
          VariantShippingPrice.builder()
              .variantId(vid)
              .method(ShippingMethod.STANDARD)
              .zone("US")
              .priceSource(PriceSource.FACTORY)
              .firstAmount(new BigDecimal("4.99"))
              .addingAmount(new BigDecimal("1.50"))
              .applyFrom(APPLY_FROM)
              .active(true)
              .build());
    }
    variantRepository.saveAll(variants);
    tierRepository.saveAll(tiers);
    shippingRepository.saveAll(ships);
  }

  private SaleReportRecord saleRecord(UUID jobId, int i) {
    return SaleReportRecord.builder()
        .importJobId(jobId)
        .orderId("ORD" + i)
        .packageId("P")
        .shippingSeq("1")
        .sku("BSKU" + (i % VARIANTS))
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G" + i)
        .country("United States")
        .sellerId("S" + (i % 20))
        .paymentDate(PAY)
        .sellerPaid(new BigDecimal("9.99"))
        .build();
  }

  private static String costCsv(int rows) {
    StringBuilder sb = new StringBuilder();
    sb.append("S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE,PAYMENT_DATE\n");
    for (int i = 0; i < rows; i++) {
      sb.append("ORD")
          .append(i)
          .append(",PK")
          .append(i)
          .append(",BSKU")
          .append(i)
          .append(",SUP")
          .append(i)
          .append(",5.00,4.35,23-06-2026 00:00:10\n");
    }
    return sb.toString();
  }
}
