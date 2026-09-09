package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.salereport.parse.ParsedSaleRow;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Xưởng của dòng phải là xưởng của CHÍNH variant đã dùng để tra giá. Report ghi PARTNER_NAME một
 * đằng mà SKU chỉ có variant ở xưởng khác thì dòng phải theo variant, không theo report — nếu không
 * sẽ ăn giá xưởng A nhưng chạy công thức + gắn partner của xưởng B.
 */
class SupplierCostLineMapperTest {

  private static final String TSC = "loc-tsc";
  private static final String GEARMENT = "loc-gearment";

  @Test
  void reportGhiPartnerKhácXưởngCủaVariant_dòngTheoVariantChứKhôngTheoReport() {
    // SKU chỉ có 1 variant, ở TSC; report lại ghi partner "Gearment".
    SupplierCostContext ctx = ctx(variant("v1", "SKU-A", TSC));

    SupplierCostLine line = mapOne(row("SKU-A", "Gearment", "BGP-SG-57-TSC"), ctx);

    assertThat(line.variantId()).isEqualTo("v1");
    assertThat(line.locationId()).isEqualTo(TSC);
  }

  @Test
  void reportGhiĐúngPartner_khôngĐổiGìSoVớiTrước() {
    SupplierCostContext ctx = ctx(variant("v1", "SKU-A", TSC));

    SupplierCostLine line = mapOne(row("SKU-A", "TSC", "BGP-SG-57-TSC"), ctx);

    assertThat(line.variantId()).isEqualTo("v1");
    assertThat(line.locationId()).isEqualTo(TSC);
  }

  @Test
  void skuCóVariantỞCảHaiXưởng_lấyĐúngVariantCủaPartnerTrongReport() {
    // Có variant ở cả 2 xưởng → tra trúng "sku|locationId", KHÔNG rơi vào nhánh fallback.
    SupplierCostContext ctx =
        ctx(variant("v-tsc", "SKU-A", TSC), variant("v-gm", "SKU-A", GEARMENT));

    SupplierCostLine line = mapOne(row("SKU-A", "Gearment", "BGP-SG-57-TSC"), ctx);

    assertThat(line.variantId()).isEqualTo("v-gm");
    assertThat(line.locationId()).isEqualTo(GEARMENT);
  }

  @Test
  void khôngTraĐượcVariant_giữXưởngSuyTừReportĐểCònBiếtDòngThiếuGiáThuộcXưởngNào() {
    SupplierCostContext ctx = ctx(variant("v1", "SKU-A", TSC));

    SupplierCostLine line = mapOne(row("SKU-LA", "Gearment", "BGP-SG-57-TSC"), ctx);

    assertThat(line.variantId()).isNull();
    assertThat(line.locationId()).isEqualTo(GEARMENT);
  }

  @Test
  void reportThiếuPartner_suyXưởngTừĐuôiShippingGroup() {
    SupplierCostContext ctx = ctx(variant("v1", "SKU-A", TSC));

    SupplierCostLine line = mapOne(row("SKU-A", null, "BGP-SG-57-TSC"), ctx);

    assertThat(line.locationId()).isEqualTo(TSC);
  }

  // ----- Helpers -----

  private static SupplierCostLine mapOne(ParsedSaleRow row, SupplierCostContext ctx) {
    return SupplierCostLineMapper.map(List.of(row), ctx).get(0);
  }

  private static ProductVariant variant(String id, String sku, String locationId) {
    ProductVariant v = new ProductVariant();
    v.setId(id);
    v.setSku(sku);
    v.setLocationId(locationId);
    return v;
  }

  /** Index variant giống loader: khoá {@code sku|locationId} + {@code sku} (fallback). */
  private static SupplierCostContext ctx(ProductVariant... variants) {
    Map<String, ProductVariant> bySku = new java.util.HashMap<>();
    for (ProductVariant v : variants) {
      bySku.put(v.getSku() + "|" + v.getLocationId(), v);
      bySku.putIfAbsent(v.getSku(), v);
    }
    Map<String, Location> locations =
        Map.of(
            TSC,
            location(TSC, "TSC", "Matterhorn"),
            GEARMENT,
            location(GEARMENT, "Gearment", "Vini"));
    return new SupplierCostContext(
        bySku,
        null,
        null,
        Map.of(),
        Set.of(),
        locations,
        Map.of(TSC, "TSC", GEARMENT, "Gearment"),
        Map.of());
  }

  private static Location location(String id, String name, String tag) {
    Location l = new Location();
    l.setId(id);
    l.setName(name);
    l.setTag(tag);
    return l;
  }

  private static ParsedSaleRow row(String sku, String partnerName, String shippingGroup) {
    return new ParsedSaleRow(
        1,
        "OD1",
        "PK1",
        "1",
        sku,
        null,
        null,
        null,
        null,
        "accepted",
        "SELLER1",
        null,
        partnerName,
        "standard",
        shippingGroup,
        "United States",
        "CA",
        null,
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);
  }
}
