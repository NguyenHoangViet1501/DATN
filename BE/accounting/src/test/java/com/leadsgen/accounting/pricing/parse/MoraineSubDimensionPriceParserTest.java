package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

/** Parser RIÊNG Moraine: file 2 khối GBP+USD, CHỈ lấy khối USD; + router dispatch theo tag. */
class MoraineSubDimensionPriceParserTest {

  private final MoraineSubDimensionPriceParser moraine = new MoraineSubDimensionPriceParser();

  /**
   * Header mô phỏng cấu trúc thật: 2 khối Production Service (GBP)/(USD) + Shipping service (USD).
   */
  private static String csv(String location) {
    return String.join(
        "\n",
        "Base cost,,,,,,Production Service (GBP),,Production Service (USD),,Shipping service (USD),",
        "Base cost,,,,,,Standard Price,,Standard Price,,Standard,",
        "Category,Product,Size name,Color,Shortcode,Location,Starter,Diamond,Starter,Diamond,GB,",
        ",,,,,,,,,,1st,Adding",
        "Printed in UK,Standard Towels (UK),19.7x39.4,Colorful,UKHSDST,"
            + location
            + ",8.75,8.25,12,11.5,5.49,0.99");
  }

  @Test
  void chỉLấyKhốiUSD_bỏGBP() {
    ParsedPriceRow r = moraine.parseSheet(new StringReader(csv("Moraine"))).rows().get(0);

    // Tier lấy USD (12 / 11.5), KHÔNG lấy GBP (8.75 / 8.25).
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("12");
    assertThat(r.tierPrices().get(TierCode.DIAMOND)).isEqualByComparingTo("11.5");
    // Shipping USD: Standard, 1st/Adding = 5.49/0.99.
    assertThat(r.shippingPrices()).hasSize(1);
    ShippingValue ship = r.shippingPrices().get(0);
    assertThat(ship.method()).isEqualTo(ShippingMethod.STANDARD);
    assertThat(ship.firstAmount()).isEqualByComparingTo("5.49");
    assertThat(ship.addingAmount()).isEqualByComparingTo("0.99");
  }

  @Test
  void usdVịTríLinhHoạt_vàGiáCóKýHiệuĐôla() {
    // Khối USD đặt ở vị trí KHÁC (ngay sau 1 cột GBP, không phải cột AO) + giá có "$" → vẫn nhận
    // đúng khối USD theo nhãn group và bóc "$" ra số.
    String csv =
        String.join(
            "\n",
            "Base cost,,,,,,Production Service (GBP),Production Service (USD),,Shipping service (USD),",
            "Base cost,,,,,,Standard Price,Standard Price,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter,Diamond,GB,",
            ",,,,,,,,,1st,Adding",
            "Cat,Prod,12x12,Colorful,UKHSDC,Moraine,$8.75,$12,$11.5,$5.49,$0.99");
    ParsedPriceRow r = moraine.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("12"); // $12 → 12 (USD)
    assertThat(r.tierPrices().get(TierCode.DIAMOND)).isEqualByComparingTo("11.5");
    ShippingValue ship = r.shippingPrices().get(0);
    assertThat(ship.firstAmount()).isEqualByComparingTo("5.49"); // $5.49 → 5.49
    assertThat(ship.addingAmount()).isEqualByComparingTo("0.99");
  }

  @Test
  void headerLệchĐộDài_vẫnLấyExpressAdding() {
    // Mô phỏng file thật: dòng sub/colName NGẮN hơn (kết thúc ở "Express"/"GB"), cột Adding cuối
    // của
    // Express nằm ngoài độ dài 2 dòng đó + sau cùng có cột Note. ffill phải kéo nhãn tới hết width
    // để
    // Express Adding không bị bỏ.
    String csv =
        String.join(
            "\n",
            "Base cost,,,,,,Production Service (USD),,Shipping service (USD),,,,Note",
            "Base cost,,,,,,Standard Price,,Standard,,Express", // ngắn: hết ở Express (1st)
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Diamond,GB,,GB", // ngắn
            ",,,,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,Colorful,UKTEST,Moraine,12,11.5,5.49,0.99,6.99,0.99");
    ParsedPriceRow r = moraine.parseSheet(new StringReader(csv)).rows().get(0);

    ShippingValue express =
        r.shippingPrices().stream()
            .filter(s -> s.method() == ShippingMethod.EXPRESS)
            .findFirst()
            .orElseThrow();
    assertThat(express.firstAmount()).isEqualByComparingTo("6.99");
    assertThat(express.addingAmount()).isEqualByComparingTo("0.99"); // trước fix bị NULL
  }

  @Test
  void nhiềuMethodShip_đọcĐộngTheoNhãn_đủ1stVàAdding() {
    // Chứng minh đọc động: USD block có 4 method (Economy/Standard/Express/Priority Express),
    // header
    // vẫn LỆCH độ dài (sub/colName ngắn). Tất cả phải có đủ 1st + Adding.
    String csv =
        String.join(
            "\n",
            "Base cost,,,,,,Production Service (USD),,Shipping service (USD),,,,,,,,Note",
            "Base cost,,,,,,Standard Price,,Economy,,Standard,,Express,,Priority Express",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Diamond,GB,,GB,,GB,,GB",
            ",,,,,,,,1st,Adding,1st,Adding,1st,Adding,1st,Adding",
            "Cat,Prod,S,Colorful,UKMULTI,Moraine,12,11.5,1.99,0.5,5.49,0.99,6.99,0.99,9.99,1.99");
    ParsedPriceRow r = moraine.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.shippingPrices()).hasSize(4);
    assertAdding(r, ShippingMethod.ECONOMY, "1.99", "0.5");
    assertAdding(r, ShippingMethod.STANDARD, "5.49", "0.99");
    assertAdding(r, ShippingMethod.EXPRESS, "6.99", "0.99");
    assertAdding(
        r,
        ShippingMethod.PRIORITY_EXPRESS,
        "9.99",
        "1.99"); // method cuối, Adding ngoài độ dài sub/colName
  }

  private static void assertAdding(
      ParsedPriceRow r, ShippingMethod method, String first, String adding) {
    ShippingValue v =
        r.shippingPrices().stream().filter(s -> s.method() == method).findFirst().orElseThrow();
    assertThat(v.firstAmount()).isEqualByComparingTo(first);
    assertThat(v.addingAmount()).isEqualByComparingTo(adding);
  }

  @Test
  void routerDispatch_tagMoraine_lấyUSD() {
    PriceSheetParserRouter router =
        new PriceSheetParserRouter(
            new PriceSheetParser(),
            new SnowdonPriceParser(),
            new RockyPriceParser(),
            new PuraPriceParser(),
            new NevisPriceParser(),
            new HattaPriceParser(),
            new EmoryPriceParser(),
            new MoraineSubDimensionPriceParser());

    ParsedPriceRow r = router.parseSheet(new StringReader(csv("Moraine"))).rows().get(0);
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("12"); // USD, không GBP
  }
}
