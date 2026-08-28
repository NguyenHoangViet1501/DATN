package com.leadsgen.accounting.pricing.supplier.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.io.StringReader;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Đọc file bảng giá trả sup: cột base mới, Blank Price, mặt in, dịch vụ thêm, ship. */
class SupplierPriceSheetParserTest {

  private final SupplierPriceSheetParser parser = new SupplierPriceSheetParser();

  /** Header 4 tầng đúng như file "Bảng giá Dev Vận hành 2026 - TSC" (rút gọn số cột). */
  private static final String TSC_CSV =
      String.join(
          "\n",
          ",,,,,,,,,Production service,,,,,,Additional Service,,,,",
          ",,,,,,,,,Standard,,,,,,Priority,,Label,,Packing Slip",
          "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Mã Sup base,Weight (oz),"
              + "Weight (gram),Blank Price,Front Print Price,Sleeve Print Price (3.5$),"
              + "Blank Price Update,Front Print Price Update,Inside Neck Label/Item,"
              + "Surcharge 1st Item,Surcharge adding Item,Surcharge 1st Item,"
              + "Surcharge adding Item,Surcharge/Pack",
          ",,,,,,,,,,,,,,,,,,,",
          "Printed Apparel,Kid's Hoodie | Gildan 18500B (US),XS,All color,USG18500B,Matterhorn,"
              + "TSC-18500B,5.6,158.76,$11.33 ,$3.50 ,Na,$12.00 ,$3.75 ,$1.20 ,$1.00 ,$0.20 ,"
              + "$0.50 ,$0.25 ,$0.65 ");

  @Test
  void đọcCộtBase_BlankPrice_MặtIn_DịchVụ() {
    ParsedSupplierRow row = parser.parseSheet(new StringReader(TSC_CSV)).rows().get(0);

    assertThat(row.shortcode()).isEqualTo("USG18500B");
    assertThat(row.sizeNames()).containsExactly("XS");
    assertThat(row.color()).isEqualTo("All color");
    assertThat(row.locationLabel()).isEqualTo("Matterhorn");
    assertThat(row.supBaseCode()).isEqualTo("TSC-18500B");
    assertThat(row.weightOz()).isEqualByComparingTo("5.6");
    assertThat(row.weightGram()).isEqualByComparingTo("158.76");
    // Khối "Update" nằm bên phải → thắng khối gốc.
    assertThat(row.blankPrice()).isEqualByComparingTo("12.00");
    assertThat(row.printFees())
        .containsEntry(SupplierFeeTypes.FRONT_PRINT, new java.math.BigDecimal("3.75"))
        .containsEntry(SupplierFeeTypes.INSIDE_NECK_LABEL, new java.math.BigDecimal("1.20"))
        .doesNotContainKey(SupplierFeeTypes.SLEEVE_PRINT); // ô "Na" → không có giá
    assertThat(row.addons())
        .extracting(AddonValue::type)
        .containsExactlyInAnyOrder(
            SupplierFeeTypes.PRIORITY, SupplierFeeTypes.ORDER_WITH_LABEL, "PACKING_SLIP");
    AddonValue label =
        row.addons().stream()
            .filter(a -> SupplierFeeTypes.ORDER_WITH_LABEL.equals(a.type()))
            .findFirst()
            .orElseThrow();
    assertThat(label.firstAmount()).isEqualByComparingTo("0.50");
    assertThat(label.addingAmount()).isEqualByComparingTo("0.25");
    // Dịch vụ 1 cột (Surcharge/Pack) chỉ có first.
    AddonValue packing =
        row.addons().stream()
            .filter(a -> "PACKING_SLIP".equals(a.type()))
            .findFirst()
            .orElseThrow();
    assertThat(packing.firstAmount()).isEqualByComparingTo("0.65");
    assertThat(packing.addingAmount()).isNull();
  }

  @Test
  void dòngThiếuShortcodeHoặcSize_bịBỏ() {
    String csv = TSC_CSV + "\n,,,,,Matterhorn,,,,$9.00 ,,,,,,,,,,";
    assertThat(parser.parseSheet(new StringReader(csv)).rows()).hasSize(1);
  }

