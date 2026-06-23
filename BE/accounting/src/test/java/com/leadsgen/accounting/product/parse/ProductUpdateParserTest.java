package com.leadsgen.accounting.product.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.product.exception.ProductUpdateImportException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ProductUpdateParserTest {

  private final ProductUpdateParser parser = new ProductUpdateParser();

  private static final String HEADER =
      "LOCATION_ID,LOCATION_NAME,LOCATION_INFO,LOCATION_TAG,PRODUCT_VARIANT_ID,"
          + "PRODUCT_VARIANT_COLOR,PRODUCT_VARIANT_SIZE,S_SKU,S_SHORT_CODE,PRODUCT_ID,"
          + "PRODUCT_NAME,CATEGORY_ID,CATEGORY_NAME";

  private ParsedProductSheet parse(String body) {
    return parser.parse((HEADER + "\n" + body).getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void parsesRow_mapsAllColumnsByName() {
    String row =
        "UvpbyhyuFEa1nFh5,Gearment,hungdt@leadsgen.asia,Vini,G7fUidhzcKmpTABv,White,12x18,"
            + "USGDPP12x18,USGDPP,J0fJ1JckDIXfR2cb,\"Poster - Portrait 2:3 (US)\","
            + "ymDBtA6DFk4Ms5SW,Decoration";

    ParsedProductSheet sheet = parse(row);

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isZero();
    ParsedProductRow r = sheet.rows().get(0);
    assertThat(r.locationId()).isEqualTo("UvpbyhyuFEa1nFh5");
    assertThat(r.locationTag()).isEqualTo("Vini");
    assertThat(r.variantId()).isEqualTo("G7fUidhzcKmpTABv");
    assertThat(r.color()).isEqualTo("White");
    assertThat(r.size()).isEqualTo("12x18");
    assertThat(r.sku()).isEqualTo("USGDPP12x18");
    assertThat(r.shortcode()).isEqualTo("USGDPP");
    assertThat(r.productId()).isEqualTo("J0fJ1JckDIXfR2cb");
    assertThat(r.productName()).isEqualTo("Poster - Portrait 2:3 (US)");
    assertThat(r.categoryId()).isEqualTo("ymDBtA6DFk4Ms5SW");
    assertThat(r.categoryName()).isEqualTo("Decoration");
  }

  @Test
  void skipsRow_whenMissingVariantIdOrSku() {
    String rows =
        ",,,Vini,VARID1,White,12x18,USGDPP12x18,USGDPP,PID,Name,CID,Decoration\n" // hợp lệ
            + ",,,Vini,,White,12x18,USGDPP12x18,USGDPP,PID,Name,CID,Decoration\n" // thiếu
            // variant_id
            + ",,,Vini,VARID2,White,12x18,,USGDPP,PID,Name,CID,Decoration"; // thiếu sku

    ParsedProductSheet sheet = parse(rows);

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isEqualTo(2);
    assertThat(sheet.skipReasons()).hasSize(2);
  }

  @Test
  void emptyOptionalColumns_becomeNull() {
    String row = ",,,,VARID3,,,USKU3,,,,,";

    ParsedProductRow r = parse(row).rows().get(0);

    assertThat(r.variantId()).isEqualTo("VARID3");
    assertThat(r.sku()).isEqualTo("USKU3");
    assertThat(r.locationId()).isNull();
    assertThat(r.color()).isNull();
    assertThat(r.shortcode()).isNull();
    assertThat(r.categoryName()).isNull();
  }

  @Test
  void throws_whenNoValidRows() {
    assertThatThrownBy(() -> parse(",,,Vini,,,,,USGDPP,PID,Name,CID,Decoration"))
        .isInstanceOf(ProductUpdateImportException.class);
  }
}
