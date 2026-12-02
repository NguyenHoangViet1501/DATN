package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.dto.LineCorrection;
import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.LineReconResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconResponse;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.reconciliation.exception.ReconciliationException;
import com.leadsgen.accounting.salereport.SaleReportRecordRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import com.leadsgen.accounting.salereport.parse.PaymentHistoryParser;
import com.leadsgen.accounting.seller.SellerTierHistoryRepository;
import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import com.leadsgen.accounting.tax.eu.EuTaxRateRepository;
import com.leadsgen.accounting.tax.eu.domain.EuTaxRate;
import com.leadsgen.accounting.tax.importtax.VariantImportTaxRepository;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import com.leadsgen.accounting.tax.vat.VatExemptSellerRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RevenueReconciliationServiceImplTest {

  private static final UUID JOB = UUID.randomUUID();

  @Mock private SaleReportRecordRepository recordRepository;
  @Mock private ProductVariantRepository variantRepository;
  @Mock private VariantTierPriceRepository tierRepository;
  @Mock private VariantSideFeeRepository sideFeeRepository;
  @Mock private VariantAddonFeeRepository addonRepository;
  @Mock private VariantShippingPriceRepository shippingRepository;
  @Mock private SellerTierHistoryRepository tierHistoryRepository;
  @Mock private ShippingZoneResolver zoneResolver;
  @Mock private OrderReconciliationResultRepository resultRepository;
  @Mock private OrderReconciliationLineResultRepository lineResultRepository;
  @Mock private PaymentHistoryParser paymentHistoryParser;
  @Mock private EuTaxRateRepository euTaxRateRepository;
  @Mock private CountryCodeResolver countryCodeResolver;
  @Mock private ProductRepository productRepository;
  @Mock private VariantPriceSheetRepository priceSheetRepository;
  @Mock private SellerSummaryNoteRepository sellerNoteRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private VatExemptSellerRepository vatExemptSellerRepository;
  @Mock private VariantImportTaxRepository variantImportTaxRepository;
  @Mock private RemadePackageRepository remadePackageRepository;
  @Mock private ReconciliationCorrectionParser correctionParser;
  @InjectMocks private RevenueReconciliationServiceImpl service;

  @org.junit.jupiter.api.BeforeEach
  void setUp() {
    when(vatExemptSellerRepository.findByState(any())).thenReturn(List.of());
    when(locationRepository.findAll()).thenReturn(List.of());
    when(variantImportTaxRepository.findByCalcTypeAndDeletedFalse(any())).thenReturn(List.of());
    when(remadePackageRepository.findByJobId(any())).thenReturn(List.of());
  }

  private SaleReportRecord line(String orderId, String sku, String sellerPaid) {
    return SaleReportRecord.builder()
        .orderId(orderId)
        .packageId("P1")
        .shippingSeq("1")
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-" + orderId)
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  /**
   * 1 dòng order-with-label trong shipping group {@code grp} (package/seq riêng để là dòng khác).
   */
  private SaleReportRecord labelLine(String grp, String seq, String sku, String sellerPaid) {
    return SaleReportRecord.builder()
        .id((long) (grp + seq + sku).hashCode()) // id riêng: record dùng equals theo id
        .orderId("O1")
        .packageId(grp) // package = group để mỗi group là 1 shipment riêng
        .shippingSeq(seq)
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false,\"ORDER_WITH_LABEL\":true}")
        .shippingMethod("standard")
        .shippingGroup(grp)
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  private static ProductVariant labelVariant(String id, String sku, String shortcode) {
    return ProductVariant.builder()
        .id(id)
        .sku(sku)
        .productShortcode(shortcode)
        .locationId("L1")
        .build();
  }

  private static VariantTierPrice starter(String variantId, String price) {
    return VariantTierPrice.builder()
        .variantId(variantId)
        .tierCode(TierCode.STARTER)
        .price(new BigDecimal(price))
        .build();
  }

  private SaleReportRecord scanLine(String seq, String sku, String sellerPaid) {
    return SaleReportRecord.builder()
        .id((long) (seq + sku).hashCode())
        .orderId("O1")
        .packageId("PK") // cùng package + group → cùng 1 shipment
        .shippingSeq(seq)
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":true}")
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  private static VariantAddonFee proactiveFee(String variantId) {
    return VariantAddonFee.builder()
        .variantId(variantId)
        .addonType(AddonType.PROACTIVE_TRACKING)
        .priceSource(PriceSource.FACTORY)
        .firstAmount(new BigDecimal("0.50"))
        .build();
  }

  private static VariantAddonFee labelFee(String variantId) {
    return VariantAddonFee.builder()
        .variantId(variantId)
        .addonType(AddonType.ORDER_WITH_LABEL)
        .priceSource(PriceSource.FACTORY)
        .firstAmount(new BigDecimal("0.50"))
        .addingAmount(new BigDecimal("0.00"))
        .build();
  }

  private static VariantSideFee sideFee(String variantId, String feeType, String amount) {
    return VariantSideFee.builder()
        .variantId(variantId)
        .feeType(feeType)
        .priceSource(PriceSource.FACTORY)
        .amount(new BigDecimal(amount))
        .build();
  }

  private void stubPage(List<String> orderIds, List<SaleReportRecord> records) {
    Page<String> page = new PageImpl<>(orderIds, PageRequest.of(0, 20), orderIds.size());
    when(recordRepository.findDistinctOrderIdsByImportJobId(
            any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(page);
    when(recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(records);
    when(recordRepository.revenueByDay(any())).thenReturn(List.of());
    when(tierHistoryRepository.findBySellerIdIn(any())).thenReturn(List.of());
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any())).thenReturn(List.of());
    when(sideFeeRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(addonRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(productRepository.findByShortcodeIn(any())).thenReturn(List.of());
  }

  @Test
  void reconcileAndPersist_loadsPriceCatalogOnceAcrossChunks() {
    // >PERSIST_CHUNK (200) đơn → nhiều chunk GHI, nhưng bảng giá chỉ nạp 1 LẦN (không lặp
    // loadPrices
    // mỗi chunk như trước). Chỉ kiểm số lần gọi query, không phụ thuộc kết quả định giá.
    List<SaleReportRecord> records = new ArrayList<>();
    for (int i = 0; i < 201; i++) {
      records.add(line("O" + i, "S1", "1.00"));
    }
    when(recordRepository.findByImportJobIdOrderByOrderIdAscPackageIdAscShippingSeqAsc(JOB))
        .thenReturn(records);
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(euTaxRateRepository.findAll()).thenReturn(List.of());
    when(tierHistoryRepository.findBySellerIdIn(any())).thenReturn(List.of());
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any())).thenReturn(List.of());

    service.reconcileAndPersist(JOB);

    // Catalog (variant + thuế suất) nạp đúng 1 lần dù có 2 chunk ghi (201 đơn / 200).
    verify(variantRepository, times(1)).findBySkuIn(any());
    verify(recordRepository, times(1))
        .findByImportJobIdOrderByOrderIdAscPackageIdAscShippingSeqAsc(JOB);
    // Phần GHI vẫn chia chunk: 2 lần saveAll snapshot order (200 + 1).
    verify(resultRepository, times(2)).saveAll(any());
  }

  @Test
  void matched_whenSelfTotalEqualsSellerPaid() {
    // base STARTER 5.00 + ship (first 4.99, adding 1.5; 1 unit → 1.5 + (4.99-1.5) = 4.99) = 9.99
    stubPage(List.of("O1"), List.of(line("O1", "S1", "9.99")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .firstAmount(new BigDecimal("4.99"))
                    .addingAmount(new BigDecimal("1.50"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    ReconciliationResponse res = service.reconcile(JOB, 0, 20);

    OrderReconResponse o = res.orders().items().get(0);
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.selfTotal()).isEqualByComparingTo("9.99");
    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.shipSelf()).isEqualByComparingTo("4.99");
    assertThat(o.sellerPaidSystem()).isEqualByComparingTo("9.99");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
  }

  /** Stub variant US STARTER: base + ship (first/adding) cho các test đối soát component-wise. */
  private void stubStarterUsVariant(String base, String shipFirst, String shipAdding) {
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("v1", base)));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .firstAmount(new BigDecimal(shipFirst))
                    .addingAmount(new BigDecimal(shipAdding))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  @Test
  void componentBase_mặtOtherĂnPhíSleeve_khôngGộpVàoFrontBack() {
    // {front:1,back:1,other:2}; FRONT_BACK=3.75, SLEEVE=3.50. Mặt front đầu đã gồm trong tier →
    // front/back: 3.75×1; other (in tay áo): 3.50×2 = 7 → printFee 10.75. base = 5.00 + 10.75 =
    // 15.75. (Trước đây gộp other vào FRONT_BACK: 3.75×3 = 11.25 → base 16.25, lệch 0.50.)
    SaleReportRecord r = line("O1", "S1", "0.00");
    r.setSide("{\"front\":1,\"back\":1,\"other\":2}");
    stubPage(List.of("O1"), List.of(r));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("v1", "5.00")));
    when(sideFeeRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(sideFee("v1", "FRONT_BACK", "3.75"), sideFee("v1", "SLEEVE", "3.50")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("15.75");
    // Line tách phần phí in (10.75) khỏi tổng base (15.75) → base thuần = 5.00 (FE tự trừ).
    assertThat(o.lines().get(0).printSelf()).isEqualByComparingTo("10.75");
    assertThat(o.lines().get(0).baseLine()).isEqualByComparingTo("15.75");
  }

  @Test
  void componentBase_otherNhưngVariantThiếuSleeve_fallbackFrontBack() {
    // Variant chỉ khai FRONT_BACK (không có SLEEVE). {front:1,other:1} → front free, other fallback
    // ăn FRONT_BACK 3.75 → printFee 3.75 → base 8.75 (không bỏ sót phí).
    SaleReportRecord r = line("O1", "S1", "0.00");
    r.setSide("{\"front\":1,\"back\":0,\"other\":1}");
    stubPage(List.of("O1"), List.of(r));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("v1", "5.00")));
    when(sideFeeRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(sideFee("v1", "FRONT_BACK", "3.75")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("8.75");
  }

  @Test
  void componentsMatch_totalOffByOneCent_mismatch() {
    // base 5.00 + ship 4.99 khớp report (base_diff=ship_diff=0); SELLER_PAID nguồn = 10.00 lệch
    // 0.01
    // do nguồn CẮT CỤT tổng (vd thực tế A42677/A5237: tax round nửa-lên còn SELLER_PAID truncate).
    // Dung sai = 0 → report lệch 1 cent với số mình tính vẫn là LỆCH.
    SaleReportRecord r = line("O1", "S1", "10.00");
    r.setSystemBaseCost(new BigDecimal("5.00"));
    r.setSystemShippingFee(new BigDecimal("4.99"));
    stubPage(List.of("O1"), List.of(r));
    stubStarterUsVariant("5.00", "4.99", "1.50");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSystem()).isEqualByComparingTo("5.00");
    assertThat(o.shipSystem()).isEqualByComparingTo("4.99");
    assertThat(o.diff()).isEqualByComparingTo("-0.01");
    assertThat(o.status()).isEqualTo("MISMATCH");
  }

  @Test
  void componentsOffsetButTotalMatches_mismatch() {
    // base self 5.00 vs report 6.00 (−1.00) và ship self 4.99 vs report 3.99 (+1.00) triệt tiêu
    // nhau
    // ở tổng (diff=0) — TRƯỚC đây bị tính KHỚP. Nay so RIÊNG từng phần → MISMATCH.
    SaleReportRecord r = line("O1", "S1", "9.99");
    r.setSystemBaseCost(new BigDecimal("6.00"));
    r.setSystemShippingFee(new BigDecimal("3.99"));
    stubPage(List.of("O1"), List.of(r));
    stubStarterUsVariant("5.00", "4.99", "1.50");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.diff()).isEqualByComparingTo("0.00");
    assertThat(o.status()).isEqualTo("MISMATCH");
  }

  @Test
  void componentBase_qtyGreaterThanOne_systemBaseMultipliedByQty_matched() {
    // qty=2: base_self = 5.00×2 = 10.00; report BUYER_COST = 5.00 (PER-UNIT) phải ×2 = 10.00 mới
    // khớp. Nếu KHÔNG ×qty thì base_system=5.00 → lệch sai. ship 4.99 + 1.50×1 = 6.49; tổng 16.49.
    SaleReportRecord r = line("O1", "S1", "16.49");
    r.setQty(2);
    r.setSystemBaseCost(new BigDecimal("5.00")); // per-unit
    r.setSystemShippingFee(new BigDecimal("6.49"));
    stubPage(List.of("O1"), List.of(r));
    stubStarterUsVariant("5.00", "4.99", "1.50");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("10.00");
    assertThat(o.baseSystem()).isEqualByComparingTo("10.00"); // 5.00 × qty(2)
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  private static EuTaxRate euRate(String code, String rate) {
    return EuTaxRate.builder().code(code).rate(new BigDecimal(rate)).build();
  }

  /** Order EU/IOSS dropship: stub thuế suất + chuẩn hoá country → ISO-2. */
  private void stubEuTax() {
    when(euTaxRateRepository.findAll())
        .thenReturn(
            List.of(euRate("DE", "0.1900"), euRate("FR", "0.2000"), euRate("GB", "0.2000")));
    when(countryCodeResolver.toIso2("Germany")).thenReturn("DE");
    when(countryCodeResolver.toIso2("France")).thenReturn("FR");
    when(countryCodeResolver.toIso2("United Kingdom")).thenReturn("GB");
  }

  /** {@code reportTax} = cột TAX của report (null = report không có tax → KHÔNG tự tính). */
  private SaleReportRecord euLine(
      String orderId, String country, String sellerPaid, String reportTax) {
    return SaleReportRecord.builder()
        .orderId(orderId)
        .packageId("P1")
        .shippingSeq("1")
        .sku("EUG64000-Black-XL")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-" + orderId)
        .country(country)
        .sellerId("A20905")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .systemTax(reportTax == null ? null : new BigDecimal(reportTax))
        .build();
  }

  /** base 5.50 + ship 5.75 + tax 0.19×11.25=2.1375→2.14 = 13.39 = seller_paid → MATCHED. */
  private void stubEuVariant(String shipFirst) {
    ProductVariant v =
        ProductVariant.builder().id("vEU").sku("EUG64000-Black-XL").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("vEU", "5.50")));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("vEU")
                    .method(ShippingMethod.STANDARD)
                    .zone("WW")
                    .firstAmount(new BigDecimal(shipFirst))
                    .addingAmount(new BigDecimal("0.00"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("WW");
  }

  @Test
  void euIossDropship_taxAddedToSelfTotal_matchesReport_germany() {
    // A20905-CT-5706535 (DE 19%): base 5.50 + ship 5.75 + tax 2.14 = 13.39 = seller_paid → MATCHED.
    stubPage(List.of("O-DE"), List.of(euLine("O-DE", "Germany", "13.39", "2.14")));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.50");
    assertThat(o.shipSelf()).isEqualByComparingTo("5.75");
    assertThat(o.taxSelf()).isEqualByComparingTo("2.14");
    assertThat(o.selfTotal()).isEqualByComparingTo("13.39");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
    assertThat(o.status()).isEqualTo("MATCHED");
    // Per-line: tax dòng + lineTotal đã gồm tax (để FE cột "Tax (tính)"/"Tổng (tính)" khớp report).
    assertThat(o.lines().get(0).taxSelf()).isEqualByComparingTo("2.14");
    assertThat(o.lines().get(0).lineTotal()).isEqualByComparingTo("13.39");
  }

  @Test
  void euIossDropship_taxAddedToSelfTotal_matchesReport_france() {
    // A20905-CT-5706528 (FR 20%): base 5.50 + ship 5.49 + tax 0.20×10.99=2.198→2.20 = 13.19 →
    // MATCHED.
    stubPage(List.of("O-FR"), List.of(euLine("O-FR", "France", "13.19", "2.20")));
    stubEuVariant("5.49");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("5.49");
    assertThat(o.taxSelf()).isEqualByComparingTo("2.20");
    assertThat(o.selfTotal()).isEqualByComparingTo("13.19");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void euOrder_reportHasNoTax_taxSelfZero() {
    // Đơn EU nhưng report KHÔNG có tax (TAX rỗng) → KHÔNG tự thêm tax (rule tạm). base 5.50 + ship
    // 5.75 = 11.25 = seller_paid → MATCHED, taxSelf 0.
    stubPage(List.of("O-DE0"), List.of(euLine("O-DE0", "Germany", "11.25", null)));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
    assertThat(o.selfTotal()).isEqualByComparingTo("11.25");
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.lines().get(0).taxSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void usOrder_noTaxRate_taxSelfZero() {
    // Đơn US: country không map thuế suất EU → tax 0, đối soát base+ship như cũ (không đổi luồng
    // US).
    stubPage(List.of("O1"), List.of(line("O1", "S1", "9.99")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("v1", "5.00")));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .firstAmount(new BigDecimal("4.99"))
                    .addingAmount(new BigDecimal("1.50"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
    assertThat(o.selfTotal()).isEqualByComparingTo("9.99");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void mismatch_whenSelfTotalDiffersFromSellerPaid() {
    stubPage(List.of("O1"), List.of(line("O1", "S1", "20.00")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISMATCH");
    assertThat(o.selfTotal()).isEqualByComparingTo("5.00"); // ship 0 (no price)
    assertThat(o.diff()).isEqualByComparingTo("-15.00");
  }

  @Test
  void missingPrice_whenVariantNotFound() {
    stubPage(List.of("O1"), List.of(line("O1", "UNKNOWN", "10.00")));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISSING_PRICE");
    assertThat(o.selfTotal()).isNull();
    assertThat(o.sellerPaidSystem()).isEqualByComparingTo("10.00");
    assertThat(o.lines().get(0).priced()).isFalse();
  }

  /**
   * Record với state(report)="not processed" + buyer_paid=0 (giá trị mặc định cho field còn lại).
   */
  private SaleReportRecord notProcessedLine(String sellerPaid, String state, String buyerPaid) {
    return SaleReportRecord.builder()
        .orderId("O1")
        .packageId("P1")
        .shippingSeq("1")
        .sku("UNKNOWN")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .status(state)
        .buyerPaid(buyerPaid == null ? null : new BigDecimal(buyerPaid))
        .build();
  }

  /**
   * Đơn "not processed" của seller bậc 6 vẫn đi NHÁNH TIER 6 THƯỜNG (không dùng lối tắt self =
   * seller_paid) và mang CẢ HAI nhãn. Trước đây điều kiện là "variant có giá trong bảng bậc 6"; nay
   * bậc 6 = tier0 + phụ phí nên áp cho mọi đơn tier 6 tính được giá — chốt lại bằng test để lần sau
   * không ai vô tình đẩy đơn tier 6 về lối tắt.
   */
  @Test
  void notProcessed_sellerBậc6_điNhánhTier6VàGiữCảHaiNhãn() {
    stubPage(List.of("O1"), List.of(notProcessedLine("13.50", "not processed", "0")));
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.seller.domain.SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder().id("v1").sku("UNKNOWN").productShortcode("X").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.selfTotal()).isEqualByComparingTo("10.00"); // số TỰ TÍNH theo tier0, không mượn
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-3.50");
    assertThat(o.note()).isEqualTo("state: not processed | cashback tier 6");
  }

  @Test
  void sellerPaidOnly_flaggedWhenStateNotProcessedAndBuyerPaidZero() {
    // state="Not Processed" (chuẩn hoá hoa/thường) + buyer_paid=0 → cờ sellerPaidOnly + ghi chú mặc
    // định.
    stubPage(List.of("O1"), List.of(notProcessedLine("10.00", "Not Processed", "0")));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.note()).isEqualTo("state: not processed");
    // SKU "UNKNOWN" không có variant → KHÔNG định giá được. Trước đây đơn not-processed vẫn báo
    // MATCHED với self = seller_paid (số của REPORT) — che mất việc mình chưa hề tính được đồng
    // nào.
    assertThat(o.status()).isEqualTo("MISSING_PRICE");
    assertThat(o.selfTotal()).isNull();
    assertThat(o.buyerPaidSelf()).isNull();
  }

  @Test
  void sellerPaidOnly_flaggedWhenStateMisspelledNotProccesed() {
    // Dữ liệu report THỰC TẾ viết sai chính tả "not proccesed" — vẫn phải nhận diện.
    stubPage(List.of("O1"), List.of(notProcessedLine("10.00", "not proccesed", "0")));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.note()).isEqualTo("state: not processed");
    assertThat(o.status()).isEqualTo("MISSING_PRICE");
    assertThat(o.selfTotal()).isNull();
    assertThat(o.buyerPaidSelf()).isNull();
  }

  @Test
  void sellerPaidOnly_moneyColumnsAreSelfComputed_notCopiedFromSellerPaid() {
    // Đơn not-processed CÓ giá: base 5.50 + ship 5.75 + tax EU 2.14 = 13.39. seller_paid của report
    // cố ý để 20.00 (khác hẳn) → chứng minh cột tiền là SỐ TỰ TÍNH, không phải bê từ seller_paid.
    // Trước đây nhánh not-processed gán self_total = seller_paid (20.00) và ép tax_self = 0.00, làm
    // "Tổng Buyer Paid (tính)" luôn trùng cột report → phép so 3 cột mất 1 chân.
    SaleReportRecord line =
        SaleReportRecord.builder()
            .orderId("O-NP")
            .packageId("P1")
            .shippingSeq("1")
            .sku("EUG64000-Black-XL")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G-O-NP")
            .country("Germany")
            .sellerId("A20905")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("20.00"))
            .systemTax(new BigDecimal("2.14"))
            .status("not proccesed")
            .buyerPaid(BigDecimal.ZERO)
            .build();
    stubPage(List.of("O-NP"), List.of(line));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.note()).isEqualTo("state: not processed");
    assertThat(o.baseSelf()).isEqualByComparingTo("5.50");
    assertThat(o.shipSelf()).isEqualByComparingTo("5.75");
    assertThat(o.taxSelf()).isEqualByComparingTo("2.14"); // KHÔNG còn bị ép về 0
    assertThat(o.selfTotal()).isEqualByComparingTo("13.39"); // KHÔNG còn = seller_paid 20.00
    assertThat(o.buyerPaidSelf()).isEqualByComparingTo("13.39");
  }

  @Test
  void sellerPaidOnly_notFlaggedWhenBuyerPaidNonZero() {
    stubPage(List.of("O1"), List.of(notProcessedLine("10.00", "not processed", "5.00")));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isFalse();
    assertThat(o.note()).isNull();
  }

  @Test
  void countryZoneKhongCoGia_fallbackWw() {
    // Zone nhóm country (C_GB) khai báo ở tag nhưng variant CHỈ có giá WW → ship phải fallback WW
    // (10.99), không bỏ qua dòng. base 5.00 + ship 10.99 = 15.99 = seller paid → MATCHED.
    stubPage(List.of("O1"), List.of(line("O1", "S1", "15.99")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("WW")
                    .firstAmount(new BigDecimal("10.99"))
                    .addingAmount(new BigDecimal("5.99"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("C_GB");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("10.99");
    assertThat(o.selfTotal()).isEqualByComparingTo("15.99");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void promoVariant_zoneWwChiCoFactory_vanLayDuocWw() {
    // Variant KM (có tier PROMOTION) giao quốc tế: promo chỉ định nghĩa ship US, còn WW chỉ có ở
    // FACTORY. Ship phải lấy WW factory (10.99) qua overlay + fallback WW, không bị lọc mất → ship
    // 0.
    // base promo STARTER 5.00 + ship 10.99 = 15.99 = seller paid → MATCHED.
    stubPage(List.of("O1"), List.of(line("O1", "S1", "15.99")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .price(new BigDecimal("8.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .priceSource(PriceSource.PROMOTION)
                    .firstAmount(new BigDecimal("3.99"))
                    .addingAmount(new BigDecimal("1.50"))
                    .build(),
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("WW")
                    .priceSource(PriceSource.FACTORY)
                    .firstAmount(new BigDecimal("10.99"))
                    .addingAmount(new BigDecimal("5.99"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("C_GB");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.shipSelf()).isEqualByComparingTo("10.99");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void promotionOverridesFactory_whenVariantHasPromoPrice() {
    // v1 có CẢ giá xưởng (STARTER 5.00) lẫn khuyến mãi (STARTER 7.50) → KM phải đè (base = 7.50).
    stubPage(List.of("O1"), List.of(line("O1", "S1", "7.50")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .price(new BigDecimal("5.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .price(new BigDecimal("7.50"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("7.50");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void priority_promotionOverFactoryOverMerged_whenVariantHasAllThree() {
    // Ưu tiên (tạm) PROMOTION > FACTORY > MERGED: v1 có FACTORY 8.00, PROMOTION 7.50, MERGED 5.00
    // → KM thắng (base = 7.50), KHÔNG lấy MERGED dù MERGED rẻ hơn.
    stubPage(List.of("O1"), List.of(line("O1", "S1", "7.50")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .price(new BigDecimal("8.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .price(new BigDecimal("7.50"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.MERGED)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("7.50");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void mergedExcludedFromReconciliation_variantWithOnlyMergedIsMissingPrice() {
    // MERGED bị BỎ khỏi đối soát: SKU chỉ có giá MERGED (không factory/KM) → KHÔNG có giá tier dùng
    // được → MISSING_PRICE (lộ ra để rà base thiếu trên factory).
    stubPage(List.of("O1"), List.of(line("O1", "S1", "5.00")));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.MERGED)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISSING_PRICE");
    assertThat(o.baseSelf()).isNull();
  }

  @Test
  void base_uuTienBurgerSku_khongLayFfSku() {
    // Burger SKU (USPLG, US) và FF SKU (EUG, EU) là 2 variant giá KHÁC nhau → base phải theo BURGER
    // SKU (5.50) như report, KHÔNG lấy FF SKU (7.00).
    SaleReportRecord rec =
        SaleReportRecord.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("USPLG5000-Black-M")
            .ffSku("EUG5000-Black-M")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G1")
            .country("United States")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("5.50"))
            .build();
    stubPage(List.of("O1"), List.of(rec));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("vUS")
                    .sku("USPLG5000-Black-M")
                    .productShortcode("X")
                    .build(),
                ProductVariant.builder()
                    .id("vEU")
                    .sku("EUG5000-Black-M")
                    .productShortcode("X")
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("vUS")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("5.50"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("vEU")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("7.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.50");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void scanLabel_khongCongVaoTong_scanSelfVanTinhQuaOverlay() {
    // Variant KM (promo tier) có PROACTIVE chỉ ở FACTORY → overlay vẫn lấy scan 0.5. selfTotal =
    // base + ship (KHÔNG gồm scan) = seller_paid → MATCHED; scanSelf hiển thị 0.5.
    SaleReportRecord rec =
        SaleReportRecord.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":true}")
            .shippingMethod("standard")
            .shippingGroup("G1")
            .country("United States")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("5.00"))
            .build();
    stubPage(List.of("O1"), List.of(rec));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .price(new BigDecimal("6.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantAddonFee.builder()
                    .variantId("v1")
                    .addonType(AddonType.PROACTIVE_TRACKING)
                    .priceSource(PriceSource.FACTORY)
                    .firstAmount(new BigDecimal("0.50"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00"); // promo
    assertThat(o.scanSelf()).isEqualByComparingTo("0.50"); // resolved qua overlay (factory)
    assertThat(o.selfTotal()).isEqualByComparingTo("5.00"); // KHÔNG cộng scan
    assertThat(o.status()).isEqualTo("MATCHED"); // = seller_paid 5.00
    assertThat(o.lines().get(0).scanFee()).isEqualByComparingTo("0.50");
    assertThat(o.lines().get(0).lineTotal()).isEqualByComparingTo("5.00"); // base+ship, KHÔNG scan
  }

  @Test
  void scanLabel_cungShippingGroup_thuMotLan() {
    // 3 item cùng shipping group (kể cả product khác nhau), đều ProActive → scan thu 1 LẦN = 0.5,
    // KHÔNG phải 3×0.5 = 1.5 (giống order-with-label, gom theo shipment).
    stubPage(
        List.of("O1"),
        List.of(
            scanLine("1", "S1A", "5.00"),
            scanLine("2", "S1B", "5.00"),
            scanLine("3", "S2A", "5.00")));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                labelVariant("vA", "S1A", "PROD1"),
                labelVariant("vB", "S1B", "PROD1"),
                labelVariant("vC", "S2A", "PROD2")));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(starter("vA", "5.00"), starter("vB", "5.00"), starter("vC", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(proactiveFee("vA"), proactiveFee("vB"), proactiveFee("vC")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.scanSelf()).isEqualByComparingTo("0.50"); // 1 shipment → 1 scan
    assertThat(o.buyerPaidSelf()).isEqualByComparingTo("15.50"); // base 15 + ship 0 + scan 0.5
  }

  /** 1 dòng có dịch vụ cộng thêm đọc từ S_ADDITIONAL_SERVICE (addons JSON có key = true). */
  private SaleReportRecord serviceLine(String seq, String sku, String sellerPaid, String addons) {
    return SaleReportRecord.builder()
        .id((long) ("svc" + seq + sku).hashCode())
        .orderId("O1")
        .packageId("PK") // cùng package + group → cùng 1 shipment
        .shippingSeq(seq)
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons(addons)
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  private static VariantAddonFee packFee(String variantId, String addonType, String amount) {
    return VariantAddonFee.builder()
        .variantId(variantId)
        .addonType(addonType)
        .priceSource(PriceSource.FACTORY)
        .firstAmount(new BigDecimal(amount))
        .build();
  }

  @Test
  void giftMessage_congVaoScan_thuMotLanMoiShipment() {
    // 2 dòng cùng shipment, cột S_ADDITIONAL_SERVICE có "Gift Message" (Surcharge/Pack 0.25) →
    // thu 1 LẦN cho cả shipment và cộng vào cột scan như ProActive, KHÔNG nhân theo dòng/qty.
    String addons =
        "{\"PRIORITY\":false,\"SCAN_LABEL\":false,\"ORDER_WITH_LABEL\":false,"
            + "\"GIFT_MESSAGE\":true}";
    stubPage(
        List.of("O1"),
        List.of(serviceLine("1", "S1A", "5.00", addons), serviceLine("2", "S1B", "5.00", addons)));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(labelVariant("vA", "S1A", "PROD1"), labelVariant("vB", "S1B", "PROD1")));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(starter("vA", "5.00"), starter("vB", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(packFee("vA", "GIFT_MESSAGE", "0.25"), packFee("vB", "GIFT_MESSAGE", "0.25")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.scanSelf()).isEqualByComparingTo("0.25");
    assertThat(o.buyerPaidSelf()).isEqualByComparingTo("10.25"); // base 10 + scan 0.25
  }

  @Test
  void dichVuCongThem_congDonVoiProactive_vaBoQuaKeyChuaCoGia() {
    // 1 dòng vừa ProActive (0.50) vừa Gift Message (0.25) → scan = 0.75. Key STICKER_2X2 chưa
    // import
    // giá → bỏ qua, không làm hỏng đơn.
    String addons =
        "{\"PRIORITY\":false,\"SCAN_LABEL\":true,\"ORDER_WITH_LABEL\":false,"
            + "\"GIFT_MESSAGE\":true,\"STICKER_2X2\":true}";
    stubPage(List.of("O1"), List.of(serviceLine("1", "S1A", "5.75", addons)));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(List.of(labelVariant("vA", "S1A", "PROD1")));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("vA", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(proactiveFee("vA"), packFee("vA", "GIFT_MESSAGE", "0.25")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.scanSelf()).isEqualByComparingTo("0.75");
    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  @Test
  void orderWithLabel_cungShippingGroup_thuMotLan() {
    // 2 dòng CÙNG shipping group (kể cả product KHÁC nhau) → label thu 1 LẦN (0.5), không 1.0.
    stubPage(
        List.of("O1"),
        List.of(labelLine("G1", "1", "S1A", "5.50"), labelLine("G1", "2", "S2A", "5.00")));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(labelVariant("vA", "S1A", "PROD1"), labelVariant("vB", "S2A", "PROD2")));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(starter("vA", "5.00"), starter("vB", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(labelFee("vA"), labelFee("vB")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("0.50"); // 1 shipping group → 1 phí
    assertThat(o.baseSelf()).isEqualByComparingTo("10.00");
    assertThat(o.status()).isEqualTo("MATCHED"); // seller_paid 5.5 + 5.0
  }

  @Test
  void orderWithLabel_khacShippingGroup_thuMoiGroup() {
    // 2 shipping group KHÁC nhau (A-A nhóm G1 + B nhóm G2): G1 first 0.5 (item kia adding 0), G2
    // first
    // 0.5 → tổng 1.0. Chứng minh gom theo shipping group, không theo product.
    stubPage(
        List.of("O1"),
        List.of(
            labelLine("G1", "1", "S1A", "5.50"),
            labelLine("G1", "2", "S1B", "5.00"),
            labelLine("G2", "3", "S2A", "5.50")));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                labelVariant("vA", "S1A", "PROD1"),
                labelVariant("vB", "S1B", "PROD1"),
                labelVariant("vC", "S2A", "PROD2")));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(starter("vA", "5.00"), starter("vB", "5.00"), starter("vC", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(labelFee("vA"), labelFee("vB"), labelFee("vC")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("1.00"); // 2 shipping group → 2 phí
    assertThat(o.status()).isEqualTo("MATCHED"); // seller_paid 5.5 + 5.0 + 5.5
  }

  @Test
  void orderWithLabel_categoryAutomaticallyCharged_evenWithoutAddon() {
    SaleReportRecord lineUl =
        SaleReportRecord.builder()
            .id(1L)
            .orderId("O1")
            .packageId("G1")
            .shippingSeq("1")
            .sku("SKU_UL")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G1")
            .country("United States")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("5.50"))
            .build();

    SaleReportRecord lineNormalNoAddon =
        SaleReportRecord.builder()
            .id(2L)
            .orderId("O1")
            .packageId("G1")
            .shippingSeq("2")
            .sku("SKU_NORMAL")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G1")
            .country("United States")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("5.00"))
            .build();

    stubPage(List.of("O1"), List.of(lineUl, lineNormalNoAddon));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                labelVariant("vA", "SKU_UL", "PRODUL"), labelVariant("vB", "SKU_NORMAL", "PROD2")));
    when(productRepository.findByShortcodeIn(any()))
        .thenReturn(
            List.of(
                Product.builder().shortcode("PRODUL").category("Order with Label").build(),
                Product.builder().shortcode("PROD2").category("Tee").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(starter("vA", "5.00"), starter("vB", "5.00")));
    when(addonRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(labelFee("vA"), labelFee("vB")));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("0.50");
    assertThat(o.baseSelf()).isEqualByComparingTo("10.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void locationRecordNull_fallbackLocationVariant() {
    // Record không có location (partner rỗng) → resolve zone bằng location của VARIANT (theo SKU).
    SaleReportRecord rec =
        SaleReportRecord.builder()
            .id(1L)
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G1")
            .country("United Kingdom") // location_id = null (partner rỗng)
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("11.49"))
            .build();
    stubPage(List.of("O1"), List.of(rec));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("vUK")
                    .sku("S1")
                    .productShortcode("P")
                    .locationId("LUK")
                    .build()));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("vUK", "5.00")));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("vUK")
                    .method(ShippingMethod.STANDARD)
                    .zone("C_GB")
                    .firstAmount(new BigDecimal("6.49"))
                    .addingAmount(new BigDecimal("2.49"))
                    .build()));
    // resolve CHỈ trả zone khi gọi với location của VARIANT (LUK); null/khác → null (mock mặc
    // định).
    when(zoneResolver.resolve(eq("LUK"), anyString(), any(), any())).thenReturn("C_GB");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("6.49"); // fallback location variant → C_GB
    assertThat(o.status()).isEqualTo("MATCHED"); // 5.00 + 6.49
  }

  @Test
  void applyPaymentHistory_matchedWhenBuyerPaidSelfEqualsAmount() {
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.50"))
            .status("MISMATCH")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("10.50")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getBuyerPaidActual()).isEqualByComparingTo("10.50");
    assertThat(order.getDiff()).isEqualByComparingTo("0.00");
    assertThat(order.getStatus()).isEqualTo("MATCHED");
  }

  @Test
  void applyPaymentHistory_mismatchWhenBuyerPaidSelfDiffersFromAmount() {
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.50"))
            .status("MATCHED")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("11.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getBuyerPaidActual()).isEqualByComparingTo("11.00");
    assertThat(order.getDiff()).isEqualByComparingTo("-0.50");
    assertThat(order.getStatus()).isEqualTo("MISMATCH");
  }

  @Test
  void applyPaymentHistory_tier6_matchedWhenGapEqualsCashback() {
    // buyer_paid_self theo tier0 = 10.00; cashback (Lệch T6→T0) = 2.00; thực tế trả 8.00 (giá
    // tier6)
    // → diff(tier0) = 2.00, dư = 2.00 − 2.00 = 0 → KHỚP, note "cashback tier 6".
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .sellerTier(6)
            .tierDiffT6T0(new BigDecimal("2.00"))
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("MISMATCH")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("8.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getDiff()).isEqualByComparingTo("2.00");
    assertThat(order.getStatus()).isEqualTo("MATCHED");
    assertThat(order.getNote()).isEqualTo("cashback tier 6");
  }

  @Test
  void applyPaymentHistory_tier6_mismatchKeepsResidualNote() {
    // Thực tế trả 7.00 → diff(tier0) = 3.00, dư = 3.00 − 2.00 = 1.00 ≠ 0 → MISMATCH, note "lệch:
    // 1.00".
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .sellerTier(6)
            .tierDiffT6T0(new BigDecimal("2.00"))
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("MATCHED")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("7.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getDiff()).isEqualByComparingTo("3.00");
    assertThat(order.getStatus()).isEqualTo("MISMATCH");
    assertThat(order.getNote()).isEqualTo("lệch: 1.00");
  }

  @Test
  void applyPaymentHistory_nullContentSetsAllNoPayment() {
    // Bug 1: import mỗi report (không file payment) → mọi order về "Chưa TT" (NO_PAYMENT), KHÔNG
    // giữ
    // trạng thái so seller_paid. Content null → KHÔNG parse (không cần mock parser).
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("MATCHED")
            .build();
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, null);

    assertThat(order.getBuyerPaidActual()).isNull();
    assertThat(order.getStatus()).isEqualTo("NO_PAYMENT");
    assertThat(order.getDiff()).isNull();
  }

  @Test
  void supplementPaymentHistory_tier6_matchedWhenGapEqualsCashback() {
    // Bug 2: nút bổ sung cũng phải áp rule tier6 như import chung — chênh = cashback → KHỚP.
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .sellerTier(6)
            .tierDiffT6T0(new BigDecimal("2.00"))
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("NO_PAYMENT")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("8.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.supplementPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getStatus()).isEqualTo("MATCHED");
    assertThat(order.getNote()).isEqualTo("cashback tier 6");
  }

  @Test
  void applyPaymentHistory_noPaymentWhenOrderMissingFromPaymentFile() {
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.50"))
            .status("MATCHED")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of());
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getBuyerPaidActual()).isNull();
    assertThat(order.getDiff()).isNull();
    assertThat(order.getStatus()).isEqualTo("NO_PAYMENT");
  }

  @Test
  void applyPaymentHistory_twoItemOrderUsesOrderLevelBuyerPaidSelf() {
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("20.00"))
            .scanSelf(new BigDecimal("1.00"))
            .buyerPaidSelf(new BigDecimal("21.00"))
            .status("MISMATCH")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("21.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(order));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(order.getBuyerPaidSelf()).isEqualByComparingTo("21.00");
    assertThat(order.getStatus()).isEqualTo("MATCHED");
  }

  @Test
  void supplementPaymentHistory_marksUnpaidOrderAsNoPaymentInsteadOfKeepingMatched() {
    // Bổ sung trong trang chi tiết: order CÓ trong file → đối soát buyer paid; order KHÔNG có trong
    // file mà CHƯA từng có buyer payment → phải về NO_PAYMENT (Chưa TT), không giữ MATCHED ban đầu.
    OrderReconciliationResult inFile =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.50"))
            .status("MATCHED")
            .build();
    OrderReconciliationResult notInFile =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O2")
            .buyerPaidSelf(new BigDecimal("8.00"))
            .status("MATCHED")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("10.50")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(inFile, notInFile));

    int updated = service.supplementPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(updated).isEqualTo(1);
    assertThat(inFile.getStatus()).isEqualTo("MATCHED");
    assertThat(inFile.getBuyerPaidActual()).isEqualByComparingTo("10.50");
    assertThat(notInFile.getStatus()).isEqualTo("NO_PAYMENT");
    assertThat(notInFile.getBuyerPaidActual()).isNull();
    assertThat(notInFile.getDiff()).isNull();
  }

  @Test
  void supplementPaymentHistory_keepsAlreadyPaidOrderWhenNotInNewFile() {
    // Bổ sung nhiều file: order đã có buyer payment từ lần trước, không có trong file mới → GIỮ
    // NGUYÊN.
    OrderReconciliationResult alreadyPaid =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .buyerPaidSelf(new BigDecimal("10.50"))
            .buyerPaidActual(new BigDecimal("10.50"))
            .diff(new BigDecimal("0.00"))
            .status("MATCHED")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O2", new BigDecimal("5.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(alreadyPaid));

    service.supplementPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(alreadyPaid.getStatus()).isEqualTo("MATCHED");
    assertThat(alreadyPaid.getBuyerPaidActual()).isEqualByComparingTo("10.50");
  }

  @Test
  void supplementPaymentHistory_doesNotTouchMissingPriceOrder() {
    OrderReconciliationResult missingPrice =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .status("MISSING_PRICE")
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O2", new BigDecimal("5.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(missingPrice));

    service.supplementPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(missingPrice.getStatus()).isEqualTo("MISSING_PRICE");
    assertThat(missingPrice.getBuyerPaidActual()).isNull();
  }

  @Test
  void supplementPaymentHistory_notProcessedComparesBuyerPaidSelfNotSellerPaid() {
    // Đơn "not processed" (note đã đánh dấu): chỉ so buyer_paid_self tổng đơn với payment, BỎ QUA
    // seller_paid_system (dù lệch). buyer_paid_self 10.00 == payment 10.00 → MATCHED.
    OrderReconciliationResult notProcessed =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .sellerPaidSystem(new BigDecimal("99.00"))
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("MISMATCH")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("10.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(notProcessed));

    service.supplementPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(notProcessed.getStatus()).isEqualTo("MATCHED");
    assertThat(notProcessed.getDiff()).isEqualByComparingTo("0.00");
    assertThat(notProcessed.getBuyerPaidActual()).isEqualByComparingTo("10.00");
  }

  @Test
  void applyPaymentHistory_notProcessedComparesBuyerPaidSelfNotSellerPaid() {
    // Đơn "not processed" (note đã đánh dấu): chỉ so buyer_paid_self tổng đơn với payment, BỎ QUA
    // seller_paid_system (dù lệch). buyer_paid_self 10.00 vs payment 12.00 → lệch 2.00 → MISMATCH.
    OrderReconciliationResult notProcessed =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .sellerPaidSystem(new BigDecimal("99.00"))
            .buyerPaidSelf(new BigDecimal("10.00"))
            .status("MISMATCH")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("12.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(notProcessed));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(notProcessed.getStatus()).isEqualTo("MISMATCH");
    assertThat(notProcessed.getDiff()).isEqualByComparingTo("-2.00");
  }

  @Test
  void applyPaymentHistory_sellerPaidOnly_doesNotSubtractDiscountTwice() {
    // Đơn seller-paid-only: seller_paid (=selfTotal) ĐÃ net discount. buyer paid tính = seller_paid
    // + scan, KHÔNG trừ discount lần nữa. selfTotal 10.00 + scan 0.50 = 10.50 = payment → MATCHED
    // (dù discount 2.00). Nếu còn trừ discount lần nữa (8.50) sẽ ra MISMATCH sai.
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("10.00"))
            .sellerPaidSystem(new BigDecimal("10.00")) // đơn not-processed: selfTotal = seller_paid
            .scanSelf(new BigDecimal("0.50"))
            .discount(new BigDecimal("2.00"))
            .buyerPaidSelf(new BigDecimal("10.50"))
            .status("MATCHED")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("10.50")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(o));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(o.getStatus()).isEqualTo("MATCHED");
    assertThat(o.getDiff()).isEqualByComparingTo("0.00");
  }

  @Test
  void applyPaymentHistory_sellerPaidOnly_chanReportLaySoReportKhongPhaiSoTuTinh() {
    // Phép so 3 cột phải so ĐÚNG 3 số: tính (buyer_paid_self) · report (seller_paid_system + scan)
    // ·
    // thực tế (payment). Trước đây chân "report" lấy self_total nên với đơn REFUND (self_total là
    // số
    // TỰ TÍNH, khác seller_paid) nó tự so với chính mình → co lại còn 2 cột và bỏ lọt lệch.
    // Ở đây tính = thực tế = 12.78 nhưng report chỉ 10.65 → phải MISMATCH.
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("12.78"))
            .sellerPaidSystem(new BigDecimal("10.65"))
            .buyerPaidSelf(new BigDecimal("12.78"))
            .status("MATCHED")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("12.78")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(o));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(o.getStatus()).isEqualTo("MISMATCH");
    assertThat(o.getDiff()).isEqualByComparingTo("0.00");
  }

  @Test
  void applyPaymentHistory_sellerPaidOnly_khopTheoCachTinhTheoDong() {
    // Ca thật A44536-CT-5836291: report gộp sẵn phí ProActive vào SELLER_PAID (6.75 = 5.75 base +
    // 0.50 ship + 0.50 scan) nên lối tắt "seller_paid + scan" = 7.25 → báo lệch, dù payment 6.75
    // khớp đúng cách tính theo dòng. Trước đây phải bấm "đối soát lại" mới về khớp.
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("6.75"))
            .sellerPaidSystem(new BigDecimal("6.75"))
            .baseSelf(new BigDecimal("5.75"))
            .shipSelf(new BigDecimal("0.50"))
            .taxSelf(BigDecimal.ZERO)
            .scanSelf(new BigDecimal("0.50"))
            .buyerPaidSelf(new BigDecimal("7.25"))
            .status("MISMATCH")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("6.75")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(o));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(o.getStatus()).isEqualTo("MATCHED");
    assertThat(o.getDiff()).isEqualByComparingTo("0.00");
    // Số hiển thị cũng được đưa về đúng bản tính theo dòng (giống sau khi bấm "đối soát lại").
    assertThat(o.getSelfTotal()).isEqualByComparingTo("6.25");
    assertThat(o.getBuyerPaidSelf()).isEqualByComparingTo("6.75");
  }

  @Test
  void applyPaymentHistory_sellerPaidOnly_lechThat_vanBaoLech() {
    // Không được nới tay: cách tính theo dòng cũng lệch → vẫn MISMATCH và KHÔNG đụng vào số.
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("6.75"))
            .sellerPaidSystem(new BigDecimal("6.75"))
            .baseSelf(new BigDecimal("5.75"))
            .shipSelf(new BigDecimal("0.50"))
            .taxSelf(BigDecimal.ZERO)
            .scanSelf(new BigDecimal("0.50"))
            .buyerPaidSelf(new BigDecimal("7.25"))
            .status("MATCHED")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("9.00")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(o));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(o.getStatus()).isEqualTo("MISMATCH");
    assertThat(o.getSelfTotal()).isEqualByComparingTo("6.75");
    assertThat(o.getBuyerPaidSelf()).isEqualByComparingTo("7.25");
  }

  @Test
  void applyPaymentHistory_refund_khopKhiCa3CotBangNhau() {
    // Ca A24117-CT-5833189 sau khi mở lại VAT: tính 12.78 = report 12.78 = thực tế 12.78 → MATCHED.
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("O1")
            .selfTotal(new BigDecimal("12.78"))
            .sellerPaidSystem(new BigDecimal("12.78"))
            .buyerPaidSelf(new BigDecimal("12.78"))
            .status("MISMATCH")
            .sellerPaidOnly(true)
            .build();
    when(paymentHistoryParser.parse(any())).thenReturn(Map.of("O1", new BigDecimal("12.78")));
    when(resultRepository.findByJobId(JOB)).thenReturn(List.of(o));

    service.applyPaymentHistory(JOB, "csv".getBytes(StandardCharsets.UTF_8));

    assertThat(o.getStatus()).isEqualTo("MATCHED");
    assertThat(o.getDiff()).isEqualByComparingTo("0.00");
  }

  @Test
  void exportResultsCsv_chiTietGhepReportVaTuTinh() {
    OrderReconciliationResult o =
        OrderReconciliationResult.builder()
            .jobId(JOB)
            .orderId("A10836-CT-5703168")
            .sellerId("A10836")
            .sellerTier(0)
            .partnerName("US Print Factory")
            .sellerPaidSystem(new BigDecimal("27.24"))
            .selfTotal(new BigDecimal("27.24"))
            .baseSelf(new BigDecimal("16.25"))
            .shipSelf(new BigDecimal("10.99"))
            .scanSelf(new BigDecimal("0.00"))
            .buyerPaidSelf(new BigDecimal("27.24"))
            .buyerPaidActual(new BigDecimal("27.24"))
            .diff(new BigDecimal("0.00"))
            .status("MATCHED")
            .build();
    SaleReportRecord rec =
        SaleReportRecord.builder()
            .orderId("A10836-CT-5703168")
            .packageId("VID2656719")
            .shippingSeq("1")
            .sku("USUFCC1717-Ivory-2XL")
            .productName("Unisex T-Shirt | Comfort Colors 1717 (US)-Ivory-2XL")
            .partnerName("US Print Factory")
            .sellerId("A10836")
            .qty(1)
            .country("United Kingdom")
            .shippingMethod("standard")
            .systemBaseCost(new BigDecimal("16.25"))
            .systemShippingFee(new BigDecimal("10.99"))
            .systemTax(new BigDecimal("0.00"))
            .sellerPaid(new BigDecimal("27.24"))
            .build();
    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .jobId(JOB)
            .orderId("A10836-CT-5703168")
            .packageId("VID2656719")
            .shippingSeq("1")
            .sku("USUFCC1717-Ivory-2XL")
            .qty(1)
            .baseSelf(new BigDecimal("16.25"))
            .shipSelf(new BigDecimal("10.99"))
            .scanSelf(new BigDecimal("0.00"))
            .lineTotal(new BigDecimal("27.24"))
            .priced(true)
            .build();
    when(resultRepository.findForExport(JOB, null, false, null, null)).thenReturn(List.of(o));
    when(recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(rec));
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));

    byte[] csv = service.exportResultsCsv(JOB, null, false, null, null);
    String text = new String(csv, StandardCharsets.UTF_8);

    assertThat(text).startsWith("﻿"); // BOM UTF-8 cho Excel
    assertThat(text)
        .contains("SKU")
        .contains("Product")
        .contains("Tổng (report)")
        .contains("Đối soát")
        // Cột mới: xuất đầy đủ như bảng FE (tách base thuần / phí in / tổng base + cột chi tiết).
        .contains("Base (tính)")
        .contains("Phí in (tính)")
        .contains("Tổng base tính")
        .contains("Side")
        .contains("Phiên bản giá");
    assertThat(text)
        .contains("USUFCC1717-Ivory-2XL")
        .contains("United Kingdom")
        .contains("16.25")
        .contains("10.99")
        .contains("27.24")
        .contains("MATCHED");
  }

  @Test
  void exportResultsCsv_khôngCóOrderLệch_trảRỗngKhôngXuấtFile() {
    // mismatchOnly nhưng không có đơn lệch → trả byte rỗng (FE báo "không có order lệch", KHÔNG
    // tải).
    when(resultRepository.findForExport(JOB, null, true, null, null)).thenReturn(List.of());

    byte[] csv = service.exportResultsCsv(JOB, null, true, null, null);

    assertThat(csv).isEmpty();
  }

  @Test
  void reconcile_duplicateSkuDifferentLocations_matchesCorrectLocationPrice() {
    // Report record has location "L-GEARMENT", SKU "S1", seller paid 9.99
    SaleReportRecord rec = line("O1", "S1", "9.99");
    rec.setLocationId("L-GEARMENT");
    stubPage(List.of("O1"), List.of(rec));

    // Two variants with the same SKU "S1" but different locations
    ProductVariant vGearment =
        ProductVariant.builder()
            .id("v-gearment")
            .sku("S1")
            .productShortcode("X")
            .locationId("L-GEARMENT")
            .build();
    ProductVariant vTaylor =
        ProductVariant.builder()
            .id("v-taylor")
            .sku("S1")
            .productShortcode("X")
            .locationId("L-TAYLOR")
            .build();

    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(vGearment, vTaylor));

    // Gearment has base price 5.00, Taylor has base price 10.00
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v-gearment")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("5.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v-taylor")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));

    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v-gearment")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .firstAmount(new BigDecimal("4.99"))
                    .addingAmount(new BigDecimal("1.50"))
                    .build(),
                VariantShippingPrice.builder()
                    .variantId("v-taylor")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .firstAmount(new BigDecimal("4.99"))
                    .addingAmount(new BigDecimal("1.50"))
                    .build()));

    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    ReconciliationResponse res = service.reconcile(JOB, 0, 20);

    OrderReconResponse o = res.orders().items().get(0);
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.selfTotal()).isEqualByComparingTo("9.99");
    assertThat(o.baseSelf()).isEqualByComparingTo("5.00"); // matches Gearment, not Taylor
    assertThat(o.shipSelf()).isEqualByComparingTo("4.99");
    assertThat(o.sellerPaidSystem()).isEqualByComparingTo("9.99");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
  }

  @Test
  void storedSellerSummaries_returnsMappedList() {
    UUID jobId = UUID.randomUUID();
    OrderReconciliationResultRepository.SellerSummaryProjection p1 =
        new OrderReconciliationResultRepository.SellerSummaryProjection() {
          @Override
          public String getSellerId() {
            return "S1";
          }

          @Override
          public BigDecimal getBuyerPaidSelf() {
            return new BigDecimal("100.00");
          }

          @Override
          public BigDecimal getSellerPaidSystem() {
            return new BigDecimal("90.00");
          }

          @Override
          public BigDecimal getBuyerPaidActual() {
            return new BigDecimal("100.00");
          }
        };
    when(recordRepository.findSellerEmailsByJobId(jobId))
        .thenReturn(List.<Object[]>of(new Object[] {"S1", "seller1@test.com"}));
    when(resultRepository.findSellerSummaries(jobId, null, null)).thenReturn(List.of(p1));

    List<com.leadsgen.accounting.reconciliation.dto.SellerSummaryResponse> res =
        service.storedSellerSummaries(jobId, null, null);
    assertThat(res).hasSize(1);
    assertThat(res.get(0).sellerId()).isEqualTo("S1");
    assertThat(res.get(0).sellerEmail()).isEqualTo("seller1@test.com");
    assertThat(res.get(0).buyerPaidSelf()).isEqualByComparingTo("100.00");
    assertThat(res.get(0).sellerPaidSystem()).isEqualByComparingTo("90.00");
    assertThat(res.get(0).buyerPaidActual()).isEqualByComparingTo("100.00");
  }

  @Test
  void storedSellerDailySummaries_returnsMappedList() {
    UUID jobId = UUID.randomUUID();
    OrderReconciliationResultRepository.SellerDailySummaryProjection p1 =
        new OrderReconciliationResultRepository.SellerDailySummaryProjection() {
          @Override
          public java.time.LocalDate getDay() {
            return java.time.LocalDate.of(2026, 7, 6);
          }

          @Override
          public String getSellerId() {
            return "S1";
          }

          @Override
          public BigDecimal getBuyerPaidSelf() {
            return new BigDecimal("100.00");
          }

          @Override
          public BigDecimal getBuyerPaidActual() {
            return new BigDecimal("95.00");
          }

          @Override
          public BigDecimal getDiff() {
            return new BigDecimal("5.00");
          }
        };
    when(resultRepository.findSellerDailySummaries(jobId, null, null)).thenReturn(List.of(p1));

    List<com.leadsgen.accounting.reconciliation.dto.SellerDailySummaryResponse> res =
        service.storedSellerDailySummaries(jobId, null, null);
    assertThat(res).hasSize(1);
    assertThat(res.get(0).day()).isEqualTo(java.time.LocalDate.of(2026, 7, 6));
    assertThat(res.get(0).sellerId()).isEqualTo("S1");
    assertThat(res.get(0).buyerPaidSelf()).isEqualByComparingTo("100.00");
    assertThat(res.get(0).buyerPaidActual()).isEqualByComparingTo("95.00");
    assertThat(res.get(0).diff()).isEqualByComparingTo("5.00");
  }

  @Test
  void storedSellerSummaries_mergesTierDiffT6T0BySeller() {
    UUID jobId = UUID.randomUUID();
    OrderReconciliationResultRepository.SellerSummaryProjection p1 =
        new OrderReconciliationResultRepository.SellerSummaryProjection() {
          @Override
          public String getSellerId() {
            return "S1";
          }

          @Override
          public BigDecimal getBuyerPaidSelf() {
            return new BigDecimal("100.00");
          }

          @Override
          public BigDecimal getSellerPaidSystem() {
            return new BigDecimal("90.00");
          }

          @Override
          public BigDecimal getBuyerPaidActual() {
            return new BigDecimal("100.00");
          }
        };
    OrderReconciliationLineResultRepository.SellerTierDiffProjection d1 =
        new OrderReconciliationLineResultRepository.SellerTierDiffProjection() {
          @Override
          public String getSellerId() {
            return "S1";
          }

          @Override
          public BigDecimal getTierDiffT6T0() {
            return new BigDecimal("12.50");
          }
        };
    when(recordRepository.findSellerEmailsByJobId(jobId))
        .thenReturn(List.<Object[]>of(new Object[] {"S1", "seller1@test.com"}));
    when(resultRepository.findSellerSummaries(jobId, null, null)).thenReturn(List.of(p1));
    when(lineResultRepository.findSellerTierDiffT6T0(jobId, null, null)).thenReturn(List.of(d1));

    List<com.leadsgen.accounting.reconciliation.dto.SellerSummaryResponse> res =
        service.storedSellerSummaries(jobId, null, null);

    assertThat(res).hasSize(1);
    assertThat(res.get(0).tierDiffT6T0()).isEqualByComparingTo("12.50");
  }

  @Test
  void normalizeShippingGroup_dropsWorkshopSuffix() {
    // Cùng số 201 nhưng khác xưởng → gom chung "BGP-SG-201".
    assertThat(RevenueReconciliationServiceImpl.normalizeShippingGroup("BGP-SG-201-240Express"))
        .isEqualTo("BGP-SG-201");
    assertThat(RevenueReconciliationServiceImpl.normalizeShippingGroup("BGP-SG-201-Snapfox"))
        .isEqualTo("BGP-SG-201");
    // Không có đuôi xưởng → giữ nguyên.
    assertThat(RevenueReconciliationServiceImpl.normalizeShippingGroup("BGP-SG-201"))
        .isEqualTo("BGP-SG-201");
    // Nhóm khác hệ / null → giữ nguyên (null → rỗng).
    assertThat(RevenueReconciliationServiceImpl.normalizeShippingGroup("OTHER-GROUP-1"))
        .isEqualTo("OTHER-GROUP-1");
    assertThat(RevenueReconciliationServiceImpl.normalizeShippingGroup(null)).isEmpty();
  }

  @Test
  void exportSellerSummariesCsv_generatesCorrectCsv() {
    UUID jobId = UUID.randomUUID();
    OrderReconciliationResultRepository.SellerSummaryProjection p1 =
        new OrderReconciliationResultRepository.SellerSummaryProjection() {
          @Override
          public String getSellerId() {
            return "S1";
          }

          @Override
          public BigDecimal getBuyerPaidSelf() {
            return new BigDecimal("100.00");
          }

          @Override
          public BigDecimal getSellerPaidSystem() {
            return new BigDecimal("90.00");
          }

          @Override
          public BigDecimal getBuyerPaidActual() {
            return new BigDecimal("95.00");
          }
        };
    when(recordRepository.findSellerEmailsByJobId(jobId))
        .thenReturn(List.<Object[]>of(new Object[] {"S1", "seller1@test.com"}));
    when(resultRepository.findSellerSummaries(jobId, null, null)).thenReturn(List.of(p1));

    byte[] csv = service.exportSellerSummariesCsv(jobId, null, null);
    String content = new String(csv, java.nio.charset.StandardCharsets.UTF_8);
    assertThat(content)
        .contains(
            "Mã seller,Mail seller,Tự tính,CMS,Thực tế,CL Thực tế - Tự tính,CL Tự tính - CMS");
    // CL có dấu (net): actual−self = 95−100 = −5.00; self−cms = 100−90 = 10.00.
    assertThat(content).contains("S1,seller1@test.com,100.00,90.00,95.00,-5.00,10.00");
    assertThat(content).contains("TỔNG CỘNG,,100.00,90.00,95.00,-5.00,10.00,0.00,");

    int totalIndex = content.indexOf("TỔNG CỘNG");
    int sellerIndex = content.indexOf("S1,seller1@test.com");
    assertThat(totalIndex).isLessThan(sellerIndex);
  }

  /**
   * Bậc 6 = tier0 + phụ phí 3.50 (không đọc bảng giá bậc 6): report thu 13.50 trên tier0 10.00 →
   * diff đúng bằng chênh T6→T0 → khớp theo cashback. Dòng giá TIER_6 để giá vô lý 99.00 nhằm chứng
   * minh bảng giá bậc 6 KHÔNG còn tham gia đối soát.
   */
  @Test
  void reconcile_calculatesTierDiffT6T0_forTier6Seller() {
    stubPage(List.of("O1"), List.of(line("O1", "S1", "13.50")));

    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.seller.domain.SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));

    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.TIER_6)
                    .price(new BigDecimal("99.00")) // bị bỏ qua hoàn toàn
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));

    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    ReconciliationResponse res = service.reconcile(JOB, 0, 20);

    OrderReconResponse o = res.orders().items().get(0);
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.baseSelf()).isEqualByComparingTo("10.00"); // base theo tier0
    assertThat(o.diff()).isEqualByComparingTo("-3.50");
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-3.50");
    assertThat(o.note()).isEqualTo("cashback tier 6");
    assertThat(o.lines().get(0).tierDiffT6T0()).isEqualByComparingTo("-3.50");
  }

  /**
   * Ca thứ hai của bậc 6 (ít gặp): xưởng thu ĐÚNG giá tier0, không phụ phí → khớp bình thường,
   * KHÔNG note và KHÔNG hiện chênh T6→T0. Phải giữ được ca này khi bỏ bảng giá bậc 6, nếu không các
   * xưởng không thu phụ phí (Beeful VN · Trường Sơn · Print Logistics…) sẽ báo lệch oan 3.50/item.
   */
  @Test
  void sellerBậc6_xưởngThuĐúngTier0_khớpThườngKhôngHiệnChênh() {
    stubPage(List.of("O1"), List.of(line("O1", "S1", "10.00")));
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.seller.domain.SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
    assertThat(o.note()).isNull();
    assertThat(o.tierDiffT6T0()).isNull(); // không dùng giá bậc 6 → không phồng cột "Lệch T6-T0"
  }

  @Test
  void reconcile_tier6Mismatch_whenGapExceedsCashback() {
    // tier0 10.00 → cashback 3.50 (13.50). Report thu 14.50 → diff = −4.50, dư = −4.50 + 3.50 =
    // −1.00 ≠ 0 → MISMATCH, note "lệch: -1.00".
    stubPage(List.of("O1"), List.of(line("O1", "S1", "14.50")));
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.seller.domain.SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISMATCH");
    assertThat(o.diff()).isEqualByComparingTo("-4.50");
    assertThat(o.tierDiffT6T0()).isNull();
    assertThat(o.note()).isEqualTo("lệch: -1.00");
  }

  @Test
  void reconcile_discountSubtractedFromBuyerPaid() {
    // base 10 (tier0), scan 0, discount 2.00 → buyer paid CUỐI = 10 + 0 − 2 = 8.00. selfTotal vẫn
    // 10.
    SaleReportRecord rec =
        SaleReportRecord.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G-O1")
            .country("United States")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
            .sellerPaid(new BigDecimal("10.00"))
            .discount(new BigDecimal("2.00"))
            .build();
    stubPage(List.of("O1"), List.of(rec));
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of(starter("v1", "10.00")));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.selfTotal()).isEqualByComparingTo("10.00");
    assertThat(o.discount()).isEqualByComparingTo("2.00");
    assertThat(o.buyerPaidSelf()).isEqualByComparingTo("8.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void tier6Match_khongGuiGia_diffZero_khopKhongNote() {
    // Không gửi giá: thực tế trả theo giá tier0 = buyer paid tính → diff = 0 → khớp, KHÔNG note.
    String[] r =
        RevenueReconciliationServiceImpl.tier6Match(new BigDecimal("0.00"), new BigDecimal("3.50"));
    assertThat(r[0]).isEqualTo("MATCHED");
    assertThat(r[1]).isNull();
  }

  @Test
  void tier6Match_guiGia_diffBangLechT6T0_khopCashback() {
    // Gửi giá: thực tế theo tier6, chênh đúng bằng Lệch T6-T0 → khớp, note cashback tier 6.
    String[] r =
        RevenueReconciliationServiceImpl.tier6Match(new BigDecimal("3.50"), new BigDecimal("3.50"));
    assertThat(r[0]).isEqualTo("MATCHED");
    assertThat(r[1]).isEqualTo("cashback tier 6");
  }

  @Test
  void tier6Match_lechThat_layKhoangCachGanNhat() {
    // diff=1.00 gần điểm 0 hơn (|1| < |1-3.5|=2.5) → lệch thật 1.00.
    String[] near0 =
        RevenueReconciliationServiceImpl.tier6Match(new BigDecimal("1.00"), new BigDecimal("3.50"));
    assertThat(near0[0]).isEqualTo("MISMATCH");
    assertThat(near0[1]).isEqualTo("lệch: 1.00");
    // diff=3.00 gần điểm cashback hơn (residual=-0.50) → lệch thật -0.50.
    String[] nearCashback =
        RevenueReconciliationServiceImpl.tier6Match(new BigDecimal("3.00"), new BigDecimal("3.50"));
    assertThat(nearCashback[0]).isEqualTo("MISMATCH");
    assertThat(nearCashback[1]).isEqualTo("lệch: -0.50");
  }

  private SaleReportRecord customLine(
      String orderId,
      String country,
      String sellerId,
      LocalDateTime paymentDate,
      String reportTax,
      String discount,
      String locationId,
      String ioss) {
    return SaleReportRecord.builder()
        .orderId(orderId)
        .packageId("P1")
        .shippingSeq("1")
        .sku("EUG64000-Black-XL")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-" + orderId)
        .country(country)
        .sellerId(sellerId)
        .paymentDate(paymentDate)
        .sellerPaid(new BigDecimal("10.00"))
        .systemTax(reportTax == null ? null : new BigDecimal(reportTax))
        .discount(discount == null ? null : new BigDecimal(discount))
        .locationId(locationId)
        .ioss(ioss)
        .build();
  }

  private Location location(String id, boolean eu) {
    return Location.builder().id(id).name("Loc_" + id).eu(eu).build();
  }

  /** Location của xưởng thuộc UK (cờ uk = true, loại trừ eu/us). */
  private Location ukLocation(String id) {
    return Location.builder().id(id).name("Loc_" + id).uk(true).build();
  }

  // ----- Fallback NGÀY GIÁ: payment_date lệch → thử lại theo D_ORDER (xét CẢ base và ship) -----

  /** 1 dòng có order_date (D_ORDER) KHÁC payment_date + số base/ship của report để đối chiếu. */
  private SaleReportRecord windowLine(
      LocalDateTime orderDate,
      LocalDateTime paymentDate,
      String reportBaseUnit,
      String reportShip,
      String sellerPaid) {
    return SaleReportRecord.builder()
        .orderId("O1")
        .packageId("P1")
        .shippingSeq("1")
        .sku("S1")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G1")
        .country("United States")
        .sellerId("A1")
        .orderDate(orderDate)
        .paymentDate(paymentDate)
        .systemBaseCost(new BigDecimal(reportBaseUnit))
        .systemShippingFee(new BigDecimal(reportShip))
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  /**
   * 2 cửa sổ giá xưởng của v1: cửa sổ CŨ (từ 1/6) và cửa sổ MỚI (từ 1/7) — base giống nhau, chỉ
   * khác giá ship, để tách bạch việc xét ship khỏi việc xét base.
   */
  private void stubTwoFactoryWindows(
      String baseOld, String shipOld, String baseNew, String shipNew) {
    LocalDateTime fromOld = LocalDateTime.of(2026, 6, 1, 0, 0);
    LocalDateTime fromNew = LocalDateTime.of(2026, 7, 1, 0, 0);
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(windowTier(baseOld, fromOld), windowTier(baseNew, fromNew)));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(List.of(windowShip(shipOld, fromOld), windowShip(shipNew, fromNew)));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  private static VariantTierPrice windowTier(String price, LocalDateTime applyFrom) {
    return VariantTierPrice.builder()
        .variantId("v1")
        .tierCode(TierCode.STARTER)
        .priceSource(PriceSource.FACTORY)
        .applyFrom(applyFrom)
        .price(new BigDecimal(price))
        .build();
  }

  private static VariantShippingPrice windowShip(String first, LocalDateTime applyFrom) {
    return VariantShippingPrice.builder()
        .variantId("v1")
        .method(ShippingMethod.STANDARD)
        .zone("US")
        .priceSource(PriceSource.FACTORY)
        .applyFrom(applyFrom)
        .firstAmount(new BigDecimal(first))
        .addingAmount(new BigDecimal("0.00"))
        .build();
  }

  @Test
  void priceDateFallback_baseKhopNhungShipLech_chuyenSangOrderDate() {
    // Đơn ĐẶT 10/6 (cửa sổ cũ: ship 3.00), THANH TOÁN 10/7 (cửa sổ mới: ship 9.00). Base 2 cửa sổ
    // GIỐNG nhau nên rule cũ (chỉ xét base) thấy khớp và KHÔNG thử order_date → ship lệch 9.00 vs
    // 3.00. Rule mới xét cả ship → chuyển sang order_date, ship về 3.00 và đơn khớp.
    stubPage(
        List.of("O1"),
        List.of(
            windowLine(
                LocalDateTime.of(2026, 6, 10, 0, 0),
                LocalDateTime.of(2026, 7, 10, 0, 0),
                "5.00",
                "3.00",
                "8.00")));
    stubTwoFactoryWindows("5.00", "3.00", "5.00", "9.00");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.shipSelf()).isEqualByComparingTo("3.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void priceDateFallback_orderDateCungLechShip_giuNguyenPaymentDate() {
    // Cửa sổ cũ cũng KHÔNG khớp ship report (2.00) → không có ngày nào chữa được → GIỮ
    // payment_date,
    // đơn hiện lệch để kế toán rà, KHÔNG âm thầm đổi ngày giá.
    stubPage(
        List.of("O1"),
        List.of(
            windowLine(
                LocalDateTime.of(2026, 6, 10, 0, 0),
                LocalDateTime.of(2026, 7, 10, 0, 0),
                "5.00",
                "2.00",
                "7.00")));
    stubTwoFactoryWindows("5.00", "3.00", "5.00", "9.00");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.shipSelf()).isEqualByComparingTo("9.00");
    assertThat(o.status()).isEqualTo("MISMATCH");
  }

  @Test
  void priceDateFallback_caBaseVaShipLech_orderDateKhopCaHai_thiChuyen() {
    // Cửa sổ mới lệch cả base (7.00 vs 5.00) lẫn ship (9.00 vs 3.00); order_date khớp CẢ HAI →
    // chuyển.
    stubPage(
        List.of("O1"),
        List.of(
            windowLine(
                LocalDateTime.of(2026, 6, 10, 0, 0),
                LocalDateTime.of(2026, 7, 10, 0, 0),
                "5.00",
                "3.00",
                "8.00")));
    stubTwoFactoryWindows("5.00", "3.00", "7.00", "9.00");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.shipSelf()).isEqualByComparingTo("3.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void priceDateFallback_orderDateKhopBaseNhungLechShip_traVeHetTheoPaymentDate() {
    // order_date chữa được base (5.00 khớp) nhưng ship vẫn lệch (4.00 vs report 3.00) → KHÔNG nhận
    // NỬA VỜI: trả về HẾT theo payment_date (base 7.00 + ship 9.00) để dò nguyên nhân cho dễ.
    stubPage(
        List.of("O1"),
        List.of(
            windowLine(
                LocalDateTime.of(2026, 6, 10, 0, 0),
                LocalDateTime.of(2026, 7, 10, 0, 0),
                "5.00",
                "3.00",
                "8.00")));
    stubTwoFactoryWindows("5.00", "4.00", "7.00", "9.00");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("7.00");
    assertThat(o.shipSelf()).isEqualByComparingTo("9.00");
    assertThat(o.status()).isEqualTo("MISMATCH");
  }

  /** Location của 1 xưởng (tag = tên xưởng trong file CTKM/giá). */
  private Location workshopLocation(String id, String tag) {
    return Location.builder().id(id).name("Loc_" + id).tag(tag).build();
  }

  /** Header giá KM của variant với cửa sổ [applyFrom, applyTo] (mức NGÀY). */
  private com.leadsgen.accounting.pricing.domain.VariantPriceSheet promoSheet(
      String variantId, String locationId, LocalDate applyFrom, LocalDate applyTo) {
    return com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
        .variantId(variantId)
        .locationId(locationId)
        .productShortcode("X")
        .priceSource(PriceSource.PROMOTION)
        .applyFrom(applyFrom.atStartOfDay())
        .applyTo(applyTo.atStartOfDay())
        .build();
  }

  /** Stub 1 variant có CẢ giá xưởng 5.00 lẫn KM 7.50, đặt ở location {@code locationId}. */
  private void stubFactoryAndPromoPrice(String locationId) {
    ProductVariant v =
        ProductVariant.builder()
            .id("v1")
            .sku("S1")
            .productShortcode("X")
            .locationId(locationId)
            .build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    // applyFrom: giá xưởng chỉ vào window khi có mốc bắt đầu (xem loadPrices)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("5.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .price(new BigDecimal("7.50"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  @Test
  void promoWindowIgnored_forZionWorkshop_appliesPromoEvenWhenWindowExpired() {
    // Xưởng Zion: KM áp cho MỌI đơn, KHÔNG xét apply_from/apply_to. Cửa sổ KM đã hết hạn (tháng 4)
    // so với đơn thanh toán 5/6/2026 → vẫn phải lấy giá KM 7.50, không rơi về giá xưởng 5.00.
    stubPage(List.of("O1"), List.of(line("O1", "S1", "7.50")));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_ZION", "Zion")));
    stubFactoryAndPromoPrice("L_ZION");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_ZION", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("7.50");
  }

  @Test
  void promoWindowEnforced_forOtherWorkshop_fallsBackToFactoryWhenWindowExpired() {
    // Xưởng KHÁC Zion: vẫn gate theo cửa sổ. Cùng cửa sổ hết hạn tháng 4 + đơn 5/6/2026 → KM hết
    // hiệu lực, base về giá xưởng 5.00.
    stubPage(List.of("O1"), List.of(line("O1", "S1", "5.00")));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_OTHER", "Nevis")));
    stubFactoryAndPromoPrice("L_OTHER");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_OTHER", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  /**
   * KM hết hạn → dòng ăn giá xưởng thì cột "phiên bản giá" KHÔNG được đính kèm file CTKM. Trước
   * đây {@code promotionBatchOf} rơi xuống map phẳng theo variant nên mọi variant TỪNG có KM đều
   * khoe file CTKM, kế toán mở file ra không thấy con số nào khớp.
   */
  @Test
  void kmHếtHạn_phiênBảnGiáKhôngĐínhKèmFileKm() {
    stubPage(List.of("O1"), List.of(line("O1", "S1", "5.00")));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_OTHER", "Nevis")));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("v1")
                    .sku("S1")
                    .productShortcode("X")
                    .locationId("L_OTHER")
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("5.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .applyFrom(LocalDate.of(2026, 4, 1).atStartOfDay())
                    .batchId(OLD_PROMO_BATCH)
                    .price(new BigDecimal("7.50"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_OTHER", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    LineReconResponse l = service.reconcile(JOB, 0, 20).orders().items().get(0).lines().get(0);

    assertThat(l.tierPrice()).isEqualByComparingTo("5.00"); // đơn 5/6/2026 → giá xưởng
    assertThat(l.promotionBatchId()).isNull();
  }

  /** Dòng not-processed của variant S1: report XOÁ TRẮNG base/ship/tax, có D_ORDER riêng. */
  private SaleReportRecord notProcessedZeroedLine(
      String sellerPaid, LocalDateTime paymentDate, LocalDateTime orderDate) {
    return SaleReportRecord.builder()
        .orderId("O1")
        .packageId("P1")
        .shippingSeq("1")
        .sku("S1")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .status("not proccesed")
        .buyerPaid(BigDecimal.ZERO)
        .systemBaseCost(BigDecimal.ZERO)
        .systemShippingFee(BigDecimal.ZERO)
        .systemTax(BigDecimal.ZERO)
        .paymentDate(paymentDate)
        .orderDate(orderDate)
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  @Test
  void notProcessed_reportZeroed_dungGiaTheoDOrderKhiTongKhop() {
    // Đơn thanh toán 01/5 (KM đã hết 30/4 → giá xưởng 5.00) nhưng ĐẶT ngày 20/4 (còn KM 7.50).
    // Report xoá trắng base/ship/tax nên phép thử theo dòng (khớp base/ship report) vô dụng — phải
    // chọn ngày giá bằng TỔNG: 7.50 khớp seller_paid → nhận giá theo D_ORDER.
    stubPage(
        List.of("O1"),
        List.of(
            notProcessedZeroedLine(
                "7.50",
                LocalDateTime.of(2026, 5, 1, 2, 45),
                LocalDateTime.of(2026, 4, 20, 23, 18))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_OTHER", "Nevis")));
    stubFactoryAndPromoPrice("L_OTHER");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_OTHER", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.baseSelf()).isEqualByComparingTo("7.50");
    assertThat(o.buyerPaidSelf()).isEqualByComparingTo("7.50");
  }

  @Test
  void notProcessed_reportZeroed_giuGiaTheoPaymentDateKhiDOrderVanLech() {
    // Cùng bối cảnh nhưng seller_paid 9.00: cả 2 ngày đều không ra tổng khớp → GIỮ kết quả theo
    // payment_date (giá xưởng 5.00) để kế toán dò nguyên nhân, không im lặng đổi sang D_ORDER.
    stubPage(
        List.of("O1"),
        List.of(
            notProcessedZeroedLine(
                "9.00",
                LocalDateTime.of(2026, 5, 1, 2, 45),
                LocalDateTime.of(2026, 4, 20, 23, 18))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_OTHER", "Nevis")));
    stubFactoryAndPromoPrice("L_OTHER");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_OTHER", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  @Test
  void notProcessed_reportConBaseShip_giuNguyenDuongCu() {
    // Report VẪN còn base/ship (5.00) → không phải ca "xoá trắng": giữ nguyên phép thử theo dòng,
    // KHÔNG được nhảy sang D_ORDER dù tổng theo D_ORDER (7.50) khớp seller_paid.
    SaleReportRecord r =
        notProcessedZeroedLine(
            "7.50", LocalDateTime.of(2026, 5, 1, 2, 45), LocalDateTime.of(2026, 4, 20, 23, 18));
    r.setSystemBaseCost(new BigDecimal("5.00"));
    stubPage(List.of("O1"), List.of(r));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L_OTHER", "Nevis")));
    stubFactoryAndPromoPrice("L_OTHER");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheet("v1", "L_OTHER", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30))));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  /**
   * Stub variant có giá xưởng 5.00 + HAI đợt KM: đợt cũ 7.50 (từ 01/05) và đợt mới 6.00 (từ 01/09,
   * hết 30/09) — đúng ca Matterhorn: cập nhật giá KM cho tháng 9 nhưng kỳ cũ phải giữ giá cũ.
   */
  private void stubTwoPromoWindows(String locationId) {
    ProductVariant v =
        ProductVariant.builder()
            .id("v1")
            .sku("S1")
            .productShortcode("X")
            .locationId(locationId)
            .build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("5.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .applyFrom(LocalDateTime.of(2026, 5, 1, 0, 0))
                    .price(new BigDecimal("7.50"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .applyFrom(LocalDateTime.of(2026, 9, 1, 0, 0))
                    .price(new BigDecimal("6.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  /** Header của 2 đợt KM: đợt 01/05 chưa có ngày kết thúc, đợt 01/09 hết 30/09. */
  private void stubTwoPromoHeaders(String locationId) {
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                promoSheetOpen("v1", locationId, LocalDate.of(2026, 5, 1)),
                promoSheet("v1", locationId, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30))));
  }

  /** Header giá KM chưa có ngày kết thúc (KM đang chạy vô thời hạn). */
  private com.leadsgen.accounting.pricing.domain.VariantPriceSheet promoSheetOpen(
      String variantId, String locationId, LocalDate applyFrom) {
    return com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
        .variantId(variantId)
        .locationId(locationId)
        .productShortcode("X")
        .priceSource(PriceSource.PROMOTION)
        .applyFrom(applyFrom.atStartOfDay())
        .build();
  }

  /** Dòng đơn SKU "S1" với ngày thanh toán tuỳ ý — để thử chọn đợt KM theo ngày. */
  private SaleReportRecord lineAt(String orderId, LocalDateTime paymentDate) {
    return SaleReportRecord.builder()
        .orderId(orderId)
        .packageId("P1")
        .shippingSeq("1")
        .sku("S1")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-" + orderId)
        .country("United States")
        .sellerId("A1")
        .paymentDate(paymentDate)
        .sellerPaid(new BigDecimal("5.00"))
        .build();
  }

  private SaleReportRecord lineAtPaid(
      String orderId, LocalDateTime paymentDate, String sellerPaid) {
    return SaleReportRecord.builder()
        .orderId(orderId)
        .packageId("P1")
        .shippingSeq("1")
        .sku("S1")
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-" + orderId)
        .country("United States")
        .sellerId("A1")
        .paymentDate(paymentDate)
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  /**
   * Đúng ca Matterhorn thật: đợt KM CŨ là dữ liệu import TRƯỚC khi bật multi-đợt nên dòng giá KHÔNG
   * có {@code apply_from} (chỉ header có), còn đợt MỚI thì cả dòng giá lẫn header đều có ngày.
   *
   * <p>Dòng giá đợt cũ phải tìm về đợt của mình qua {@code batch_id}. Trước khi sửa, header được
   * gom theo variantId nên variant có 2 header thì đợt sau ghi đè đợt trước → dòng giá cũ bị gán
   * sang đợt MỚI, mất đợt nền, và đơn trước 25/08 tụt về giá xưởng.
   */
  private void stubLegacyPlusNewPromoWindow(String locationId) {
    ProductVariant v =
        ProductVariant.builder()
            .id("v1")
            .sku("S1")
            .productShortcode("X")
            .locationId(locationId)
            .build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("6.75"))
                    .build(),
                // Đợt CŨ: dòng giá KHÔNG có apply_from, chỉ nhận diện được qua batch.
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .price(new BigDecimal("6.00"))
                    .build(),
                // Đợt MỚI: có cả apply_from ở dòng giá.
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(NEW_PROMO_BATCH)
                    .applyFrom(LocalDateTime.of(2026, 8, 25, 0, 0))
                    .price(new BigDecimal("5.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
                    .variantId("v1")
                    .locationId(locationId)
                    .productShortcode("X")
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .build(), // header đợt cũ: KHÔNG có ngày
                com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
                    .variantId("v1")
                    .locationId(locationId)
                    .productShortcode("X")
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(NEW_PROMO_BATCH)
                    .applyFrom(LocalDateTime.of(2026, 8, 25, 0, 0))
                    .applyTo(LocalDateTime.of(2026, 9, 30, 0, 0))
                    .build()));
  }

  /**
   * MỘT lần import CTKM cũ khai "Apply from" RIÊNG cho từng dòng nên một {@code batch_id} mang
   * NHIỀU mốc bắt đầu (batch thật đang có 12 mốc / 12.857 header). Dòng giá cũ (không có {@code
   * apply_from}) phải tra mốc theo (variant, batch): tra theo batch trơn thì mốc của variant sau
   * ghi đè variant trước, dòng giá bị gán sang đợt không tồn tại của variant mình rồi tụt về giá
   * xưởng.
   */
  private void stubOneBatchTwoStarts(String locationId) {
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("v1")
                    .sku("S1")
                    .productShortcode("X")
                    .locationId(locationId)
                    .build(),
                ProductVariant.builder()
                    .id("v2")
                    .sku("S2")
                    .productShortcode("X")
                    .locationId(locationId)
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("6.75"))
                    .build(),
                // Hai dòng giá KM cũ, CÙNG batch, KHÔNG có apply_from.
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .price(new BigDecimal("6.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v2")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .price(new BigDecimal("9.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
    // Cùng batch nhưng hai mốc bắt đầu khác nhau.
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
                    .variantId("v1")
                    .locationId(locationId)
                    .productShortcode("X")
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .applyFrom(LocalDateTime.of(2026, 8, 25, 0, 0))
                    .build(),
                com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
                    .variantId("v2")
                    .locationId(locationId)
                    .productShortcode("X")
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .applyFrom(LocalDateTime.of(2025, 8, 11, 0, 0))
                    .build()));
  }

  /** Đơn 17/08 TRƯỚC đợt KM của chính variant mình (25/08) → giá xưởng, không mượn mốc của v2. */
  @Test
  void mộtBatchNhiềuMốcBắtĐầu_khôngMượnMốcCủaVariantKhác() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 17, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubOneBatchTwoStarts("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("6.75");
  }

  /** Đơn 26/08 (trong đợt của v1) ăn đúng giá KM của v1. */
  @Test
  void mộtBatchNhiềuMốcBắtĐầu_trongĐợtCủaMình_ănGiáKm() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 26, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubOneBatchTwoStarts("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("6.00");
  }

  /**
   * Seller bậc 6 mà variant ĐANG có KM: bậc 6 chỉ có nguồn FACTORY (file KM không khai bậc này) nên
   * phải lấy giá bậc 6 của xưởng, KHÔNG được rơi về STARTER của đợt KM. Rơi về STARTER thì chênh
   * T6→T0 = 0, {@link #tier6Match} không trừ được và cả đơn báo lệch đúng bằng (giá bậc 6 − tier0)
   * × qty — đúng ca 332 đơn tier-6 lệch 3.50/item.
   */
  @Test
  void sellerBậc6_variantCóKm_vẫnDùngGiáBậc6CủaXưởng() {
    // Seller trả theo GIÁ BẬC 6 (12.50) → đơn phải khớp theo cashback tier 6.
    stubPage(
        List.of("O1"), List.of(lineAtPaid("O1", LocalDateTime.of(2026, 8, 18, 10, 0), "12.50")));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubTier6WithPromo("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("9.00"); // base theo tier0 của KM
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-3.50"); // 9.00 − 12.50 (giá bậc 6 xưởng)
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  private void stubTier6WithPromo(String locationId) {
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("v1")
                    .sku("S1")
                    .productShortcode("X")
                    .locationId(locationId)
                    .build()));
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                // Bậc 6 nạp riêng: KHÔNG có ở đợt giá xưởng mới, cũng không có ở file KM.
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.TIER_6)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 6, 1, 0, 0))
                    .price(new BigDecimal("12.50"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 8, 1, 0, 0))
                    .price(new BigDecimal("12.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .price(new BigDecimal("9.00"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
    when(priceSheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.PROMOTION)))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.pricing.domain.VariantPriceSheet.builder()
                    .variantId("v1")
                    .locationId(locationId)
                    .productShortcode("X")
                    .priceSource(PriceSource.PROMOTION)
                    .batchId(OLD_PROMO_BATCH)
                    .build()));
  }

  /**
   * Cột "phiên bản giá" phải chỉ đúng file KM ĐÃ DÙNG cho đơn. Đọc map phẳng theo variant thì
   * variant nhiều đợt khoe batch của đợt nạp trước (file CTKM cũ) trong khi tiền tính theo đợt mới
   * — kế toán lần theo file đó sẽ không thấy con số nào khớp.
   */
  @Test
  void đơnTrongĐợtMới_phiênBảnGiáKmChỉĐúngBatchĐợtMới() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 26, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubLegacyPlusNewPromoWindow("L1");

    LineReconResponse l = service.reconcile(JOB, 0, 20).orders().items().get(0).lines().get(0);

    assertThat(l.tierPrice()).isEqualByComparingTo("5.00"); // giá của đợt mới
    assertThat(l.promotionBatchId()).isEqualTo(NEW_PROMO_BATCH);
  }

  /** Đơn trước đợt mới: phiên bản giá phải là batch của ĐỢT CŨ, không phải batch mới nhất. */
  @Test
  void đơnTrướcĐợtMới_phiênBảnGiáKmChỉĐúngBatchĐợtCũ() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 17, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubLegacyPlusNewPromoWindow("L1");

    LineReconResponse l = service.reconcile(JOB, 0, 20).orders().items().get(0).lines().get(0);

    assertThat(l.tierPrice()).isEqualByComparingTo("6.00");
    assertThat(l.promotionBatchId()).isEqualTo(OLD_PROMO_BATCH);
  }

  /**
   * SALE TAX MỸ của xưởng RVPrint (tag Emory): {@code rate × (base + ship)} với HI 4.5% · MD 6% ·
   * NY 8.54%; bang khác và xưởng khác đều 0. Dùng chung bảng suất với giá vốn tự tính.
   */
  private void stubEmoryOrder(String state, String tag) {
    stubPage(
        List.of("O1"),
        List.of(
            SaleReportRecord.builder()
                .orderId("O1")
                .packageId("P1")
                .shippingSeq("1")
                .sku("S1")
                .qty(1)
                .side("{\"front\":1,\"back\":0,\"other\":0}")
                .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
                .shippingMethod("standard")
                .shippingGroup("G-O1")
                .country("United States")
                .addState(state)
                .sellerId("A1")
                .paymentDate(LocalDateTime.of(2026, 8, 1, 10, 0))
                .sellerPaid(new BigDecimal("10.00"))
                .build()));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", tag)));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("v1")
                    .sku("S1")
                    .productShortcode("X")
                    .locationId("L1")
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("22.66"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantShippingPrice.builder()
                    .variantId("v1")
                    .method(ShippingMethod.STANDARD)
                    .zone("US")
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .firstAmount(new BigDecimal("14.06"))
                    .addingAmount(BigDecimal.ZERO)
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  private BigDecimal emoryTax(String state, String tag) {
    stubEmoryOrder(state, tag);
    return service.reconcile(JOB, 0, 20).orders().items().get(0).taxSelf();
  }

  /** Số của xưởng: (22.66 + 14.06) × 8.54% = 3.14 — cùng công thức mà giá vốn tự tính dùng. */
  @Test
  void saleTaxMỹ_bangNy_thu854PhầnTrăm() {
    assertThat(emoryTax("NY", "Emory")).isEqualByComparingTo("3.14");
  }

  @Test
  void saleTaxMỹ_bangHiVàMd() {
    assertThat(emoryTax("HI", "Emory")).isEqualByComparingTo("1.65"); // 36.72 × 4.5%
  }

  @Test
  void saleTaxMỹ_bangMd() {
    assertThat(emoryTax("MD", "Emory")).isEqualByComparingTo("2.20"); // 36.72 × 6%
  }

  /** Bang ngoài danh sách → không thu. */
  @Test
  void saleTaxMỹ_bangKhác_khôngThu() {
    assertThat(emoryTax("CA", "Emory")).isEqualByComparingTo("0.00");
  }

  /** Xưởng không khai sale tax (cùng bang NY) → không thu. */
  @Test
  void saleTaxMỹ_xưởngKhác_khôngThu() {
    assertThat(emoryTax("NY", "Matterhorn")).isEqualByComparingTo("0.00");
  }

  /**
   * Đơn của CustomCat/RVPrint ship vào EU vẫn chạy nhánh IOSS như mọi xưởng US — sale tax Mỹ chỉ
   * thay số ở đơn ĐI MỸ vào đúng bang có thuế, không đụng nhánh EU.
   */
  @Test
  void đơnEuCủaXưởngCóSaleTax_vẫnTínhIossNhưCũ() {
    SaleReportRecord de =
        SaleReportRecord.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G-O1")
            .country("Germany")
            .sellerId("A1")
            .paymentDate(LocalDateTime.of(2026, 8, 1, 10, 0))
            .sellerPaid(new BigDecimal("10.00"))
            .systemTax(new BigDecimal("6.98")) // report CÓ thuế → bật nhánh VAT/IOSS
            .build();
    stubPage(List.of("O1"), List.of(de));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Barnett")));
    stubEuTax();
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder()
                    .id("v1")
                    .sku("S1")
                    .productShortcode("X")
                    .locationId("L1")
                    .build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .priceSource(PriceSource.FACTORY)
                    .applyFrom(LocalDateTime.of(2026, 1, 1, 0, 0))
                    .price(new BigDecimal("22.66"))
                    .build()));
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("WW");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // IOSS: 19% × base 22.66 = 4.31 — sale tax Mỹ KHÔNG can thiệp vào đơn EU.
    assertThat(o.taxSelf()).isEqualByComparingTo("4.31");
  }

  /** CustomCat (tag Barnett) chỉ thu ở Hawaii, cùng suất 4.5% với RVPrint. */
  @Test
  void saleTaxMỹ_customcatChỉThuỞHawaii() {
    assertThat(emoryTax("HI", "Barnett")).isEqualByComparingTo("1.65"); // 36.72 × 4.5%
    assertThat(emoryTax("NY", "Barnett")).isEqualByComparingTo("0.00");
  }

  private static final UUID OLD_PROMO_BATCH =
      UUID.fromString("35687799-73ab-4f53-baa3-fe04628790b4");
  private static final UUID NEW_PROMO_BATCH =
      UUID.fromString("8b164c2c-1fa7-46c2-992f-94a1fbd96c84");

  /** Đơn 17/08 (trước đợt mới) phải ăn ĐỢT CŨ 6.00, không tụt về giá xưởng 6.75. */
  @Test
  void đợtCũKhôngCóNgàyỞDòngGiá_đơnTrướcĐợtMới_vẫnĂnGiáKmCũ() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 17, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubLegacyPlusNewPromoWindow("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("6.00");
  }

  /** Đơn 26/08 ăn đợt MỚI 5.00. */
  @Test
  void đợtCũKhôngCóNgàyỞDòngGiá_đơnTrongĐợtMới_ănGiáKmMới() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 8, 26, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubLegacyPlusNewPromoWindow("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  /** Sau 30/09 hết KM → giá xưởng 6.75, KHÔNG sống lại đợt cũ 6.00. */
  @Test
  void đợtCũKhôngCóNgàyỞDòngGiá_sauKhiĐợtMớiHết_vềGiáXưởng() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 10, 5, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubLegacyPlusNewPromoWindow("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("6.75");
  }

  /** Đơn tháng 6 phải ăn ĐỢT CŨ (7.50), không bị đợt tháng 9 đè — thứ hiện tại đang mất. */
  @Test
  void twoPromoWindows_orderBeforeNewWindow_usesOldPromoPrice() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 6, 15, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubTwoPromoWindows("L1");
    stubTwoPromoHeaders("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("7.50");
  }

  /** Đơn trong tháng 9 ăn ĐỢT MỚI (6.00). */
  @Test
  void twoPromoWindows_orderInNewWindow_usesNewPromoPrice() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 9, 15, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubTwoPromoWindows("L1");
    stubTwoPromoHeaders("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("6.00");
  }

  /** Sau 30/09 KM hết, KHÔNG quay lại đợt cũ mà về giá xưởng (5.00). */
  @Test
  void twoPromoWindows_orderAfterLastWindow_fallsBackToFactory() {
    stubPage(List.of("O1"), List.of(lineAt("O1", LocalDateTime.of(2026, 10, 5, 10, 0))));
    when(locationRepository.findAll()).thenReturn(List.of(workshopLocation("L1", "Matterhorn")));
    stubTwoPromoWindows("L1");
    stubTwoPromoHeaders("L1");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
  }

  private com.leadsgen.accounting.tax.vat.domain.VatExemptSeller exemptSeller(String id) {
    return com.leadsgen.accounting.tax.vat.domain.VatExemptSeller.builder()
        .id(id)
        .state("approved")
        .build();
  }

  @Test
  void euOrder_inWindow_workshopInEu_sellerNotExempt_vatEuCalculatedWithDiscount() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "1.95", "1.00", "L_EU", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_EU", true)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("1.95");
  }

  @Test
  void euOrder_inWindow_workshopInEu_sellerExempt_vatEuZero() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_EXEMPT", paymentDate, "0.00", "1.00", "L_EU", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_EU", true)));
    when(vatExemptSellerRepository.findByState("approved"))
        .thenReturn(List.of(exemptSeller("A_EXEMPT")));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void euOrder_inWindow_workshopNotInEu_notExemptFromIoss_iossCalculatedWithDiscount() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "1.95", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("1.95");
  }

  @Test
  void euOrder_inWindow_workshopNotInEu_exemptFromIoss_iossZero() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine(
            "O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "0.00", "1.00", "L_US", "IM12345");
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void ukOrder_inWindow_sellerNotExempt_vatUkCalculatedWithDiscount() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine(
            "O-GB", "United Kingdom", "A_NOT_EXEMPT", paymentDate, "2.05", "1.00", "L_US", null);
    stubPage(List.of("O-GB"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("2.05");
  }

  @Test
  void ukOrder_inWindow_sellerExempt_vatUkZero() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-GB", "United Kingdom", "A_EXEMPT", paymentDate, "0.00", "1.00", "L_US", null);
    stubPage(List.of("O-GB"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(vatExemptSellerRepository.findByState("approved"))
        .thenReturn(List.of(exemptSeller("A_EXEMPT")));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void euOrder_outsideWindow_oldFormulaCalculated() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 6, 25, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "1.95", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("1.95");
  }

  @Test
  void donRefundBiReportXoaTrang_congCaThueNhapKhauChuKhongChiVat() {
    // Ca thật: đơn not-processed ship EU, xưởng ngoài EU (Denali), report XOÁ TRẮNG base/ship/tax
    // và chỉ còn refund_amount. Trước đây VAT có ngoại lệ cho ca này nhưng thuế nhập khẩu thì
    // không → đơn thiếu đúng phần thuế nhập khẩu.
    SaleReportRecord line =
        SaleReportRecord.builder()
            .orderId("O-NP-REF")
            .packageId("P1")
            .shippingSeq("1")
            .sku("EUG64000-Black-XL")
            .qty(1)
            .side("{\"front\":1,\"back\":0,\"other\":0}")
            .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
            .shippingMethod("standard")
            .shippingGroup("G-O-NP-REF")
            .country("Germany")
            .sellerId("A26758")
            .locationId("L_US")
            .paymentDate(LocalDateTime.of(2026, 8, 18, 5, 36, 0))
            .sellerPaid(new BigDecimal("26.92"))
            .systemBaseCost(BigDecimal.ZERO)
            .systemShippingFee(BigDecimal.ZERO)
            .systemTax(BigDecimal.ZERO)
            .refundAmount(new BigDecimal("26.92"))
            .status("not proccesed")
            .buyerPaid(BigDecimal.ZERO)
            .build();
    stubPage(List.of("O-NP-REF"), List.of(line));
    stubEuVariant("5.75");
    stubImportTax("vEU", "3.50");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // base 5.50 + ship 5.75 + thuế nhập khẩu 3.50 = 14.75 → IOSS 19% = 2.8025 → 2.80.
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("3.50");
    assertThat(o.taxSelf()).isEqualByComparingTo("6.30"); // 2.80 VAT + 3.50 thuế nhập khẩu
  }

  @Test
  void donKhongRefundMaReportKhongCoTax_vanKhongCongThueNhapKhau() {
    // Cờ dùng chung không được nới rộng sang dòng report bình thường mà cột TAX bằng 0.
    SaleReportRecord line =
        customLine(
            "O-NOTAX",
            "Germany",
            "A_NOT_EXEMPT",
            LocalDateTime.of(2026, 8, 18, 0, 0, 0),
            "0",
            null,
            "L_US",
            null);
    stubPage(List.of("O-NOTAX"), List.of(line));
    stubEuVariant("5.75");
    stubImportTax("vEU", "3.50");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("0.00");
    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
  }

  private void stubImportTax(String variantId, String amount) {
    // loadImportTaxCtx() nạp qua findByDeletedFalse() (KHÔNG lọc calc_type). Stub sai method thì
    // mock
    // trả rỗng và thuế nhập khẩu bị bỏ qua âm thầm — test vẫn xanh dù không tính gì.
    // apply_from là cột NOT NULL: cửa sổ nền = 1/7 (mốc thuế nhập khẩu bắt đầu áp).
    when(variantImportTaxRepository.findByDeletedFalse())
        .thenReturn(List.of(importTaxWindow(variantId, amount, LocalDate.of(2026, 7, 1), null)));
  }

  /** Như {@link #importTaxWindow} nhưng mốc chính xác đến GIỜ (cửa sổ đổi mức giữa ngày). */
  private static VariantImportTax importTaxWindowAt(
      String variantId, String amount, LocalDateTime applyFrom, LocalDateTime applyTo) {
    return VariantImportTax.builder()
        .variantId(variantId)
        .calcType("package")
        .taxEu(new BigDecimal(amount))
        .applyFrom(applyFrom)
        .applyTo(applyTo)
        .deleted(false)
        .build();
  }

  /** 1 cửa sổ thuế nhập khẩu EU của variant: [applyFrom, applyTo] (applyTo null = cửa sổ mở). */
  private static VariantImportTax importTaxWindow(
      String variantId, String amount, LocalDate applyFrom, LocalDate applyTo) {
    return VariantImportTax.builder()
        .variantId(variantId)
        .calcType("package")
        .taxEu(new BigDecimal(amount))
        .applyFrom(applyFrom.atStartOfDay())
        .applyTo(applyTo == null ? null : applyTo.atTime(java.time.LocalTime.MAX))
        .deleted(false)
        .build();
  }

  @Test
  void euOrder_fromJuly11_workshopNotInEu_notExemptFromIoss_iossCalculatedWithImportTaxInBase() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 12, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "2.52", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubImportTax("vEU", "3.00");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // base 5.50 + ship 5.75 - discount 1.00 + importTax 3.00 = base 13.25
    // 13.25 * 0.19 = 2.5175 -> 2.52
    // totalTax = vatLine + taxSurcharge = 2.52 + 3.00 = 5.52
    assertThat(o.taxSelf()).isEqualByComparingTo("5.52");
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("3.00");
  }

  @Test
  void importTax_chonCuaSoTheoNgayThanhToan_donSauNgayDoiGiaAnMucMoi() {
    // 2 cửa sổ của cùng variant: 1/7–10/7 mức 3.00, từ 11/7 mức 5.00. Đơn thanh toán 12/7 phải ăn
    // mức MỚI (5.00) — trước đây bảng thuế chỉ có 1 bản nên đổi mức là sai hết kỳ cũ.
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 12, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "2.90", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(variantImportTaxRepository.findByDeletedFalse())
        .thenReturn(
            List.of(
                importTaxWindow("vEU", "3.00", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)),
                importTaxWindow("vEU", "5.00", LocalDate.of(2026, 7, 11), null)));
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // base 5.50 + ship 5.75 − discount 1.00 + importTax 5.00 = 15.25; ×0.19 = 2.8975 → 2.90
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("5.00");
    assertThat(o.taxSelf()).isEqualByComparingTo("7.90"); // 2.90 VAT + 5.00 thuế nhập khẩu
  }

  @Test
  void importTax_doiMucGiuaNgay_chonCuaSoTheoCaGIO() {
    // 2 cửa sổ CÙNG NGÀY 14/7: mức 3.00 đến 12:00, từ 12:00 là 5.00. Đơn thanh toán 14:00 phải ăn
    // 5.00 — nếu code cắt payment_date về 00:00 ngày đó thì sẽ ra 3.00 (test này đỏ).
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 14, 14, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "2.90", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(variantImportTaxRepository.findByDeletedFalse())
        .thenReturn(
            List.of(
                importTaxWindowAt(
                    "vEU",
                    "3.00",
                    LocalDateTime.of(2026, 7, 14, 0, 0),
                    LocalDateTime.of(2026, 7, 14, 12, 0)),
                importTaxWindowAt("vEU", "5.00", LocalDateTime.of(2026, 7, 14, 12, 0), null)));
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("5.00");
  }

  @Test
  void importTax_donTrongKyCu_vanAnMucCu_duDaCoCuaSoMoi() {
    // Cùng dữ liệu 2 cửa sổ như trên nhưng đơn thanh toán 5/7 → phải giữ mức CŨ 3.00.
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "1.95", "1.00", "L_US", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();
    when(variantImportTaxRepository.findByDeletedFalse())
        .thenReturn(
            List.of(
                importTaxWindow("vEU", "3.00", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10)),
                importTaxWindow("vEU", "5.00", LocalDate.of(2026, 7, 11), null)));
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // Đơn 5/7 nằm TRƯỚC 11/7 nên thuế nhập khẩu 3.00; VAT theo công thức cũ (chưa cộng vào base).
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("3.00");
  }

  @Test
  void euOrder_fromJuly11_workshopInEu_sellerNotExempt_vatCalculatedWithImportTaxInBase() {
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 12, 0, 0, 0);
    SaleReportRecord r =
        customLine("O-DE", "Germany", "A_NOT_EXEMPT", paymentDate, "1.95", "1.00", "L_EU", null);
    stubPage(List.of("O-DE"), List.of(r));
    stubEuVariant("5.75");
    stubImportTax("vEU", "3.00");
    stubEuTax();
    when(locationRepository.findAll()).thenReturn(List.of(location("L_EU", true)));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // Thuế nhập khẩu đi theo VÙNG ĐÍCH + cấu hình tax_eu của variant, KHÔNG theo xưởng: variant có
    // tax_eu thì vẫn cộng dù xưởng ở EU (thực tế variant xưởng EU không cấu hình tax_eu nên bằng
    // 0).
    // Nhánh xưởng EU đi VAT EU (không phải IOSS) nhưng cùng công thức nên ra cùng số.
    // base 5.50 + ship 5.75 - discount 1.00 + importTax 3.00 = base 13.25
    // 13.25 * 0.19 = 2.5175 -> 2.52; totalTax = 2.52 + 3.00 = 5.52
    assertThat(o.taxSelf()).isEqualByComparingTo("5.52");
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("3.00");
  }

  @Test
  void ukOrder_fromJuly11_workshopInUk_sellerNotExempt_vatUkCalculated() {
    // Từ 10/7: VAT UK CHỈ tính khi xưởng thuộc UK VÀ ship đến UK.
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 12, 0, 0, 0);
    SaleReportRecord r =
        customLine(
            "O-GB", "United Kingdom", "A_NOT_EXEMPT", paymentDate, "2.05", "1.00", "L_UK", null);
    stubPage(List.of("O-GB"), List.of(r));
    when(locationRepository.findAll()).thenReturn(List.of(ukLocation("L_UK")));
    stubEuVariant("5.75");
    stubImportTax("vEU", "3.00");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    // UK không chịu thuế nhập khẩu EU -> import tax = 0
    // base 5.50 + ship 5.75 - discount 1.00 = base 10.25
    // 10.25 * 0.20 = 2.05 (totalTax = 2.05)
    assertThat(o.taxSelf()).isEqualByComparingTo("2.05");
    assertThat(o.lines().get(0).taxSurchargeSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void ukOrder_fromJuly11_workshopNotInUk_noVatUkAndNoIoss() {
    // Ship đến UK nhưng xưởng KHÔNG thuộc UK → KHÔNG có VAT UK và KHÔNG có nhánh IOSS (khác EU).
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 12, 0, 0, 0);
    SaleReportRecord r =
        customLine(
            "O-GB", "United Kingdom", "A_NOT_EXEMPT", paymentDate, "2.05", "1.00", "L_US", null);
    stubPage(List.of("O-GB"), List.of(r));
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
  }

  @Test
  void ukOrder_inWindow_workshopNotInUk_giuHanhViCu_vanTinhVatUk() {
    // Nhánh 1/7→10/7 KHÔNG áp rule xưởng UK: chỉ xét ship đến UK như trước.
    LocalDateTime paymentDate = LocalDateTime.of(2026, 7, 5, 0, 0, 0);
    SaleReportRecord r =
        customLine(
            "O-GB", "United Kingdom", "A_NOT_EXEMPT", paymentDate, "2.05", "1.00", "L_US", null);
    stubPage(List.of("O-GB"), List.of(r));
    when(locationRepository.findAll()).thenReturn(List.of(location("L_US", false)));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("2.05");
  }

  @Test
  void importLineCorrections_skipsMatchedOrders() {
    byte[] content = "dummy-content".getBytes();
    LineCorrection c1 =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("10.00"), null, null, null, null, null, null);
    LineCorrection c2 =
        new LineCorrection(
            "O2", "P1", "1", "S1", new BigDecimal("20.00"), null, null, null, null, null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c1, c2));

    OrderReconciliationResult res1 =
        OrderReconciliationResult.builder().orderId("O1").status("MATCHED").sellerTier(1).build();
    OrderReconciliationResult res2 =
        OrderReconciliationResult.builder().orderId("O2").status("MISMATCH").sellerTier(1).build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(res1, res2));

    OrderReconciliationLineResult line2 =
        OrderReconciliationLineResult.builder()
            .orderId("O2")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("15.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line2));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(res2));

    LineCorrectionSummary summary = service.importLineCorrections(JOB, content);

    // Only O2 is active since O1 is MATCHED.
    // 2 total lines in file, 1 line edited (O2 base 15 -> 10), 1 order affected.
    assertThat(summary.rowsInFile()).isEqualTo(2);
    assertThat(summary.linesEdited()).isEqualTo(1);
    assertThat(summary.ordersAffected()).isEqualTo(1);
  }

  /** Dòng chỉ đổi ô Ghi chú (số giữ nguyên như file xuất) vẫn phải lưu ghi chú. */
  @Test
  void importLineCorrections_chiSuaGhiChu_vanLuuGhiChuDongVaDon() {
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1",
            "P1",
            "1",
            "S1",
            new BigDecimal("34.10"), // y nguyên số đang lưu → không phải sửa số
            null,
            null,
            null,
            null,
            null,
            "remake - đã báo xưởng");
    when(correctionParser.parse(content)).thenReturn(List.of(c));
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(0)
            .note("remake")
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));
    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("34.10"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));

    LineCorrectionSummary summary = service.importLineCorrections(JOB, content);

    assertThat(line.getNote()).isEqualTo("remake - đã báo xưởng");
    // Ghi chú mới đã chứa ghi chú cũ của đơn → thay, không nối thành "remake | remake - ...".
    assertThat(order.getNote()).isEqualTo("remake - đã báo xưởng");
    // Chỉ đổi chữ → không đánh dấu sửa tay (đơn vẫn được "đối soát lại theo bảng giá").
    assertThat(line.isManuallyEdited()).isFalse();
    assertThat(summary.linesEdited()).isEqualTo(1);
    assertThat(summary.ordersAffected()).isEqualTo(1);
  }

  /** Đơn đã khớp vẫn nhận ghi chú mới (chỉ chặn sửa số, ghi chú không làm đổi số). */
  @Test
  void importLineCorrections_donDaKhop_vanLuuGhiChu() {
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("99.00"), null, null, null, null, null, "ok");
    when(correctionParser.parse(content)).thenReturn(List.of(c));
    OrderReconciliationResult order =
        OrderReconciliationResult.builder().orderId("O1").status("MATCHED").sellerTier(0).build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));
    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("10.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));

    service.importLineCorrections(JOB, content);

    assertThat(line.getBaseSelf()).isEqualByComparingTo("10.00"); // số của đơn khớp không đổi
    assertThat(line.getNote()).isEqualTo("ok");
    assertThat(order.getNote()).isEqualTo("ok");
  }

  /** Sửa số mà để nguyên ô Ghi chú đã xuất → không lặp ghi chú cũ, chỉ gắn "đã sửa tay" một lần. */
  @Test
  void importLineCorrections_suaSoGiuNguyenGhiChu_khongLapGhiChu() {
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("33.85"), null, null, null, null, null,
            "remake");
    when(correctionParser.parse(content)).thenReturn(List.of(c));
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(0)
            .buyerPaidActual(new BigDecimal("47.31"))
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));
    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("34.10"))
            .shipSelf(new BigDecimal("13.46"))
            .taxSelf(new BigDecimal("0.00"))
            .priced(true)
            .note("remake")
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(order));

    service.importLineCorrections(JOB, content);

    assertThat(line.getBaseSelf()).isEqualByComparingTo("33.85");
    assertThat(line.getNote()).isEqualTo("remake | đã sửa tay");
  }

  /**
   * Dựng lại ca thật A60616-CT-5842995: report ghi base 34.10 nhưng buyer chỉ trả 47.31. Kế toán
   * sửa base xuống 33.85 cho tổng khớp tiền thực thu → phải thành MATCHED. Trước đây
   * componentsMatched vẫn bắt base_self = base_system nên đơn kẹt vĩnh viễn ở MISMATCH: chưa sửa
   * thì lệch tổng, sửa xong thì lệch thành phần.
   */
  @Test
  void importLineCorrections_donSuaTay_khopTongThiMatchedDuLechBaseSoVoiReport() {
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("33.85"), null, null, null, null, null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(0)
            .baseSystem(new BigDecimal("34.10")) // report — CỐ Ý lệch với số sửa tay
            .shipSystem(new BigDecimal("13.46"))
            .taxSystem(new BigDecimal("0.00"))
            .buyerPaidActual(new BigDecimal("47.31"))
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("34.10"))
            .shipSelf(new BigDecimal("13.46"))
            .taxSelf(new BigDecimal("0.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(order));

    service.importLineCorrections(JOB, content);

    assertThat(line.isManuallyEdited()).isTrue();
    assertThat(order.getBaseSelf()).isEqualByComparingTo("33.85"); // vẫn lệch report 34.10
    assertThat(order.getDiff()).isEqualByComparingTo("0.00"); // tổng khớp tiền thực thu
    assertThat(order.getStatus()).isEqualTo("MATCHED");
  }

  @Test
  void importLineCorrections_donSuaTay_vanMismatchKhiTongChuaKhopTienThucThu() {
    // Miễn componentsMatched KHÔNG có nghĩa là sửa tay thì auto khớp: chốt chặn diff ≤ dung sai
    // (tổng tự tính vs tiền THỰC THU) vẫn giữ nguyên.
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("33.85"), null, null, null, null, null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(0)
            .baseSystem(new BigDecimal("34.10"))
            .shipSystem(new BigDecimal("13.46"))
            .taxSystem(new BigDecimal("0.00"))
            .buyerPaidActual(new BigDecimal("50.00")) // thực thu khác hẳn tổng tự tính 47.31
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("34.10"))
            .shipSelf(new BigDecimal("13.46"))
            .taxSelf(new BigDecimal("0.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(order));

    service.importLineCorrections(JOB, content);

    assertThat(order.getDiff()).isEqualByComparingTo("-2.69");
    assertThat(order.getStatus()).isEqualTo("MISMATCH");
  }

  @Test
  void importLineCorrections_suaDiscountTrenDonDaSuaTier_giuNguyenTierDaChon() {
    // Đơn đã sửa tier về 6. Sửa discount = TÍNH LẠI cả đơn; nếu không ép lại tier thì base quay về
    // giá của tier suy theo lịch sử seller (tier cũ) và cờ tierEdited bị xoá.
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", null, null, null, null, new BigDecimal("5.00"), null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .sellerId("A1")
            .status("MISMATCH")
            .sellerTier(6)
            .tierEdited(true)
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("10.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line("O1", "S1", "12.00")));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(tierRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(shippingRepository.findByVariantIdIn(any())).thenReturn(List.of());

    service.importLineCorrections(JOB, content);

    assertThat(order.getSellerTier()).isEqualTo(6); // KHÔNG rớt về tier theo lịch sử
    assertThat(order.isTierEdited()).isTrue(); // cờ sửa tier vẫn còn
    assertThat(line.getDiscountSelf()).isEqualByComparingTo("5.00");
    assertThat(line.isDiscountEdited()).isTrue();
  }

  @Test
  void importLineCorrections_suaDiscountChungVoiBaseTrenCungDonThiBiChan() {
    // Sửa discount = TÍNH LẠI cả đơn; sửa base = GHI ĐÈ số. Trộn chung thì số vừa tính lại bị số
    // sửa tay đắp lên, kết quả không đoán được → chặn ngay, bắt tách 2 lần import.
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1",
            "P1",
            "1",
            "S1",
            new BigDecimal("33.85"),
            null,
            null,
            null,
            new BigDecimal("5.00"),
            null,
            null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    OrderReconciliationResult order =
        OrderReconciliationResult.builder().orderId("O1").status("MISMATCH").sellerTier(0).build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("34.10")) // khác 33.85 → base bị coi là ĐỔI
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    // Report chưa có discount → ô ghi 5.00 là ĐỔI discount.
    when(recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(
            List.of(
                SaleReportRecord.builder()
                    .orderId("O1")
                    .packageId("P1")
                    .shippingSeq("1")
                    .sku("S1")
                    .build()));

    assertThatThrownBy(() -> service.importLineCorrections(JOB, content))
        .isInstanceOf(ReconciliationException.class)
        .hasMessageContaining("Discount");
  }

  @Test
  void importLineCorrections_tier6_matchedWhenGapEqualsCashback() {
    // Bug: bước tính lại sau khi sửa (sửa số/sửa tier/remake) KHÔNG áp rule tier6 → đơn tier 6 có
    // lệch đúng bằng Lệch T6−T0 bị đánh MISMATCH thay vì KHỚP như đơn tier 6 tính tự động.
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("10.00"), null, null, null, null, null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    // buyer_paid_self (theo giá tier0) = 10.00; thực trả 8.00 (giá tier6) → diff = 2.00 = cashback.
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(6)
            .tierDiffT6T0(new BigDecimal("2.00"))
            .buyerPaidActual(new BigDecimal("8.00"))
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("15.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(order));

    service.importLineCorrections(JOB, content);

    assertThat(order.getDiff()).isEqualByComparingTo("2.00");
    assertThat(order.getStatus()).isEqualTo("MATCHED");
    assertThat(order.getNote()).contains("cashback tier 6");
  }

  @Test
  void importLineCorrections_tier6_mismatchWhenResidualRemains() {
    // Lệch còn dư sau khi bù cashback → vẫn MISMATCH (không nới lỏng rule cho đơn tier 6).
    byte[] content = "dummy-content".getBytes();
    LineCorrection c =
        new LineCorrection(
            "O1", "P1", "1", "S1", new BigDecimal("11.00"), null, null, null, null, null, null);
    when(correctionParser.parse(content)).thenReturn(List.of(c));

    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .orderId("O1")
            .status("MISMATCH")
            .sellerTier(6)
            .tierDiffT6T0(new BigDecimal("2.00"))
            .buyerPaidActual(new BigDecimal("8.00"))
            .build();
    when(resultRepository.findByJobIdAndOrderIdIn(any(), any())).thenReturn(List.of(order));

    OrderReconciliationLineResult line =
        OrderReconciliationLineResult.builder()
            .orderId("O1")
            .packageId("P1")
            .shippingSeq("1")
            .sku("S1")
            .baseSelf(new BigDecimal("15.00"))
            .priced(true)
            .build();
    when(lineResultRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(List.of(line));
    when(resultRepository.findByJobId(any())).thenReturn(List.of(order));

    service.importLineCorrections(JOB, content);

    assertThat(order.getDiff()).isEqualByComparingTo("3.00");
    assertThat(order.getStatus()).isEqualTo("MISMATCH");
    assertThat(order.getNote()).doesNotContain("cashback tier 6");
  }

  // ----- Đơn REFUND (report điền refund_amount): phải HIỆN CHÊNH LỆCH để còn sửa được tier -----

  /**
   * Dòng report của đơn REFUND: report ZERO base/ship/tax nhưng seller_paid vẫn giữ nguyên (đúng dữ
   * liệu thật của A36932-CT-5816110).
   */
  private SaleReportRecord refundLine(String sku, String sellerPaid, String refundAmount) {
    return SaleReportRecord.builder()
        .orderId("O1")
        .packageId("P1")
        .shippingSeq("1")
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .status("delivered")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .refundAmount(new BigDecimal(refundAmount))
        .systemBaseCost(BigDecimal.ZERO)
        .systemShippingFee(BigDecimal.ZERO)
        .systemTax(BigDecimal.ZERO)
        .buyerPaid(BigDecimal.ZERO)
        .build();
  }

  /** Giá tier: tier0 = {@code tier0}, tier6 = {@code tier6} (null = không set tier6). */
  private void stubTierPrices(String tier0, String tier6) {
    ProductVariant v = ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(v));
    List<VariantTierPrice> prices = new java.util.ArrayList<>();
    prices.add(
        VariantTierPrice.builder()
            .variantId("v1")
            .tierCode(TierCode.STARTER)
            .price(new BigDecimal(tier0))
            .build());
    if (tier6 != null) {
      prices.add(
          VariantTierPrice.builder()
              .variantId("v1")
              .tierCode(TierCode.TIER_6)
              .price(new BigDecimal(tier6))
              .build());
    }
    when(tierRepository.findByVariantIdIn(any())).thenReturn(prices);
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  @Test
  void reconcile_refund_hienLechChuKhongTuKhop() {
    // Trước đây đơn refund ăn lối tắt "self = seller_paid" → luôn MATCHED diff 0 → kế toán KHÔNG
    // sửa
    // được tier (import file sửa đối soát bỏ qua đơn đã MATCHED). Giờ phải hiện lệch thật:
    // self (tier0) = 9.00 vs seller_paid 12.50 → diff −3.50.
    stubPage(List.of("O1"), List.of(refundLine("S1", "12.50", "12.50")));
    stubTierPrices("9.00", null);

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISMATCH");
    assertThat(o.selfTotal()).isEqualByComparingTo("9.00");
    assertThat(o.diff()).isEqualByComparingTo("-3.50");
    assertThat(o.note()).isEqualTo("đơn refund");
    assertThat(o.sellerPaidOnly()).isTrue();
    assertThat(o.refunded()).isTrue();
  }

  @Test
  void reconcile_refund_khopKhiTongDung_dùKhongCoBaseShipReport() {
    // Report ZERO base/ship/tax khi refund → so TỪNG THÀNH PHẦN sẽ luôn lệch. Chỉ được so TỔNG:
    // self 9.00 = seller_paid 9.00 → KHỚP (nếu component-wise vẫn áp thì test này đỏ).
    stubPage(List.of("O1"), List.of(refundLine("S1", "9.00", "9.00")));
    stubTierPrices("9.00", null);

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
    assertThat(o.note()).isEqualTo("đơn refund");
  }

  @Test
  void reconcile_refund_tier6_khopTheoCashbackVaGiuNhanRefund() {
    // Ca thật A36932-CT-5816110: base tính theo tier0 = 9.00 còn seller trả theo giá tier6 = 12.50
    // (giá tier 6 CAO hơn, seller được cashback sau) → Lệch T6−T0 = 9.00 − 12.50 = −3.50 và diff
    // cũng = −3.50 → dư 0 → KHỚP kèm nhãn cashback, GIỮ nhãn "đơn refund".
    stubPage(List.of("O1"), List.of(refundLine("S1", "12.50", "12.50")));
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                com.leadsgen.accounting.seller.domain.SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    stubTierPrices("9.00", "12.50");

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.selfTotal()).isEqualByComparingTo("9.00");
    assertThat(o.diff()).isEqualByComparingTo("-3.50");
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-3.50");
    assertThat(o.note()).isEqualTo("đơn refund | cashback tier 6");
  }

  // ----- Đơn REFUND ship EU/UK: report ZERO cả 3 cột nên KHÔNG dùng systemTax làm cờ tính VAT
  // -----

  /** Dòng refund của đơn EU/UK: report ZERO base/ship/tax, seller_paid giữ nguyên (A24117). */
  private SaleReportRecord refundEuLine(String country, String sellerPaid) {
    SaleReportRecord r = euLine("O1", country, sellerPaid, "0.00");
    r.setRefundAmount(new BigDecimal(sellerPaid));
    r.setSystemBaseCost(BigDecimal.ZERO);
    r.setSystemShippingFee(BigDecimal.ZERO);
    r.setBuyerPaid(BigDecimal.ZERO);
    return r;
  }

  @Test
  void reconcile_refundUk_reportZero_vanTinhVat() {
    // Ca A24117-CT-5833189: report xoá trắng base/ship/tax nhưng mình VẪN tự tính base 5.50 + ship
    // 5.75 → phải tính nốt VAT UK 20% × 11.25 = 2.25, tổng 13.50 = seller_paid → MATCHED.
    // Trước đây cờ systemTax=0 chặn VAT nên đơn lệch đúng bằng tiền thuế.
    stubPage(List.of("O1"), List.of(refundEuLine("United Kingdom", "13.50")));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("2.25");
    assertThat(o.selfTotal()).isEqualByComparingTo("13.50");
    assertThat(o.diff()).isEqualByComparingTo("0.00");
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.note()).isEqualTo("đơn refund");
  }

  @Test
  void reconcile_refundUs_reportZero_taxVanBang0() {
    // Đơn refund ship US: không có thuế suất → taxRate null → VAT 0, giữ nguyên hành vi cũ.
    stubPage(List.of("O1"), List.of(refundLine("S1", "9.00", "9.00")));
    stubTierPrices("9.00", null);

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void reconcile_refundUk_reportConSoBaseShip_giuCoCu_khongTuThemVat() {
    // Dòng refund nhưng report VẪN còn số (base/ship khác 0) → không phải ca "report xoá trắng",
    // giữ nguyên cờ systemTax: report tax = 0 thì KHÔNG tự tính VAT.
    SaleReportRecord r = refundEuLine("United Kingdom", "11.25");
    r.setSystemBaseCost(new BigDecimal("5.50"));
    r.setSystemShippingFee(new BigDecimal("5.75"));
    stubPage(List.of("O1"), List.of(r));
    stubEuVariant("5.75");
    stubEuTax();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.taxSelf()).isEqualByComparingTo("0.00");
    assertThat(o.selfTotal()).isEqualByComparingTo("11.25");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  // ===== Luật giá riêng seller A27123 (bậc 15, kỳ 9/2026) — xem SellerA27123PriceRule =====

  /**
   * 1 dòng cho test luật riêng. Bắt buộc set {@code id}: {@code SaleReportRecord} so sánh theo id
   * nên nhiều dòng cùng id null sẽ đè nhau trong các map theo dòng (ship, giá).
   */
  private SaleReportRecord tier15Line(
      long id, String sellerId, String sku, int qty, String sellerPaid, LocalDateTime payAt) {
    return SaleReportRecord.builder()
        .id(id)
        .orderId("O1")
        .packageId("P" + id)
        .shippingSeq("1")
        .sku(sku)
        .qty(qty)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-O1-" + id)
        .country("United States")
        .sellerId(sellerId)
        .paymentDate(payAt)
        .sellerPaid(new BigDecimal(sellerPaid))
        .build();
  }

  private void stubTier15History(String sellerId) {
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                SellerTierHistory.builder()
                    .sellerId(sellerId)
                    .tier(15)
                    .effectiveFrom(LocalDateTime.of(2026, 9, 1, 0, 0))
                    .effectiveTo(LocalDateTime.of(2029, 12, 31, 23, 59, 59))
                    .build()));
  }

  /**
   * v1/S1 = short code thoả thuận (USG5000), v2/S2 = short code khác. STARTER 5.00, DIAMOND 10.00.
   */
  private void stubTier15Prices() {
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder().id("v1").sku("S1").productShortcode("USG5000").build(),
                ProductVariant.builder().id("v2").sku("S2").productShortcode("X").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                tier15Price("v1", TierCode.STARTER, "5.00"),
                tier15Price("v1", TierCode.DIAMOND, "10.00"),
                tier15Price("v2", TierCode.STARTER, "5.00"),
                tier15Price("v2", TierCode.DIAMOND, "10.00")));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  private static VariantTierPrice tier15Price(String variantId, TierCode tier, String price) {
    return VariantTierPrice.builder()
        .variantId(variantId)
        .tierCode(tier)
        .price(new BigDecimal(price))
        .build();
  }

  @Test
  void a27123_truoc5Thang9_anGiaDiamondVaKhongCongPhuPhi() {
    // 04/09: đã ở bậc 15 nhưng chưa tới mốc phụ phí → base = giá DIAMOND 10.00, KHÔNG +0.50.
    stubPage(
        List.of("O1"),
        List.of(tier15Line(1L, "A27123", "S1", 1, "10.00", LocalDateTime.of(2026, 9, 4, 23, 59))));
    stubTier15History("A27123");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("10.00");
    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.sellerTier()).isEqualTo(15); // bậc gốc giữ nguyên để hiển thị
    assertThat(o.tierDiffT6T0()).isNull(); // KHÔNG còn bị clamp về bậc 6
  }

  @Test
  void a27123_tu5Thang9_congPhuPhi050ChoMoiSanPhamThuocThoaThuan() {
    // 05/09 00:00 = mốc bắt đầu (biên trong): base = DIAMOND 10.00 + 0.50 = 10.50.
    stubPage(
        List.of("O1"),
        List.of(tier15Line(1L, "A27123", "S1", 1, "10.50", LocalDateTime.of(2026, 9, 5, 0, 0))));
    stubTier15History("A27123");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("10.50");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void a27123_phuPhiTinhTheoSoLuongVaChiChoShortCodeThoaThuan() {
    // 2 dòng cùng đơn: S1 (USG5000, qty 2) = (10.00 + 0.50) × 2 = 21.00; S2 (short code khác,
    // qty 1) = 10.00 → base đơn = 31.00. Chứng minh phụ phí per-item và KHÔNG lan sang mã khác.
    stubPage(
        List.of("O1"),
        List.of(
            tier15Line(1L, "A27123", "S1", 2, "21.00", LocalDateTime.of(2026, 9, 10, 8, 0)),
            tier15Line(2L, "A27123", "S2", 1, "10.00", LocalDateTime.of(2026, 9, 10, 8, 0))));
    stubTier15History("A27123");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("31.00");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void a27123_ngay30Thang9_vanConHieuLuc() {
    // Biên cuối: "đến hết 30/9" → 30/09 23:59 vẫn +0.50.
    stubPage(
        List.of("O1"),
        List.of(tier15Line(1L, "A27123", "S1", 1, "10.50", LocalDateTime.of(2026, 9, 30, 23, 59))));
    stubTier15History("A27123");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("10.50");
    assertThat(o.status()).isEqualTo("MATCHED");
  }

  @Test
  void a27123_tuThang10_hetHieuLucVaKhongConBiClampVeBac6() {
    // 01/10: luật riêng hết hạn → bậc 15 rơi về STARTER (5.00) kèm log WARN, KHÔNG phụ phí và
    // KHÔNG mang chênh T6-T0 rác như thời còn clamp min(tier, 6).
    stubPage(
        List.of("O1"),
        List.of(tier15Line(1L, "A27123", "S1", 1, "5.00", LocalDateTime.of(2026, 10, 1, 0, 0))));
    stubTier15History("A27123");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.tierDiffT6T0()).isNull();
    assertThat(o.note()).isNull();
  }

  @Test
  void sellerKhac_duCoBac15_khongApLuatRiengCuaA27123() {
    // Bậc 15 KHÔNG phải chính sách chung: seller khác lên bậc 15 phải rơi về nhánh mặc định
    // (STARTER), không được ăn giá DIAMOND cũng không được +0.50.
    stubPage(
        List.of("O1"),
        List.of(tier15Line(1L, "A99999", "S1", 1, "5.00", LocalDateTime.of(2026, 9, 10, 8, 0))));
    stubTier15History("A99999");
    stubTier15Prices();

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.baseSelf()).isEqualByComparingTo("5.00");
    assertThat(o.tierDiffT6T0()).isNull();
  }

  // ===== Bậc 6: xưởng gửi giá theo TỪNG ITEM (đơn trộn) =====

  /**
   * 1 dòng bậc 6 CÓ base ở report ({@code systemBaseCost} per-unit) — bằng chứng để biết item đó có
   * được gửi giá bậc 6 hay không. id riêng vì record so sánh theo id.
   */
  private SaleReportRecord tier6Line(long id, String sku, String reportBase, String sellerPaid) {
    return SaleReportRecord.builder()
        .id(id)
        .orderId("O1")
        .packageId("P1")
        .shippingSeq(String.valueOf(id))
        .sku(sku)
        .qty(1)
        .side("{\"front\":1,\"back\":0,\"other\":0}")
        .addons("{\"PRIORITY\":false,\"SCAN_LABEL\":false}")
        .shippingMethod("standard")
        .shippingGroup("G-O1")
        .country("United States")
        .sellerId("A1")
        .paymentDate(LocalDateTime.of(2026, 6, 5, 0, 0, 0))
        .sellerPaid(new BigDecimal(sellerPaid))
        .systemBaseCost(new BigDecimal(reportBase))
        .systemShippingFee(BigDecimal.ZERO)
        .systemTax(BigDecimal.ZERO)
        .build();
  }

  /** Seller bậc 6; 3 variant S1/S2/S3 đều có giá tier0 10.00 (không phí in, không giá ship). */
  private void stubTier6Order(List<SaleReportRecord> lines) {
    stubPage(List.of("O1"), lines);
    when(tierHistoryRepository.findBySellerIdInAndDeletedFalse(any()))
        .thenReturn(
            List.of(
                SellerTierHistory.builder()
                    .sellerId("A1")
                    .tier(6)
                    .effectiveFrom(LocalDateTime.MIN)
                    .effectiveTo(LocalDateTime.MAX)
                    .build()));
    when(variantRepository.findBySkuIn(any()))
        .thenReturn(
            List.of(
                ProductVariant.builder().id("v1").sku("S1").productShortcode("X").build(),
                ProductVariant.builder().id("v2").sku("S2").productShortcode("X").build(),
                ProductVariant.builder().id("v3").sku("S3").productShortcode("X").build()));
    when(tierRepository.findByVariantIdIn(any()))
        .thenReturn(
            List.of(
                VariantTierPrice.builder()
                    .variantId("v1")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v2")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build(),
                VariantTierPrice.builder()
                    .variantId("v3")
                    .tierCode(TierCode.STARTER)
                    .price(new BigDecimal("10.00"))
                    .build()));
    when(zoneResolver.resolve(any(), anyString(), any(), any())).thenReturn("US");
  }

  /**
   * Ca thật A36124-CT-5881556: đơn 3 item của seller bậc 6, item 1 ăn giá tier0 (report 10.00) còn
   * item 2-3 được gửi giá bậc 6 (report 13.50 = 10.00 + 3.50). Trước đây cashback tính theo TIỀM
   * NĂNG cả đơn (3 × 3.50 = 10.50) nên diff −7.00 nằm giữa 2 điểm khớp → báo "lệch: 3.50" oan. Nay
   * cashback lấy đúng 2 item đã gửi giá (−7.00) → KHỚP.
   */
  @Test
  void tier6_donTron_motSoItemGuiGia_thiKhopTheoCashbackCuaDungCacItemDo() {
    stubTier6Order(
        List.of(
            tier6Line(1L, "S1", "10.00", "10.00"),
            tier6Line(2L, "S2", "13.50", "13.50"),
            tier6Line(3L, "S3", "13.50", "13.50")));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.note()).isEqualTo("cashback tier 6");
    assertThat(o.baseSelf()).isEqualByComparingTo("30.00"); // 3 × tier0
    assertThat(o.diff()).isEqualByComparingTo("-7.00");
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-7.00"); // 2 item, KHÔNG phải 10.50
    // Chênh T6-T0 chỉ nằm ở đúng những dòng đã gửi giá.
    assertThat(o.lines().get(0).tierDiffT6T0()).isNull();
    assertThat(o.lines().get(1).tierDiffT6T0()).isEqualByComparingTo("-3.50");
    assertThat(o.lines().get(2).tierDiffT6T0()).isEqualByComparingTo("-3.50");
  }

  /**
   * Đơn trộn mà phần dư KHÔNG về 0 thì vẫn phải báo lệch — mức lệch so với cashback THỰC của các
   * item đã gửi giá, không phải so với tiềm năng cả đơn.
   */
  @Test
  void tier6_donTron_conLechThat_thiVanBaoLech() {
    stubTier6Order(
        List.of(
            tier6Line(1L, "S1", "10.00", "10.00"),
            tier6Line(2L, "S2", "13.50", "13.50"),
            tier6Line(3L, "S3", "13.50", "14.50"))); // xưởng thu quá 1.00

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MISMATCH");
    assertThat(o.diff()).isEqualByComparingTo("-8.00");
    assertThat(o.note()).isEqualTo("lệch: -1.00");
  }

  /** Mọi item đều gửi giá → cashback = tiềm năng cả đơn, y như hành vi cũ. */
  @Test
  void tier6_moiItemGuiGia_giuNguyenHanhViCu() {
    stubTier6Order(
        List.of(
            tier6Line(1L, "S1", "13.50", "13.50"),
            tier6Line(2L, "S2", "13.50", "13.50"),
            tier6Line(3L, "S3", "13.50", "13.50")));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.note()).isEqualTo("cashback tier 6");
    assertThat(o.tierDiffT6T0()).isEqualByComparingTo("-10.50");
  }

  /** Không item nào gửi giá → khớp thường ở điểm diff ≈ 0, không note, không phồng cột T6-T0. */
  @Test
  void tier6_khongItemNaoGuiGia_khopThuongKhongNote() {
    stubTier6Order(
        List.of(
            tier6Line(1L, "S1", "10.00", "10.00"),
            tier6Line(2L, "S2", "10.00", "10.00"),
            tier6Line(3L, "S3", "10.00", "10.00")));

    OrderReconResponse o = service.reconcile(JOB, 0, 20).orders().items().get(0);

    assertThat(o.status()).isEqualTo("MATCHED");
    assertThat(o.note()).isNull();
    assertThat(o.tierDiffT6T0()).isNull();
    assertThat(o.lines()).allSatisfy(l -> assertThat(l.tierDiffT6T0()).isNull());
  }
}
