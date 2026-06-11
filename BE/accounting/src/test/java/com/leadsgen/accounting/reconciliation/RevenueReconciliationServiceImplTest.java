package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.reconciliation.dto.OrderReconResponse;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.salereport.SaleReportRecordRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportRecord;
import com.leadsgen.accounting.seller.SellerTierHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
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
  @InjectMocks private RevenueReconciliationServiceImpl service;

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

  private void stubPage(List<String> orderIds, List<SaleReportRecord> records) {
    Page<String> page = new PageImpl<>(orderIds, PageRequest.of(0, 20), orderIds.size());
    when(recordRepository.findDistinctOrderIdsByImportJobId(any(), any())).thenReturn(page);
    when(recordRepository.findByImportJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(
            any(), any()))
        .thenReturn(records);
    when(recordRepository.revenueByDay(any())).thenReturn(List.of());
    when(tierHistoryRepository.findBySellerIdIn(any())).thenReturn(List.of());
    when(sideFeeRepository.findByVariantIdIn(any())).thenReturn(List.of());
    when(addonRepository.findByVariantIdIn(any())).thenReturn(List.of());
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
}
