package com.leadsgen.accounting.pricing.merged;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.ShippingZoneMemberRepository;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.pricing.merged.dto.MergedImportResultResponse;
import com.leadsgen.accounting.pricing.merged.parse.MergedPriceParser;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MergedPriceImportServiceImplTest {

  @Mock private ProductRepository productRepository;
  @Mock private ProductVariantRepository variantRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private VariantPriceSheetRepository sheetRepository;
  @Mock private VariantTierPriceRepository tierRepository;
  @Mock private VariantSideFeeRepository sideFeeRepository;
  @Mock private VariantAddonFeeRepository addonRepository;
  @Mock private VariantShippingPriceRepository shippingRepository;
  @Mock private ShippingZoneMemberRepository zoneMemberRepository;
  @Mock private EntityManager entityManager;
  @Mock private PlatformTransactionManager txManager;

  private static final String HEADER =
      ",,,,,,,,\n"
          + ",,,,,Standard,,,\n"
          + "SKU,Product name,Color,Size,Starter,GB Shipping Fee,GB Addition Shipping Fee,"
          + "Shipping Group,location\n";

  private MergedPriceImportServiceImpl service() {
    when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    return new MergedPriceImportServiceImpl(
        new MergedPriceParser(),
        productRepository,
        variantRepository,
        locationRepository,
        sheetRepository,
        tierRepository,
        sideFeeRepository,
        addonRepository,
        shippingRepository,
        zoneMemberRepository,
        entityManager,
        txManager);
  }

  private byte[] csv(String dataRow) {
    return (HEADER + dataRow + "\n").getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void newSku_createsProductAndVariant_andWritesMergedPrices() {
    when(locationRepository.findByTagIgnoreCase("rocky"))
        .thenReturn(
            List.of(Location.builder().id("L1").name("Print Logistics").tag("Rocky").build()));
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of());
    when(sheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.MERGED)))
        .thenReturn(List.of());
    when(productRepository.findByShortcode("NEWSKU")).thenReturn(List.of());
    when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
    when(variantRepository.save(any(ProductVariant.class))).thenAnswer(i -> i.getArgument(0));
    when(sheetRepository.findByVariantIdAndPriceSource(anyString(), eq(PriceSource.MERGED)))
        .thenReturn(Optional.empty());

    MergedImportResultResponse res =
        service()
            .importMergedPriceSheet(
                csv("NEWSKU,Mug,Black,11oz,5.00,6.75,2.99,BGP-1,rocky"),
                "15.04.25.csv",
                LocalDate.of(2025, 4, 15));

    assertThat(res.variantsCreated()).isEqualTo(1);
    assertThat(res.variantsPriced()).isEqualTo(1);
    assertThat(res.variantsSkippedOlder()).isZero();

    ArgumentCaptor<Product> pc = ArgumentCaptor.forClass(Product.class);
    verify(productRepository).save(pc.capture());
    assertThat(pc.getValue().getShortcode()).isEqualTo("NEWSKU");
    assertThat(pc.getValue().getName()).isEqualTo("Mug");

    ArgumentCaptor<ProductVariant> vc = ArgumentCaptor.forClass(ProductVariant.class);
    verify(variantRepository).save(vc.capture());
    assertThat(vc.getValue().getLocationId()).isEqualTo("L1");

    ArgumentCaptor<VariantTierPrice> tc = ArgumentCaptor.forClass(VariantTierPrice.class);
    verify(tierRepository).save(tc.capture());
    assertThat(tc.getValue().getPriceSource()).isEqualTo(PriceSource.MERGED);
    assertThat(tc.getValue().getTierCode()).isEqualTo(TierCode.STARTER);
    assertThat(tc.getValue().getPrice()).isEqualByComparingTo("5.00");
  }

  @Test
  void existingSku_newerDateVersion_skipsUpdate() {
    // SKU ABC đã có giá MERGED date 2025-04-15; import file cũ hơn (2025-02-06) → KHÔNG ghi đè.
    ProductVariant existing =
        ProductVariant.builder().id("v1").sku("ABC").productShortcode("ABC").build();
    when(variantRepository.findBySkuIn(any())).thenReturn(List.of(existing));
    when(sheetRepository.findByVariantIdInAndPriceSource(any(), eq(PriceSource.MERGED)))
        .thenReturn(
            List.of(
                VariantPriceSheet.builder()
                    .variantId("v1")
                    .priceSource(PriceSource.MERGED)
                    .dateVersion(LocalDate.of(2025, 4, 15))
                    .build()));
    when(locationRepository.findByTagIgnoreCase(anyString())).thenReturn(List.of());

    MergedImportResultResponse res =
        service()
            .importMergedPriceSheet(
                csv("ABC,Mug,Black,11oz,5.00,6.75,2.99,BGP-1,rocky"),
                "06.02.25.csv",
                LocalDate.of(2025, 2, 6));

    assertThat(res.variantsSkippedOlder()).isEqualTo(1);
    assertThat(res.variantsPriced()).isZero();
    verify(tierRepository, never()).save(any());
    verify(sheetRepository, never()).save(any());
  }
}
