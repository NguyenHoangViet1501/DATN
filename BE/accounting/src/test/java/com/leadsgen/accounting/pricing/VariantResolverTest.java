package com.leadsgen.accounting.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.pricing.parse.ParsedPriceRow;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VariantResolverTest {

  private static final String LOC = "feeiFVNPgjmnzB8I";
  private static final List<String> LOCS = List.of(LOC);

  @Mock private ProductRepository productRepository;
  @Mock private ProductVariantRepository variantRepository;
  @InjectMocks private VariantResolver resolver;

  private ImportStats stats;

  @BeforeEach
  void setUp() {
    stats = new ImportStats();
  }

  private ParsedPriceRow row(String shortcode, String size, String color) {
    return new ParsedPriceRow(
        1,
        "Printed Apparel",
        "Unisex T-Shirt",
        List.of(size),
        color,
        shortcode,
        "Matterhorn",
        null,
        null,
        null,
        null,
        Map.of(),
        Map.of(),
        List.of(),
        List.of());
  }

  @Test
  void allColor_fansOutToExistingVariants_noCreation() {
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn("USG5000", "S", LOCS))
        .thenReturn(
            List.of(
                variant("v1", "USG5000", "S", "Black"), variant("v2", "USG5000", "S", "White")));

    List<ProductVariant> result =
        resolver.resolve(row("USG5000", "S", "All color"), LOCS, LOC, Map.of(), stats);

    assertThat(result).hasSize(2);
    verify(variantRepository, never()).save(any());
    assertThat(stats.variantsCreated()).isZero();
  }

  @Test
  void allColor_missingSize_copiesColorsFromFullestSize() {
    // XS chưa có; shortcode đã có size L (2 màu) và S (1 màu) → copy từ L (đầy đủ nhất)
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn("USNL3600", "XS", LOCS))
        .thenReturn(List.of());
    when(variantRepository.findByProductShortcodeAndLocationIdIn("USNL3600", LOCS))
        .thenReturn(
            List.of(
                variantSku("v1", "USNL3600", "L", "Black", "USTNL3600-Black-L"),
                variantSku("v2", "USNL3600", "L", "White", "USTNL3600-White-L"),
                variantSku("v3", "USNL3600", "S", "Black", "USTNL3600-Black-S")));
    when(productRepository.findByShortcode("USNL3600"))
        .thenReturn(List.of(Product.builder().shortcode("USNL3600").name("x").build()));

    List<ProductVariant> result =
        resolver.resolve(row("USNL3600", "XS", "All color"), LOCS, LOC, Map.of(), stats);

    assertThat(result).hasSize(2);
    assertThat(result).allMatch(v -> "XS".equals(v.getSizeName()));
    assertThat(result)
        .extracting(ProductVariant::getColorName)
        .containsExactlyInAnyOrder("Black", "White");
    assertThat(result)
        .extracting(ProductVariant::getSku)
        .contains("USTNL3600-Black-XS", "USTNL3600-White-XS");
    assertThat(stats.variantsCreated()).isEqualTo(2);
    assertThat(stats.productsCreated()).isZero();
  }

  @Test
  void allColor_noData_createsProductAndNullColorVariant() {
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn(
            "USCFP", "One Size", LOCS))
        .thenReturn(List.of());
    when(variantRepository.findByProductShortcodeAndLocationIdIn("USCFP", LOCS))
        .thenReturn(List.of());
    when(productRepository.findByShortcode("USCFP")).thenReturn(List.of());

    List<ProductVariant> result =
        resolver.resolve(row("USCFP", "One Size", "All color"), LOCS, LOC, Map.of(), stats);

    assertThat(result).hasSize(1);
    assertThat(result.get(0).getColorName()).isNull();
    assertThat(result.get(0).getLocationId()).isEqualTo(LOC);
    verify(productRepository).save(any(Product.class));
    assertThat(stats.productsCreated()).isEqualTo(1);
    assertThat(stats.variantsCreated()).isEqualTo(1);
    assertThat(stats.rowsSkipped()).isZero();
  }

  @Test
  void specificColor_existing_returnsIt() {
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn("USG5000", "M", LOCS))
        .thenReturn(List.of(variant("v9", "USG5000", "M", "Black")));

    List<ProductVariant> result =
        resolver.resolve(row("USG5000", "M", "Black"), LOCS, LOC, Map.of(), stats);

    assertThat(result).hasSize(1);
    verify(variantRepository, never()).save(any());
  }

  @Test
  void specificColor_matchesBySkuSegment_whenColorNameDiffers() {
    // File ghi "Forest Green"; DB colorName lệch ("Forest") nhưng SKU mã hoá "ForestGreen".
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn("USG5000B", "S", LOCS))
        .thenReturn(
            List.of(variantSku("v1", "USG5000B", "S", "Forest", "USAPG5000B-ForestGreen-S")));

    List<ProductVariant> result =
        resolver.resolve(row("USG5000B", "S", "Forest Green"), LOCS, LOC, Map.of(), stats);

    assertThat(result).extracting(ProductVariant::getId).containsExactly("v1");
    verify(variantRepository, never()).save(any());
    assertThat(stats.variantsCreated()).isZero();
  }

  @Test
  void specificColor_noData_createsProductAndVariant() {
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn(
            eq("USCB"), eq("One Size"), eq(LOCS)))
        .thenReturn(List.of());
    when(variantRepository.findByProductShortcodeAndLocationIdIn("USCB", LOCS))
        .thenReturn(List.of());
    when(productRepository.findByShortcode("USCB")).thenReturn(List.of());

    List<ProductVariant> result =
        resolver.resolve(row("USCB", "One Size", "Black"), LOCS, LOC, Map.of(), stats);

    assertThat(result).hasSize(1);
    assertThat(result.get(0).getProductShortcode()).isEqualTo("USCB");
    assertThat(result.get(0).getColorName()).isEqualTo("Black");
    verify(productRepository).save(any(Product.class));
    verify(variantRepository).save(any(ProductVariant.class));
    assertThat(stats.productsCreated()).isEqualTo(1);
    assertThat(stats.variantsCreated()).isEqualTo(1);
  }

  @Test
  void restColor_fansOutToUnlistedColorsOnly_noCreation() {
    // Black/White đã liệt kê → "The rest color" chỉ phủ Gold + Forest (SKU "ForestGreen").
    Map<String, Set<String>> explicit = Map.of("USG5000B|S", Set.of("black", "white"));
    when(variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn("USG5000B", "S", LOCS))
        .thenReturn(
            List.of(
                variantSku("v1", "USG5000B", "S", "Black", "USAPG5000B-Black-S"),
                variantSku("v2", "USG5000B", "S", "White", "USAPG5000B-White-S"),
                variantSku("v3", "USG5000B", "S", "Gold", "USAPG5000B-Gold-S"),
                variantSku("v4", "USG5000B", "S", "Forest", "USAPG5000B-ForestGreen-S")));

    List<ProductVariant> result =
        resolver.resolve(row("USG5000B", "S", "The rest color"), LOCS, LOC, explicit, stats);

    assertThat(result).extracting(ProductVariant::getId).containsExactlyInAnyOrder("v3", "v4");
    verify(variantRepository, never()).save(any());
    assertThat(stats.variantsCreated()).isZero();
  }

  @Test
  void buildExplicitColorIndex_collectsListedColors_skipsAllAndRest() {
    List<ParsedPriceRow> rows =
        List.of(
            row("USG5000B", "S", "Black,White"),
            row("USG5000B", "S", "All color"),
            row("USG5000B", "S", "The rest color"),
            row("USG5000B", "M", "Forest Green"));

    Map<String, Set<String>> index = VariantResolver.buildExplicitColorIndex(rows);

    assertThat(index.get("USG5000B|S")).containsExactlyInAnyOrder("black", "white");
    assertThat(index.get("USG5000B|M")).containsExactlyInAnyOrder("forestgreen");
  }

  private static ProductVariant variant(String id, String shortcode, String size, String color) {
    return variantSku(id, shortcode, size, color, "sku-" + id);
  }

  private static ProductVariant variantSku(
      String id, String shortcode, String size, String color, String sku) {
    return ProductVariant.builder()
        .id(id)
        .productShortcode(shortcode)
        .locationId(LOC)
        .sku(sku)
        .sizeName(size)
        .colorName(color)
        .build();
  }
}
