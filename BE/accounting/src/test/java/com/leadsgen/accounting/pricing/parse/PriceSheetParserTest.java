package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.PricingFixtures;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Parse header 4 tầng động trên fixture inline (layout Matterhorn + layout Sierra mở rộng). */
class PriceSheetParserTest {

  private final PriceSheetParser parser = new PriceSheetParser();

  @Test
  void parsesApplyWindowWhenNoteLabelInSubRow() {
    // Tái hiện layout file CTKM thật: nhãn "Note 3.6.26" ở HÀNG SUB (row index 1), KHÔNG ở group
    // (group bị ffill thành "Production Service"). Năm suy từ nhãn → 11.6/9.7 = 2026.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,",
            ",,,,,,Standard Price,Note 3.6.26",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,",
            ",,,,,,,",
            "Printed,T,S,All color,USG5000,Sierra,$5.00,Apply from 11.6 to 9.7");
    List<ParsedPriceRow> rows = parse(csv);
    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).applyFrom()).isEqualTo(LocalDate.of(2026, 6, 11));
    assertThat(rows.get(0).applyTo()).isEqualTo(LocalDate.of(2026, 7, 9));
  }

  @Test
  void parsesApplyWindowFromNoteFormats() {
    // dấu '-' (dd.m.yy)
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 1.9.25-30.9.25", null))
        .containsExactly(LocalDate.of(2025, 9, 1), LocalDate.of(2025, 9, 30));
    // chữ 'to'
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 1.4.26 to 30.4.26", null))
        .containsExactly(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30));
    // chỉ ngày bắt đầu → to = null
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 21.12.25", null))
        .containsExactly(LocalDate.of(2025, 12, 21), null);
    // THIẾU NĂM → dùng năm nhãn cột (2026)
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 11.6 to 9.7", 2026))
        .containsExactly(LocalDate.of(2026, 6, 11), LocalDate.of(2026, 7, 9));
    // THIẾU NĂM + nhãn cột cũng KHÔNG có năm → fallback năm ngày import (vd note thường Yose)
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 18.6 to 16.7", null, 2026))
        .containsExactly(LocalDate.of(2026, 6, 18), LocalDate.of(2026, 7, 16));
    // Ưu tiên rule cũ: ngày CÓ năm → bỏ qua importYear
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 1.9.25-30.9.25", null, 2030))
        .containsExactly(LocalDate.of(2025, 9, 1), LocalDate.of(2025, 9, 30));
    // Thiếu năm + nhãn cột có năm → vẫn dùng năm nhãn cột, KHÔNG dùng importYear
    assertThat(PriceSheetParser.parseApplyWindow("Apply from 11.6 to 9.7", 2026, 2030))
        .containsExactly(LocalDate.of(2026, 6, 11), LocalDate.of(2026, 7, 9));
    // "Apply from to" rỗng + note không phải apply → null
    assertThat(PriceSheetParser.parseApplyWindow("Apply from to ", 2026)).isNull();
    assertThat(PriceSheetParser.parseApplyWindow("Update shipping fee 20.1.26", 2026)).isNull();
    // RÁC phía sau: ngày trong "Update product cost ... 8.10.25" KHÔNG được nhận làm hạn cuối.
    assertThat(
            PriceSheetParser.parseApplyWindow(
                "Apply from 11.8.25. Update product cost 5.5=>5.75 8.10.25", null))
        .containsExactly(LocalDate.of(2025, 8, 11), null);
    assertThat(
            PriceSheetParser.parseApplyWindow(
                "Apply from 1.8.25. 8.10.25 Update Product cost +0.25$-30.11.25", null))
        .containsExactly(LocalDate.of(2025, 8, 1), null);
  }

  private List<ParsedPriceRow> parse(String csv) {
    return parser.parse(new StringReader(csv));
  }

  @Test
  void parsesTiersSideFeesAddonsShipping() {
    List<ParsedPriceRow> rows =
        parse(
            PricingFixtures.standardCsv(
                List.<String[]>of(PricingFixtures.standardRow("USG5000", "S", "All color"))));
    assertThat(rows).hasSize(1);

    ParsedPriceRow r = rows.get(0);
    assertThat(r.isAllColor()).isTrue();
    assertThat(r.locationLabel()).isEqualTo("Matterhorn");

    // tier (Standard Price)
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.75");
    assertThat(r.tierPrices().get(TierCode.DIAMOND)).isEqualByComparingTo("6.25");

    // side_fee (Second side price)
    assertThat(r.sideFees()).containsKeys("FRONT_BACK", "SLEEVE");
    assertThat(r.sideFees().get("FRONT_BACK")).isEqualByComparingTo("4");

    // addon: PRIORITY (1.25/1.25); ORDER_WITH_LABEL = Na/Na → không có; ProActive first=0.5
    assertThat(addon(r, AddonType.PRIORITY).firstAmount()).isEqualByComparingTo("1.25");
    assertThat(r.addons().stream().noneMatch(a -> AddonType.ORDER_WITH_LABEL.equals(a.type())))
        .isTrue();
    assertThat(addon(r, AddonType.PROACTIVE_TRACKING).firstAmount()).isEqualByComparingTo("0.5");

    // shipping: Economy US 5.99/1.5 (cột Adding trống tên cột vẫn parse đúng), US_STATE 8.99, WW Na
    ShippingValue economyUs = shipping(r, ShippingMethod.ECONOMY, ShippingZones.US);
    assertThat(economyUs.firstAmount()).isEqualByComparingTo("5.99");
    assertThat(economyUs.addingAmount()).isEqualByComparingTo("1.5");
    assertThat(shipping(r, ShippingMethod.ECONOMY, ShippingZones.US_STATE).firstAmount())
        .isEqualByComparingTo("8.99");
    assertThat(r.shippingPrices().stream().noneMatch(s -> s.zone().equals(ShippingZones.WW)))
        .isTrue();
  }

  @Test
  void updateRỗngGiữNguyênZoneCũ() {
    // Khối "Standard Update" có cột US State RỖNG (không liệt kê mã) → KHÔNG đè zone cũ (AA,AE).
    // Nhưng giá ship vẫn lấy bản Update (6.99 thay 5.99). Tránh "update mà mất zone → chết".
    String csv =
        String.join(
            "\n",
            ",,,,,,Shipping service,,,",
            ",,,,,,Standard,,Standard Update,",
            "Category,Product,Size name,Color,Shortcode,Location,\"US State (AA, AE)\",,US State,",
            ",,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,USTEST,Matterhorn,5.99,1.5,6.99,1.5");
    ParsedPriceSheet sheet = parser.parseSheet(new StringReader(csv));

    // Zone giữ nguyên 2 mã cũ (không bị Update rỗng xoá trắng).
    var usState =
        sheet.zones().stream()
            .filter(z -> z.zoneKey().equals(ShippingZones.US_STATE))
            .findFirst()
            .orElseThrow();
    assertThat(usState.members()).containsExactlyInAnyOrder("AA", "AE");

    // Giá ship vẫn lấy bản Update (phải-nhất thắng).
    ParsedPriceRow row = sheet.rows().get(0);
    var ship =
        row.shippingPrices().stream()
            .filter(
                s ->
                    s.method() == ShippingMethod.STANDARD
                        && s.zone().equals(ShippingZones.US_STATE))
            .findFirst()
            .orElseThrow();
    assertThat(ship.firstAmount()).isEqualByComparingTo("6.99");
  }

  @Test
  void methodOf_bỏHậuTốUpdate() {
    // Khối "… Update" (Denali) phải gộp về method gốc để giá ship mới override giá cũ.
    assertThat(PriceSheetParser.methodOf("Standard")).isEqualTo(ShippingMethod.STANDARD);
    assertThat(PriceSheetParser.methodOf("Standard Update")).isEqualTo(ShippingMethod.STANDARD);
    assertThat(PriceSheetParser.methodOf("Priority Express Update"))
        .isEqualTo(ShippingMethod.PRIORITY_EXPRESS);
    assertThat(PriceSheetParser.methodOf("Economy")).isEqualTo(ShippingMethod.ECONOMY);
    assertThat(PriceSheetParser.methodOf("Shipping Group")).isNull();
  }

  @Test
  void parseDecimal_bócPhầnTrăm() {
    // Markup dạng "%" (Zion 10%/7%, Denali 12%/15%) → phân số, đồng nhất với file ghi sẵn phân số.
    assertThat(PriceSheetParser.parseDecimal("10%")).isEqualByComparingTo("0.10");
    assertThat(PriceSheetParser.parseDecimal("7%")).isEqualByComparingTo("0.07");
    assertThat(PriceSheetParser.parseDecimal("11.5%")).isEqualByComparingTo("0.115");
    // Phân số ghi sẵn vẫn giữ nguyên (không nhân/chia nhầm).
    assertThat(PriceSheetParser.parseDecimal("0.1")).isEqualByComparingTo("0.1");
    assertThat(PriceSheetParser.parseDecimal("Na")).isNull();
  }

  @Test
  void shipUsUpdateNgoặc_đèGiáCũ() {
    // Zion để cột update dạng ngoặc "US (Update)" (khác Matterhorn "US - Update"). stripVersion
    // phải bóc "(Update)" để zone về "US", giá update (4.75/2.50) đè giá gốc (4.50/2.40).
    String csv =
        String.join(
            "\n",
            ",,,,,,Shipping service,,,",
            ",,,,,,Standard,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,US,,US (Update),",
            ",,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,USTEST,Zion,4.50,2.40,4.75,2.50");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    ShippingValue us = shipping(row, ShippingMethod.STANDARD, ShippingZones.US);
    assertThat(us.firstAmount()).isEqualByComparingTo("4.75");
    assertThat(us.addingAmount()).isEqualByComparingTo("2.50");
  }

  @Test
  void shipUsUpdateTrần_đèGiáCũ() {
    // Vini Economy để cột update dạng trần "US update" (không gạch/ngoặc). stripVersion phải bóc
    // " update" để zone về "US", giá update (6.50/1.20) đè giá gốc (5.99/0.99).
    String csv =
        String.join(
            "\n",
            ",,,,,,Shipping service,,,",
            ",,,,,,Economy,,Economy,",
            "Category,Product,Size name,Color,Shortcode,Location,US,,US update,",
            ",,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,USTEST,Vini,$5.99,$0.99,$6.50,$1.20");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    ShippingValue us = shipping(row, ShippingMethod.ECONOMY, ShippingZones.US);
    assertThat(us.firstAmount()).isEqualByComparingTo("6.50");
    assertThat(us.addingAmount()).isEqualByComparingTo("1.20");
  }

  @Test
  void shipUsUpdate15_7_26_ViniFormat_đèGiáCũ() {
    // Vini có cột "US update 15.7.26" cho Standard shipping. stripVersion phải bóc được về "US", đè
    // giá cũ.
    String csv =
        String.join(
            "\n",
            ",,,,,,Shipping service,,,",
            ",,,,,,Standard,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,US,,US update 15.7.26,",
            ",,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,USTEST,Vini,5.99,1.50,9.50,3.50");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    ShippingValue us = shipping(row, ShippingMethod.STANDARD, ShippingZones.US);
    assertThat(us.firstAmount()).isEqualByComparingTo("9.50");
    assertThat(us.addingAmount()).isEqualByComparingTo("3.50");
  }

  @Test
  void secondSidePriceFrontBackUpdate_ViniFormat_mapsToFrontBack() {
    // Vini có cột "Front/Back update 15.7.26" cho Second side price. normalizeFeeType phải chuẩn
    // hoá về "FRONT_BACK".
    String csv =
        String.join(
            "\n",
            ",,,,,,Standard Price,Second side price",
            ",,,,,,Standard Price,Second side price",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Front/Back update 15.7.26",
            ",,,,,,,",
            "Cat,Prod,S,All color,USTEST,Vini,5.25,3.50");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    assertThat(row.sideFees()).containsKey("FRONT_BACK");
    assertThat(row.sideFees().get("FRONT_BACK")).isEqualByComparingTo("3.50");
  }

  @Test
  void parseDecimal_bóc$() {
    // Vini ghi giá kèm "$"; file done ghi số trần → cả 2 phải ra cùng số.
    assertThat(PriceSheetParser.parseDecimal("$16.00")).isEqualByComparingTo("16.00");
    assertThat(PriceSheetParser.parseDecimal("16.00")).isEqualByComparingTo("16.00");
    assertThat(PriceSheetParser.parseDecimal("$1,234.50")).isEqualByComparingTo("1234.50");
  }

  @Test
  void cộtGroupNote_bịBỏQua() {
    // Vini: cột chú thích group "Note …", sub forward-fill = "Priority Express", colName rỗng.
    // Không được nhận nhầm thành addon PRIORITY (chỉ cột Priority thật mới tính).
    String csv =
        String.join(
            "\n",
            ",,,,,,Additional Service,,Note 17.10.25,",
            ",,,,,,Priority,,Priority,",
            "Category,Product,Size name,Color,Shortcode,Location,Surcharge 1st item,Adding,,",
            ",,,,,,1st,Adding,,",
            "Cat,Prod,S,All color,USTEST,Vini,$1.25,$0.50,Update Product cost 15.10.25,");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    AddonValue priority = addon(row, AddonType.PRIORITY);
    assertThat(priority.firstAmount())
        .isEqualByComparingTo("1.25"); // chỉ giá thật, không bị note đè
    assertThat(priority.addingAmount()).isEqualByComparingTo("0.50");
  }

  @Test
  void parsesDynamicSideFeeColumns() {
    List<ParsedPriceRow> rows = parse(PricingFixtures.sierraCsv());
    assertThat(rows).hasSize(1);

    // Tập cột Second side price đổi theo nhà cung cấp → fee_type động
    assertThat(rows.get(0).sideFees())
        .containsKeys("FRONT_BACK", "SURCHARGE_FRONT_OVERSIZE", "YOKE", "HOOD");
  }

  @Test
  void secondSidePriceMộtCộtKhôngTênCon_mặcĐịnhFrontBack() {
    // Barnett (và 1 số xưởng chung): "Second side price" chỉ 1 cột, KHÔNG có tên cột con (base chỉ
    // in 2 mặt). Phải lưu FRONT_BACK (không để rỗng) → FE hiện đúng tên + đối soát cộng được mặt 2.
    String csv =
        String.join(
            "\n",
            ",,,,,,Standard Price,Second side price",
            ",,,,,,Standard Price,Second side price",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,",
            ",,,,,,,",
            "Cat,Prod,S,All color,USTEST,Barnett,5.25,3.5");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);

    assertThat(row.sideFees()).containsKey("FRONT_BACK");
    assertThat(row.sideFees().get("FRONT_BACK")).isEqualByComparingTo("3.5");
    assertThat(row.sideFees()).doesNotContainKey("");
  }

  @Test
  void fansipan_lấyStandardUpdate_bỏPeakSeason_bằngParserChuẩn() {
    // Fansipan: khối "Standard" có 3 lớp — base, "(Peak Season ...)", "Standard Update". Parser
    // chuẩn:
    // cột Peak Season KHÔNG parse được thành zone → bỏ; "Standard Update" ở bên phải → đè base
    // (phải-nhất thắng). Zone đa quốc gia "MX,BR" → country zone (Standard Update không có → giữ
    // base).
    String csv =
        String.join(
            "\n",
            String.join(
                ",",
                "",
                "",
                "",
                "",
                "",
                "",
                "Production Service",
                "Shipping service",
                "",
                "",
                "",
                "",
                "",
                "",
                ""),
            String.join(
                ",",
                "",
                "",
                "",
                "",
                "",
                "",
                "Standard Price",
                "Standard",
                "",
                "",
                "",
                "",
                "",
                "Standard Update",
                ""),
            String.join(
                ",",
                "Category",
                "Product",
                "Size name",
                "Color",
                "Shortcode",
                "Location",
                "Starter",
                "US",
                "",
                "\"MX,BR\"",
                "",
                "US (Peak Season 13.10.25-19.1.26)",
                "",
                "US",
                ""),
            String.join(
                ",", "", "", "", "", "", "", "", "1st", "Adding", "1st", "Adding", "1st", "Adding",
                "1st", "Adding"),
            String.join(
                ",",
                "Acc",
                "Keychain",
                "One Size",
                "All color",
                "AAK",
                "Fansipan",
                "3.75",
                "6.55",
                "1.05",
                "15.99",
                "2",
                "30.99",
                "30.99",
                "6.95",
                "1.05"));
    ParsedPriceRow r = parser.parse(new StringReader(csv)).get(0);

    // Standard US = Standard Update (6.95), KHÔNG phải base (6.55) hay peak (30.99).
    ShippingValue us = shipping(r, ShippingMethod.STANDARD, ShippingZones.US);
    assertThat(us.firstAmount()).isEqualByComparingTo("6.95");
    // Zone "MX,BR" → country zone; Standard Update không có MX,BR → giữ base 15.99.
    ShippingValue mxbr = shipping(r, ShippingMethod.STANDARD, "C_BR_MX");
    assertThat(mxbr.firstAmount()).isEqualByComparingTo("15.99");
    // Cột Peak Season không tạo zone riêng nào (bị bỏ).
    assertThat(r.shippingPrices())
        .noneMatch(s -> s.zone().toLowerCase(java.util.Locale.ROOT).contains("peak"));
  }

  @Test
  void allColorsSốNhiều_đượcNhậnLàAllColor() {
    // Sierra ghi "All colors" (số nhiều) → vẫn phải fan-out mọi màu (isAllColor=true), không bị coi
    // là 1 màu cụ thể khiến các màu thật giữ giá cũ.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service",
            ",,,,,,Standard Price",
            "Category,Product,Size name,Color,Shortcode,Location,Starter",
            ",,,,,,",
            "Cat,Prod,S,All colors,USX,Matterhorn,5.5");
    ParsedPriceRow r = parser.parse(new StringReader(csv)).get(0);
    assertThat(r.isAllColor()).isTrue();
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("5.5");
  }

  @Test
  void proActiveTracking_cóTiềnTốUS_vẫnNhậnLàScanLabel() {
    // File Sierra/Snapfox ghi nhãn sub-group là "US ProActive Tracking" (có tiền tố vùng "US ").
    // Trước đây dùng startsWith("proactive tracking") nên trượt → cột scan label bị bỏ, đối soát
    // mất
    // phí ProActive. Phải nhận được giá 0.50 như nhãn "ProActive Tracking" thường.
    String csv =
        String.join(
            "\n",
            ",,,,,,Additional Service,",
            ",,,,,,US ProActive Tracking,",
            "Category,Product,Size name,Color,Shortcode,Location,Surcharge/Package,",
            ",,,,,,,",
            "Printed,T,S,All colors,USG5000,Sierra,$0.50,");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);
    assertThat(addon(row, AddonType.PROACTIVE_TRACKING).firstAmount()).isEqualByComparingTo("0.5");
  }

  @Test
  void tierCóKhốiUpdate_lấyGiáUpdate() {
    // File Vini có 2 khối tier: "Standard Price" (gốc) + "Standard Price (Update)". Khối Update nằm
    // bên phải → phải thắng (giống cơ chế ship ưu tiên "… Update").
    String csv =
        String.join(
            "\n",
            ",,,,,,,",
            ",,,,,,Standard Price,Standard Price (Update)",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter",
            ",,,,,,,",
            "Printed,T,S,All colors,USG5000,Vini,$6.00,$7.00");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);
    assertThat(row.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("7.00");
  }

  @Test
  void tierKhôngCóKhốiUpdate_lấyStandardPriceNhưCũ() {
    // File chỉ có "Standard Price" (không có khối Update) → vẫn parse bình thường.
    String csv =
        String.join(
            "\n",
            ",,,,,,",
            ",,,,,,Standard Price",
            "Category,Product,Size name,Color,Shortcode,Location,Starter",
            ",,,,,,",
            "Printed,T,S,All colors,USG5000,Vini,$6.00");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);
    assertThat(row.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.00");
  }

  @Test
  void tierÔUpdateTrống_giữGiáKhốiGốc() {
    // Khối Update tồn tại nhưng ô trống → fallback giữ giá khối gốc (phải-nhất non-null thắng).
    String csv =
        String.join(
            "\n",
            ",,,,,,,",
            ",,,,,,Standard Price,Standard Price (Update)",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter",
            ",,,,,,,",
            "Printed,T,S,All colors,USG5000,Vini,$6.00,");
    ParsedPriceRow row = parser.parse(new StringReader(csv)).get(0);
    assertThat(row.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.00");
  }

  /**
   * Header Matterhorn bản 11.8.26: nhóm "Additional Service" bật thêm 6 dịch vụ mới. Parser suy key
   * ĐỘNG từ nhãn tầng 2 nên lưu được mà không cần khai trước trong code.
   */
  @Test
  void parsesNewAdditionalServiceColumnsDynamically() {
    ParsedPriceRow r = parse(matterhornAdditionalServiceCsv("$0.75")).get(0);

    assertThat(addon(r, "PACKING_SLIP").firstAmount()).isEqualByComparingTo("0.25");
    assertThat(addon(r, "GIFT_MESSAGE").firstAmount()).isEqualByComparingTo("0.25");
    assertThat(addon(r, "STICKER_2X2").firstAmount()).isEqualByComparingTo("0.85");
    assertThat(addon(r, "STICKER_3X3").firstAmount()).isEqualByComparingTo("0.95");
    assertThat(addon(r, "STICKER_3X4").firstAmount()).isEqualByComparingTo("1.00");
    // "(pending phase 2)" bị normalizeFeeType bỏ → key gọn, không dính chú thích.
    assertThat(addon(r, "ON_DEMAND_INSERT_PACK").firstAmount()).isEqualByComparingTo("0.75");
    // Cột đơn giá trị (Surcharge/Pack) → chỉ first_amount.
    assertThat(addon(r, "PACKING_SLIP").addingAmount()).isNull();

    // Inside Neck Label/Item vẫn là SIDE FEE (Second side price), KHÔNG chuyển thành addon.
    assertThat(r.sideFees().get("INSIDE_NECK_LABEL_ITEM")).isEqualByComparingTo("1.5");
  }

  /**
   * Bảo chứng "file cũ không đổi": ở mọi file đã import, group "Additional Service" CHỈ chứa cột
   * ProActive Tracking → nhánh catch-all mới phải KHÔNG đụng tới, key vẫn là PROACTIVE_TRACKING chứ
   * không thành US_PROACTIVE_TRACKING.
   */
  @Test
  void keepsLegacyKeysWhenAdditionalServiceHasOnlyProactiveTracking() {
    ParsedPriceRow r = parse(matterhornAdditionalServiceCsv("Na")).get(0);

    assertThat(addon(r, AddonType.PROACTIVE_TRACKING).firstAmount()).isEqualByComparingTo("0.5");
    assertThat(addon(r, AddonType.PRIORITY).firstAmount()).isEqualByComparingTo("1.25");
    assertThat(r.addons().stream().map(AddonValue::type))
        .doesNotContain("US_PROACTIVE_TRACKING", "SURCHARGE_PACK");
    // Cột Additional Service để "Na" → KHÔNG sinh dòng giá (không tạo rác trong DB).
    assertThat(r.addons().stream().map(AddonValue::type)).doesNotContain("ON_DEMAND_INSERT_PACK");
  }

  /**
   * 4 tầng header đúng như file thật: group / sub / tên cột / 1st-Adding. {@code insert} = ô của
   * cột On-demand Insert ("Na" để kiểm nhánh không sinh dòng).
   */
  private static String matterhornAdditionalServiceCsv(String insert) {
    return String.join(
        "\n",
        ",,,,,,,Production Service,,,,,,Additional Service,,,,,,",
        ",,,,,,,Standard Price,Priority,,Second side price,,,Packing Slip,Gift Message,"
            + "Sticker 2x2,Sticker 3x3,Sticker 3x4,On-demand Insert/Pack (pending phase 2),"
            + "US ProActive Tracking",
        "Category,Product,Size name,Color,Shortcode,Location,Point,Starter,Surcharge 1st item,"
            + "Surcharge adding item,Front/Back,Sleeve,Inside Neck Label/Item,Surcharge/Pack,"
            + "Surcharge/Pack,Surcharge/Pack,,,,Surcharge/Pack",
        ",,,,,,,,,,,,,,,,,,,",
        "Printed Apparel,Test Product,S,All color,USG5000,Matterhorn,0.5,$6.75,$1.25,$1.25,"
            + "$4.00,$4.00,$1.50,$0.25,$0.25,$0.85,$0.95,$1.00,"
            + insert
            + ",$0.50");
  }

  private static AddonValue addon(ParsedPriceRow r, String type) {
    return r.addons().stream().filter(a -> type.equals(a.type())).findFirst().orElseThrow();
  }

  private static ShippingValue shipping(ParsedPriceRow r, ShippingMethod m, String zoneKey) {
    return r.shippingPrices().stream()
        .filter(s -> s.method() == m && s.zone().equals(zoneKey))
        .findFirst()
        .orElseThrow();
  }
}