  /** Xưởng khác TSC có ProActive Tracking + cột ship (định dạng y như bảng giá bán). */
  @Test
  void đọcShipVàProActive_củaXưởngKhác() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,Additional Service,Shipping service,,,",
            ",,,,,,Standard,,ProActive Tracking (Scan label),Standard,,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,Front Print Price,"
                + "Surcharge/Pack,US,,\"US State (AA, US-AK)\",",
            ",,,,,,,,,1st,Adding,1st,Adding",
            "Apparel,Tee,S,Black,UKX,Nevis,$8.00 ,$3.00 ,$0.35 ,$4.99 ,$1.50 ,$9.99 ,$2.50 ");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));
    ParsedSupplierRow row = sheet.rows().get(0);

    assertThat(row.addons())
        .extracting(AddonValue::type)
        .containsExactly(SupplierFeeTypes.PROACTIVE_TRACKING);
    ShippingValue us =
        row.shippingPrices().stream().filter(s -> "US".equals(s.zone())).findFirst().orElseThrow();
    assertThat(us.method()).isEqualTo(ShippingMethod.STANDARD);
    assertThat(us.firstAmount()).isEqualByComparingTo("4.99");
    assertThat(us.addingAmount()).isEqualByComparingTo("1.50");
    ShippingValue state =
        row.shippingPrices().stream()
            .filter(s -> "US_STATE".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(state.firstAmount()).isEqualByComparingTo("9.99");
    assertThat(sheet.zones())
        .extracting(ZoneDef::zoneKey, ZoneDef::kind)
        .containsExactly(org.assertj.core.groups.Tuple.tuple("US_STATE", ZoneKind.US_STATE));
    assertThat(sheet.zones().get(0).members()).containsExactly("AA", "AK");
  }

  /**
   * Header kiểu Rocky: tầng 1 của khối ship là đuôi công thức Excel (",15,0)") nên không có chữ
   * "Shipping service"; tên zone có chú thích tiếng Việt; tầng 4 của cặp giá ghi MÃ NƯỚC ở cả 2 cột
   * thay vì "1st"/"Adding"; một cột khai 2 zone cố định ("US,WW").
   */
  private static final String ROCKY_CSV =
      String.join(
          "\n",
          ",,,,,,Production service,,\",15,0)\",,,,,,,,,",
          ",,,,,,Standard,,Economy,,Standard,,,,,,,",
          "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,Front Print Price,"
              + "\"US,WW\",,PL (Kế toán),,PL (Kế toán 13.4.26),,"
              + "\"IT,NL,AT (Kế toán 13.4.26)\",,US,",
          ",,,,,,,,1st,Adding,PL,PL,PL,PL,IT,IT,1st,Adding",
          "Apparel,Tee,S,Black,UKX,Rocky,$8.00 ,$3.00 ,$9.00 ,$1.00 ,$4.13 ,$0.14 ,$4.38 ,$0.15 ,"
              + "$6.01 ,$4.18 ,$7.00 ,Na");

  private static ShippingValue ship(ParsedSupplierRow row, ShippingMethod method, String zone) {
    return row.shippingPrices().stream()
        .filter(s -> method == s.method() && zone.equals(s.zone()))
        .findFirst()
        .orElseThrow(() -> new AssertionError("thiếu giá ship " + method + "|" + zone));
  }

  @Test
  void headerShipTầng1Hỏng_vẫnĐọcĐượcTheoMethodỞTầng2() {
    ParsedSupplierRow row = parser.parseSheet(new StringReader(ROCKY_CSV)).rows().get(0);

    // Base vẫn đọc bình thường.
    assertThat(row.blankPrice()).isEqualByComparingTo("8.00");
    assertThat(row.printFees()).containsEntry(SupplierFeeTypes.FRONT_PRINT, new BigDecimal("3.00"));
    // Zone có chú thích "(Kế toán …)" → cắt bỏ, ra đúng C_PL.
    assertThat(ship(row, ShippingMethod.STANDARD, "C_PL")).isNotNull();
  }

  @Test
  void zoneCóChúThíchTiếngViệt_cộtPhảiNhấtThắng() {
    ParsedSupplierRow row = parser.parseSheet(new StringReader(ROCKY_CSV)).rows().get(0);

    // 2 cột cùng zone C_PL: "PL (Kế toán)" 4.13/0.14 và "PL (Kế toán 13.4.26)" 4.38/0.15 → bản
    // bên PHẢI (mới hơn) thắng, đúng quy ước khối Update của file trả sup.
    ShippingValue pl = ship(row, ShippingMethod.STANDARD, "C_PL");
    assertThat(pl.firstAmount()).isEqualByComparingTo("4.38");
    assertThat(pl.addingAmount()).isEqualByComparingTo("0.15");
  }

  @Test
  void tầng4GhiMãNướcThayVì1stAdding_vẫnTáchĐúngFirstVàAdding() {
    ParsedSupplierRow row = parser.parseSheet(new StringReader(ROCKY_CSV)).rows().get(0);

    // Cặp cột "IT","IT": cột có TÊN zone = first, cột trống tên = adding.
    ShippingValue it = ship(row, ShippingMethod.STANDARD, "C_AT_IT_NL");
    assertThat(it.firstAmount()).isEqualByComparingTo("6.01");
    assertThat(it.addingAmount()).isEqualByComparingTo("4.18");
  }

  @Test
  void mộtCộtKhaiHaiZoneCốĐịnh_ápCùngGiáChoCảUsVàWw() {
    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(ROCKY_CSV));
    ParsedSupplierRow row = sheet.rows().get(0);

    for (String zone : new String[] {"US", "WW"}) {
      ShippingValue v = ship(row, ShippingMethod.ECONOMY, zone);
      assertThat(v.firstAmount()).isEqualByComparingTo("9.00");
      assertThat(v.addingAmount()).isEqualByComparingTo("1.00");
    }
    // US/WW là zone cố định → KHÔNG sinh membership (resolver tự fallback).
    assertThat(sheet.zones()).extracting(ZoneDef::zoneKey).containsExactly("C_PL", "C_AT_IT_NL");
  }

  /**
   * Header ghi mã nước KHÔNG theo ISO-2: bảng giá Snowdon ghi cột ship là "UK", còn cột COUNTRY của
   * Sale report chuẩn hoá ra "GB" — phải quy về GB, không thì zone lưu thành {@code C_UK} và đơn UK
   * tra không ra giá ship.
   */
  @Test
  void headerGhiUk_lưuThànhZoneGb() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,Shipping service,,",
            ",,,,,,Standard,,Standard,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,Front Print Price,"
                + "UK,,",
            ",,,,,,,,1st,Adding,",
            "Apparel,Tee,S,Black,UKX,Snowdon,$8.00 ,$3.00 ,$4.50 ,$1.20 ,");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));
    ParsedSupplierRow row = sheet.rows().get(0);

    assertThat(sheet.zones()).extracting(ZoneDef::zoneKey).containsExactly("C_GB");
    assertThat(sheet.zones().get(0).members()).containsExactly("GB");
    ShippingValue gb = ship(row, ShippingMethod.STANDARD, "C_GB");
    assertThat(gb.firstAmount()).isEqualByComparingTo("4.50");
    assertThat(gb.addingAmount()).isEqualByComparingTo("1.20");
  }

  /**
   * Bảng giá Champy ghi nhóm BANG XA của Mỹ gọn thành "US (AK,HI,PR,GU)" thay vì "US State (…)" —
   * phải ra zone {@code US_STATE}, KHÔNG được cắt ngoặc thành zone "US".
   *
   * <p>Trước đây nhãn này rơi vào nhánh cắt-chú-thích (nhánh cho "PL (Kế toán 13.4.26)") nên thành
   * zone "US" và ĐÈ giá US đất liền khai ở cột bên trái: mọi đơn Mỹ ăn giá bang xa.
   */
  @Test
  void headerGhiNhómBangTrongNgoặc_lưuThànhZoneUsState_khôngĐèGiáUsĐấtLiền() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,Shipping service,,,",
            ",,,,,,Standard,Standard,,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "US,,\"US (AK,HI,PR,GU)\",",
            ",,,,,,,1st,Adding,1st,Adding",
            "Apparel,Tee,S,Black,USX,Champy,$8.00 ,$7.30 ,$3.65 ,$10.30 ,$5.15 ");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));
    ParsedSupplierRow row = sheet.rows().get(0);

    assertThat(sheet.zones()).extracting(ZoneDef::zoneKey).containsExactly("US_STATE");
    assertThat(sheet.zones().get(0).kind()).isEqualTo(ZoneKind.US_STATE);
    assertThat(sheet.zones().get(0).members()).containsExactly("AK", "HI", "PR", "GU");

    ShippingValue us = ship(row, ShippingMethod.STANDARD, "US");
    assertThat(us.firstAmount()).isEqualByComparingTo("7.30");
    assertThat(us.addingAmount()).isEqualByComparingTo("3.65");
    ShippingValue states = ship(row, ShippingMethod.STANDARD, "US_STATE");
    assertThat(states.firstAmount()).isEqualByComparingTo("10.30");
    assertThat(states.addingAmount()).isEqualByComparingTo("5.15");
  }

  /**
   * Bảng giá OnePrint ghi nhóm nước dạng "chữ mô tả + ngoặc chứa mã": {@code Rest of EU
   * (PL,NL,FI,…)}. Phải ra nhóm country theo danh sách trong ngoặc.
   *
   * <p>Trước đây nhãn này không nhận ra là zone, mà cột lại nằm dưới group {@code Production
   * service} nên rơi vào nhánh "vùng in tự khai" → giá ship 10.99 bị lưu thành PHÍ MẶT IN {@code
   * REST_OF_EU} và cộng vào base.
   */
  @Test
  void nhãnChữMôTảKèmNgoặcChứaMãNước_lưuThànhNhómCountry() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,,",
            ",,,,,,Standard,Standard,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "\"Rest of EU (PL,NL,FI)\",,",
            ",,,,,,,1st,Adding,",
            "Apparel,Tee,S,Black,EUX,Pura,$8.00 ,$10.99 ,$5.99 ,");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));
    ParsedSupplierRow row = sheet.rows().get(0);

    assertThat(sheet.zones()).extracting(ZoneDef::zoneKey).containsExactly("C_FI_NL_PL");
    assertThat(sheet.zones().get(0).kind()).isEqualTo(ZoneKind.COUNTRY);
    assertThat(sheet.zones().get(0).members()).containsExactly("FI", "NL", "PL");
    // Giá vào ĐÚNG cột ship, KHÔNG thành phí mặt in.
    assertThat(row.printFees()).doesNotContainKey("REST_OF_EU");
    ShippingValue ship = ship(row, ShippingMethod.STANDARD, "C_FI_NL_PL");
    assertThat(ship.firstAmount()).isEqualByComparingTo("10.99");
    assertThat(ship.addingAmount()).isEqualByComparingTo("5.99");
  }

  /** Ngoặc là CHÚ THÍCH (không phải mã bang) thì vẫn cắt bỏ như trước, không thành US_STATE. */
  @Test
  void nhãnUsCóChúThíchTrongNgoặc_vẫnLàZoneUs() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,Shipping service,",
            ",,,,,,Standard,Standard,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "US (Kế toán 13.4.26),",
            ",,,,,,,1st,Adding",
            "Apparel,Tee,S,Black,USX,Champy,$8.00 ,$7.30 ,$3.65 ");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));

    assertThat(sheet.zones()).isEmpty();
    ShippingValue us = ship(sheet.rows().get(0), ShippingMethod.STANDARD, "US");
    assertThat(us.firstAmount()).isEqualByComparingTo("7.30");
  }

  @Test
  void headerGhiNhómCóUk_mọiMãVềIso2() {
    // "UK,IE" → zone gom 2 nước, mã UK quy về GB nên key sort theo GB.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,Shipping service,,",
            ",,,,,,Standard,,Standard,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,Front Print Price,"
                + "\"UK,IE\",,",
            ",,,,,,,,1st,Adding,",
            "Apparel,Tee,S,Black,UKX,Snowdon,$8.00 ,$3.00 ,$5.00 ,$1.00 ,");

    ParsedSupplierSheet sheet = parser.parseSheet(new StringReader(csv));

    assertThat(sheet.zones()).extracting(ZoneDef::zoneKey).containsExactly("C_GB_IE");
    assertThat(sheet.zones().get(0).members()).containsExactly("GB", "IE");
  }

  /**
   * Xưởng khai thêm VÙNG IN ngoài 4 vùng đã biết (file Snapfox: Left hem/Right hem, Yoke, Pouch
   * Pocket, Hood): key suy từ nhãn cột nên lưu được ngay, không phải sửa code. 4 vùng cũ giữ NGUYÊN
   * key để dữ liệu đã import không lệch.
   */
  @Test
  void vùngInMớiTrongKhốiProduction_tựSinhKeyTheoNhãn() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,,,,,,",
            ",,,,,,Standard,,,,,,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "Front Print Price,Back Print Price,Left hem/Right hem,Yoke,Pouch Pocket,Hood,"
                + "Neck Label",
            ",,,,,,,,,,,,,",
            "Apparel,Hoodie,S,Black,USH1,Snapfox,$8.00 ,$2.00 ,$2.50 ,$1.00 ,$1.25 ,$1.50 ,$1.75 ,$0.80 ");

    ParsedSupplierRow row = parser.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(row.blankPrice()).isEqualByComparingTo("8.00");
    // 4 vùng đã biết: key cũ không đổi.
    assertThat(row.printFees())
        .containsEntry(SupplierFeeTypes.FRONT_PRINT, new BigDecimal("2.00"))
        .containsEntry(SupplierFeeTypes.BACK_PRINT, new BigDecimal("2.50"))
        .containsEntry(SupplierFeeTypes.INSIDE_NECK_LABEL, new BigDecimal("0.80"));
    // Vùng mới: key suy từ nhãn.
    assertThat(row.printFees())
        .containsEntry("LEFT_HEM_RIGHT_HEM", new BigDecimal("1.00"))
        .containsEntry("YOKE", new BigDecimal("1.25"))
        .containsEntry("POUCH_POCKET", new BigDecimal("1.50"))
        .containsEntry("HOOD", new BigDecimal("1.75"));
  }

  /**
   * Cột "Surcharge …" có tên RIÊNG (phụ phí vùng in) vào phí MẶT IN theo tên cột; cột "Surcharge
   * 1st/adding Item" và "Surcharge/Pack" (tên chung) vẫn vào DỊCH VỤ THÊM với key ở tầng 2.
   *
   * <p>Trước đây mọi cột "Surcharge" đều vào dịch vụ thêm nên 2 cột Oversize của Snapfox cùng lấy
   * key từ tầng 2 ("Standard") → đè nhau thành một dịch vụ tên "STANDARD".
   */
  @Test
  void phụPhíVùngIn_vàoPhíMặtIn_cònSurchargeTênChung_vẫnLàDịchVụThêm() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,,,,,,Additional Service",
            ",,,,,,Standard,,,,,Priority,,Packing Slip",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "Front Print Price,Back Print Price,Surcharge Front Oversize,"
                + "Surcharge Back Oversize,Surcharge 1st Item,Surcharge adding Item,"
                + "Surcharge/Pack",
            ",,,,,,,,,,,,,",
            "Apparel,Hoodie,S,Black,USH1,Snapfox,$8.00 ,$2.00 ,$2.50 ,$1.85 ,$1.85 ,"
                + "$0.50 ,$0.25 ,$0.60 ");

    ParsedSupplierRow row = parser.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(row.printFees())
        .containsEntry(SupplierFeeTypes.FRONT_PRINT, new BigDecimal("2.00"))
        .containsEntry(SupplierFeeTypes.BACK_PRINT, new BigDecimal("2.50"))
        .containsEntry("SURCHARGE_FRONT_OVERSIZE", new BigDecimal("1.85"))
        .containsEntry("SURCHARGE_BACK_OVERSIZE", new BigDecimal("1.85"));
    assertThat(row.addons())
        .extracting(AddonValue::type, AddonValue::firstAmount, AddonValue::addingAmount)
        .containsExactlyInAnyOrder(
            tuple(SupplierFeeTypes.PRIORITY, new BigDecimal("0.50"), new BigDecimal("0.25")),
            tuple("PACKING_SLIP", new BigDecimal("0.60"), null));
    // Không còn dịch vụ rác tên "STANDARD" (nhãn tầng 2 của khối Production).
    assertThat(row.addons()).extracting(AddonValue::type).doesNotContain("STANDARD");
  }

  @Test
  void cộtNgoàiKhốiProduction_vẫnBịBỏNhưTrước() {
    // Cột "Note …" (group khác Production) không được thành phí mặt in.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production service,,Note 7.8.26",
            ",,,,,,Standard,,",
            "Category,Product Name,SIZE,COLOR,SHORT CODE,Location,Blank Price,"
                + "Front Print Price,Ghi chú kế toán",
            ",,,,,,,,",
            "Apparel,Tee,S,Black,USX,Snapfox,$8.00 ,$2.00 ,xem lại giá");

    ParsedSupplierRow row = parser.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(row.printFees()).containsOnlyKeys(SupplierFeeTypes.FRONT_PRINT);
  }

  @Test
  void ôNaCủaCộtShip_khôngGhiGiá() {
    ParsedSupplierRow row = parser.parseSheet(new StringReader(ROCKY_CSV)).rows().get(0);

    // Standard US: first 7.00, adding "Na" → không có adding.
    ShippingValue us = ship(row, ShippingMethod.STANDARD, "US");
    assertThat(us.firstAmount()).isEqualByComparingTo("7.00");
    assertThat(us.addingAmount()).isNull();
  }
}
