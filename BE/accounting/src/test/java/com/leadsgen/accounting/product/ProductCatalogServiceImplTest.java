package com.leadsgen.accounting.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.product.dto.ProductCatalogPageResponse;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceImplTest {

  @Mock private ProductRepository productRepository;
  @Mock private ProductVariantRepository variantRepository;
  @Mock private LocationRepository locationRepository;
  @Mock private VariantTierPriceRepository tierRepository;
  @Mock private VariantSideFeeRepository sideFeeRepository;
  @Mock private VariantAddonFeeRepository addonRepository;
  @Mock private VariantShippingPriceRepository shippingRepository;
  @Mock private VariantPriceSheetRepository sheetRepository;

  @InjectMocks private ProductCatalogServiceImpl service;

  @BeforeEach
  void emptyByDefault() {
    lenient()
        .when(sideFeeRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of());
    lenient()
        .when(addonRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of());
  }

  @Test
  void summaryGomTheoSizeLocation_AllColor_kemGia() {
    Product p =
        Product.builder()
            .shortcode("USG5000")
            .name("Gildan 5000")
            .category("Printed Apparel")
            .build();
    when(productRepository.search(isNull(), anyCollection(), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 20), 1));
    // 2 màu cùng (shortcode, size S, location loc1) → 1 dòng summary "All color"
    ProductVariant black = variant("v-black", "USG5000", "loc1", "S", "Black");
    ProductVariant white = variant("v-white", "USG5000", "loc1", "S", "White");
    when(variantRepository.findByProductShortcodeIn(anyCollection()))
        .thenReturn(List.of(black, white));
    when(locationRepository.findAllById(anyCollection())).thenReturn(List.of(loc("loc1", "TSC")));
    // giá gắn ở variant đại diện (black được sort trước White)
    when(tierRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(tier("v-black", TierCode.STARTER, "6.75")));
    when(shippingRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(ship("v-black", ShippingMethod.STANDARD, "US_STATE", "7.99", "1.50")));

    ProductCatalogPageResponse res =
        service.listCatalog(0, 20, null, null, PriceSource.FACTORY, null);

    assertThat(res.totalElements()).isEqualTo(1);
    assertThat(res.items()).hasSize(1);
    var group = res.items().get(0);
    assertThat(group.shortcode()).isEqualTo("USG5000");
    assertThat(group.rows()).hasSize(1);
    var row = group.rows().get(0);
    assertThat(row.size()).isEqualTo("S");
    assertThat(row.color()).isEqualTo("All color");
    assertThat(row.location()).isEqualTo("TSC");
    assertThat(row.sku()).isNull();
    assertThat(row.prices().tiers()).containsEntry("STARTER", new BigDecimal("6.75"));
    assertThat(row.prices().shipping()).containsKey("STANDARD_US_STATE");
    assertThat(row.prices().shipping().get("STANDARD_US_STATE").first())
        .isEqualByComparingTo("7.99");
    // Cột SHIP chỉ gồm zone CÓ giá trong tập đang lọc (không union toàn DB).
    assertThat(res.columns().shipping()).containsExactly("STANDARD_US_STATE");
  }

  @Test
  void productKhongCoVariant_rowsRong() {
    Product p = Product.builder().shortcode("EMPTY").name("Chưa import giá").build();
    when(productRepository.search(isNull(), anyCollection(), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 20), 1));
    when(variantRepository.findByProductShortcodeIn(anyCollection())).thenReturn(List.of());

    ProductCatalogPageResponse res =
        service.listCatalog(0, 20, null, null, PriceSource.FACTORY, null);

    assertThat(res.items()).hasSize(1);
    assertThat(res.items().get(0).rows()).isEmpty();
  }

  private static ProductVariant variant(
      String id, String shortcode, String locationId, String size, String color) {
    return ProductVariant.builder()
        .id(id)
        .productShortcode(shortcode)
        .locationId(locationId)
        .sku(shortcode + "-" + color + "-" + size)
        .sizeName(size)
        .colorName(color)
        .build();
  }

  private static Location loc(String id, String name) {
    Location l = new Location();
    l.setId(id);
    l.setName(name);
    return l;
  }

  private static VariantTierPrice tier(String variantId, TierCode code, String price) {
    VariantTierPrice t = new VariantTierPrice();
    t.setVariantId(variantId);
    t.setTierCode(code);
    t.setPrice(new BigDecimal(price));
    return t;
  }

  private static VariantShippingPrice ship(
      String variantId, ShippingMethod method, String zone, String first, String adding) {
    VariantShippingPrice s = new VariantShippingPrice();
    s.setVariantId(variantId);
    s.setMethod(method);
    s.setZone(zone);
    s.setFirstAmount(new BigDecimal(first));
    s.setAddingAmount(new BigDecimal(adding));
    return s;
  }
}
