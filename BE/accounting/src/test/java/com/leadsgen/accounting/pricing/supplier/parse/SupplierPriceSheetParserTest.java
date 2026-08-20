package com.leadsgen.accounting.pricing.supplier.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.io.StringReader;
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
}
