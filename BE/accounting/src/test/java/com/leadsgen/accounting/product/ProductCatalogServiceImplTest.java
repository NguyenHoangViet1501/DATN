package com.leadsgen.accounting.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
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
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.product.dto.ProductCatalogPageResponse;
import com.leadsgen.accounting.product.dto.ProductRowResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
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

  /**
   * Dòng giá KM import TRƯỚC khi bật nhiều đợt: chỉ header có ngày, dòng giá {@code apply_from =
   * null} — phải nhận về đợt của mình qua {@code batch_id}, nếu không cả bảng giá KM mất giá (FE
   * chỉ còn cột "Ngày KM").
   */
  @Test
  void giáKmCũKhôngCóApplyFrom_vẫnHiệnGiáTheoBatchCủaHeader() {
    UUID batch = UUID.randomUUID();
    LocalDateTime from = LocalDateTime.of(2026, 8, 25, 0, 0);
    promoProduct();
    when(sheetRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(sheet("v-black", from, LocalDateTime.of(2026, 9, 30, 0, 0), batch)));
    when(tierRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(promoTier("v-black", "5.50", null, batch)));

    var row =
        service
            .listCatalog(0, 20, null, null, PriceSource.PROMOTION, LocalDate.of(2026, 9, 1))
            .items()
            .get(0)
            .rows()
            .get(0);

    assertThat(row.prices().tiers()).containsEntry("STARTER", new BigDecimal("5.50"));
    assertThat(row.applyFrom()).isEqualTo(LocalDate.of(2026, 8, 25));
  }

  /** Đợt mới ra đời: dòng của đợt cũ (batch cũ) bị ẩn, chỉ còn giá đợt đang hiệu lực. */
  @Test
  void haiĐợtKm_chỉHiệnGiáCủaĐợtHiệuLựcVàoNgàyXem() {
    UUID oldBatch = UUID.randomUUID();
    UUID newBatch = UUID.randomUUID();
    LocalDateTime newFrom = LocalDateTime.of(2026, 8, 25, 0, 0);
    promoProduct();
    when(sheetRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(
            List.of(
                sheet("v-black", null, null, oldBatch),
                sheet("v-black", newFrom, LocalDateTime.of(2026, 9, 30, 0, 0), newBatch)));
    when(tierRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(
            List.of(
                promoTier("v-black", "9.99", null, oldBatch),
                promoTier("v-black", "5.50", newFrom, newBatch)));

    var prices =
        service
            .listCatalog(0, 20, null, null, PriceSource.PROMOTION, LocalDate.of(2026, 9, 1))
            .items()
            .get(0)
            .rows()
            .get(0)
            .prices();

    assertThat(prices.tiers()).containsEntry("STARTER", new BigDecimal("5.50"));

    // Xem ngày 20/08 (trước đợt mới) → về đúng giá đợt cũ.
    var before =
        service
            .listCatalog(0, 20, null, null, PriceSource.PROMOTION, LocalDate.of(2026, 8, 20))
            .items()
            .get(0)
            .rows()
            .get(0)
            .prices();
    assertThat(before.tiers()).containsEntry("STARTER", new BigDecimal("9.99"));
  }

  /** KM đã hết hạn: bảng tra cứu vẫn cho xem giá đợt mới nhất (cột "Ngày KM" nói rõ đã hết). */
  @Test
  void kmHếtHạn_vẫnHiệnGiáĐợtMớiNhấtĐểTraCứu() {
    UUID batch = UUID.randomUUID();
    LocalDateTime from = LocalDateTime.of(2026, 8, 25, 0, 0);
    promoProduct();
    when(sheetRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(sheet("v-black", from, LocalDateTime.of(2026, 9, 30, 0, 0), batch)));
    when(tierRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of(promoTier("v-black", "5.50", from, batch)));

    var row =
        service
            .listCatalog(0, 20, null, null, PriceSource.PROMOTION, LocalDate.of(2026, 12, 1))
            .items()
            .get(0)
            .rows()
            .get(0);

    assertThat(row.prices().tiers()).containsEntry("STARTER", new BigDecimal("5.50"));
    assertThat(row.applyTo()).isEqualTo(LocalDate.of(2026, 9, 30));
  }

  /**
   * MỘT batch import cũ chứa NHIỀU mốc bắt đầu (mỗi dòng file CTKM khai "Apply from" riêng) → mốc
   * phải tra theo (variant, batch). Khoá theo batch trơn thì variant sau ghi đè variant trước: dòng
   * summary (variant đại diện) mất giá trong khi xem chi tiết từng SKU vẫn có giá.
   */
  @Test
  void mộtBatchNhiềuMốcBắtĐầu_mọiVariantVẫnGiữGiáCủaMìnhh() {
    UUID batch = UUID.randomUUID();
    LocalDateTime early = LocalDateTime.of(2025, 8, 11, 0, 0);
    LocalDateTime late = LocalDateTime.of(2026, 8, 25, 0, 0);
    promoProduct("v-black", "v-white");
    when(sheetRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(
            List.of(sheet("v-black", early, null, batch), sheet("v-white", late, null, batch)));
    when(tierRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(
            List.of(
                promoTier("v-black", "5.50", null, batch),
                promoTier("v-white", "6.50", null, batch)));

    List<ProductRowResponse> rows =
        service.variantsForRow(
            "USG5000", "S", "loc1", PriceSource.PROMOTION, LocalDate.of(2026, 9, 1));

    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).prices().tiers()).containsEntry("STARTER", new BigDecimal("5.50"));
    assertThat(rows.get(1).prices().tiers()).containsEntry("STARTER", new BigDecimal("6.50"));
  }

  private void promoProduct() {
    Product p = Product.builder().shortcode("USG5000").name("Gildan 5000").build();
    // Tab KM chỉ liệt kê product CÓ giá KM → đi qua searchInShortcodes, không phải search.
    when(sheetRepository.findShortcodesByPriceSource(PriceSource.PROMOTION))
        .thenReturn(List.of("USG5000"));
    when(productRepository.searchInShortcodes(
            isNull(), anyCollection(), anyCollection(), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 20), 1));
    when(variantRepository.findByProductShortcodeIn(anyCollection()))
        .thenReturn(List.of(variant("v-black", "USG5000", "loc1", "S", "Black")));
    when(locationRepository.findAllById(anyCollection())).thenReturn(List.of(loc("loc1", "TSC")));
    when(sheetRepository.findVariantIdsByPriceSourceAndVariantIdIn(any(), anyCollection()))
        .thenReturn(List.of("v-black"));
    lenient()
        .when(shippingRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of());
  }

  /** Dựng nhiều variant cho màn XEM CHI TIẾT SKU (variantsForRow). */
  private void promoProduct(String... variantIds) {
    List<ProductVariant> variants =
        java.util.Arrays.stream(variantIds)
            .map(id -> variant(id, "USG5000", "loc1", "S", id))
            .toList();
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationId(
            anyString(), anyString(), anyString()))
        .thenReturn(variants);
    when(sheetRepository.findVariantIdsByPriceSourceAndVariantIdIn(any(), anyCollection()))
        .thenReturn(List.of(variantIds));
    when(locationRepository.findAllById(anyCollection())).thenReturn(List.of(loc("loc1", "TSC")));
    lenient()
        .when(shippingRepository.findByVariantIdInAndPriceSource(anyCollection(), any()))
        .thenReturn(List.of());
  }

  private static VariantPriceSheet sheet(
      String variantId, LocalDateTime from, LocalDateTime to, UUID batchId) {
    return VariantPriceSheet.builder()
        .variantId(variantId)
        .productShortcode("USG5000")
        .priceSource(PriceSource.PROMOTION)
        .applyFrom(from)
        .applyTo(to)
        .batchId(batchId)
        .build();
  }

  private static VariantTierPrice promoTier(
      String variantId, String price, LocalDateTime applyFrom, UUID batchId) {
    VariantTierPrice t = tier(variantId, TierCode.STARTER, price);
    t.setApplyFrom(applyFrom);
    t.setBatchId(batchId);
    return t;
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
