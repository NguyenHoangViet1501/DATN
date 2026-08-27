package com.leadsgen.accounting.salereport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.salereport.exception.SaleReportImportException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class SaleReportParserTest {

  private final SaleReportParser parser = new SaleReportParser();

  @Test
  void parsesRealWorldDateFormats() {
    // Các định dạng ngày THỰC TẾ trong file report (gạch chéo, không giây, single-digit, MMM).
    assertThat(SaleReportParser.parseDateTime("5/6/2026 23:59"))
        .isEqualTo(LocalDateTime.of(2026, 6, 5, 23, 59));
    assertThat(SaleReportParser.parseDateTime("6/6/2026 0:30"))
        .isEqualTo(LocalDateTime.of(2026, 6, 6, 0, 30));
    assertThat(SaleReportParser.parseDateTime("6/6/2026 13:01"))
        .isEqualTo(LocalDateTime.of(2026, 6, 6, 13, 1));
    assertThat(SaleReportParser.parseDateTime("05-06-2026 00:56:48"))
        .isEqualTo(LocalDateTime.of(2026, 6, 5, 0, 56, 48));
    assertThat(SaleReportParser.parseDateTime("5-Jun-26"))
        .isEqualTo(LocalDateTime.of(2026, 6, 5, 0, 0));
    assertThat(SaleReportParser.parseDateTime("04-JUN-26"))
        .isEqualTo(LocalDateTime.of(2026, 6, 4, 0, 0));
    assertThat(SaleReportParser.parseDateTime("")).isNull();
    assertThat(SaleReportParser.parseDateTime("Na")).isNull();
  }

  private static final String HEADER =
      "S_ORDER_ID,PACKAGE_ID,SHIPPING_SEQ,BURGER_SKU,BGP_FF_SKU,PRODUCT,QUANTITY,"
          + "FRONT,BACK,OTHER_SIDES,S_PRODUCTION_METHOD,SCANLABEL,S_ADDITIONAL_SERVICE,"
          + "SELLER_ID,PARTNER_NAME,PAYMENT_DATE,D_ORDER,SELLER_PAID,BUYER_COST,"
          + "BUYER_SHIPPING_FEE,TAX";

  private ParsedSaleSheet parse(String body) {
    return parser.parse((HEADER + "\n" + body).getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void parsesRow_buildsSideAndAddonsJson_andTypedValues() {
    String row =
        "A36035-CT-5705001,VID2656115,1,USTG5000UL-Purple-2XL,USTG5000UL-Purple-2XL,Tee,2,"
            + "1,1,0,priority,\"ProActive Tracking\",\"[]\","
            + "A36035,TSC TTS,05-06-2026 00:00:15,04-JUN-26,9.25,8.75,0.50,0.00";

    ParsedSaleSheet sheet = parse(row);

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isZero();
    ParsedSaleRow r = sheet.rows().get(0);
    assertThat(r.orderId()).isEqualTo("A36035-CT-5705001");
    assertThat(r.packageId()).isEqualTo("VID2656115");
    assertThat(r.shippingSeq()).isEqualTo("1");
    assertThat(r.sku()).isEqualTo("USTG5000UL-Purple-2XL");
    assertThat(r.qty()).isEqualTo(2);
    assertThat(r.side()).isEqualTo("{\"front\":1,\"back\":1,\"other\":0}");
    assertThat(r.addons())
        .isEqualTo("{\"PRIORITY\":true,\"SCAN_LABEL\":true,\"ORDER_WITH_LABEL\":false}");
    assertThat(r.sellerPaid()).isEqualByComparingTo(new BigDecimal("9.25"));
    assertThat(r.systemBaseCost()).isEqualByComparingTo(new BigDecimal("8.75"));
    assertThat(r.systemShippingFee()).isEqualByComparingTo(new BigDecimal("0.50"));
    assertThat(r.systemTax()).isEqualByComparingTo(new BigDecimal("0.00"));
    assertThat(r.paymentDate()).isEqualTo(LocalDateTime.of(2026, 6, 5, 0, 0, 15));
    assertThat(r.orderDate()).isEqualTo(LocalDateTime.of(2026, 6, 4, 0, 0, 0));
  }

  @Test
  void addonsFalse_whenStandardAndNoScan() {
    String row =
        "A1-CT-1,P1,1,SKU-A,SKU-A,Tee,1,1,0,0,standard,,\"[]\","
            + "A1,MadEngine TTS,05-06-2026 00:00:15,04-JUN-26,6.85,6.35,0.50,0.00";

    ParsedSaleRow r = parse(row).rows().get(0);

    assertThat(r.addons())
        .isEqualTo("{\"PRIORITY\":false,\"SCAN_LABEL\":false,\"ORDER_WITH_LABEL\":false}");
    assertThat(r.side()).isEqualTo("{\"front\":1,\"back\":0,\"other\":0}");
  }

  @Test
  void parsesOrderWithLabel_fromAdditionalService() {
    String row =
        "A1-CT-1,P1,1,SKU-A,SKU-A,Tee,1,1,0,0,standard,,order_with_label,"
            + "A1,MadEngine TTS,05-06-2026 00:00:15,04-JUN-26,6.85,6.35,0.50,0.00";

    ParsedSaleRow r = parse(row).rows().get(0);

    assertThat(r.addons())
        .isEqualTo("{\"PRIORITY\":false,\"SCAN_LABEL\":false,\"ORDER_WITH_LABEL\":true}");
  }

  @Test
  void parsesAdditionalServices_asAddonKeys_vaProactiveChiMotCo() {
    // Đơn thật: SCANLABEL TRỐNG nhưng S_ADDITIONAL_SERVICE có "Gift Message,ProActive Tracking" →
    // SCAN_LABEL vẫn true (thu 0.5 như thường) + key GIFT_MESSAGE (0.25) → đơn đủ 0.75.
    String row =
        "A44536-CT-5840982,VID2760230,1,USTCC1717UL-Black-L,,Tee,2,1,0,,standard,,"
            + "\"Gift Message,ProActive Tracking\","
            + "A44536,TSC TTS,14-08-2026 00:24:55,13-08-2026 23:15:23,19.25,9,0.50,0.00";

    ParsedSaleRow r = parse(row).rows().get(0);

    assertThat(r.addons())
        .isEqualTo(
            "{\"PRIORITY\":false,\"SCAN_LABEL\":true,\"ORDER_WITH_LABEL\":false,"
                + "\"GIFT_MESSAGE\":true}");
  }

  @Test
  void proactiveOCaHaiCot_vanChiMotCo_khongThuHaiLan() {
    // SCANLABEL và S_ADDITIONAL_SERVICE cùng ghi ProActive → 1 cờ SCAN_LABEL, KHÔNG sinh thêm key
    // PROACTIVE_TRACKING (nếu có sẽ bị tính phí 2 lần).
    String row =
        "A1-CT-1,P1,1,SKU-A,SKU-A,Tee,1,1,0,0,standard,\"ProActive Tracking\","
            + "\"ProActive Tracking\","
            + "A1,TSC TTS,05-06-2026 00:00:15,04-JUN-26,6.85,6.35,0.50,0.00";

    ParsedSaleRow r = parse(row).rows().get(0);

    assertThat(r.addons())
        .isEqualTo("{\"PRIORITY\":false,\"SCAN_LABEL\":true,\"ORDER_WITH_LABEL\":false}");
  }

  @Test
  void rejectsWrongFormatFile_withFriendlyMessage() {
    // File sai (vd file thao tác tay): có header nhưng KHÔNG có cột khóa S_ORDER_ID/BURGER_SKU →
    // báo "sai định dạng" thay vì lộ raw exception của Commons CSV ra FE.
    String wrong =
        "Created Date,Payment Date,Order Type,Status,Order ID,Net Price,Tax,Discount\n"
            + "5/6/2026,5/6/2026,Drop,success,A1,10,1,0";

    assertThatThrownBy(() -> parser.parse(wrong.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(SaleReportImportException.class)
        .hasMessageContaining("sai định dạng");
  }

  @Test
  void parsesEvenWhenHeaderHasBlankAndExtraColumns() {
    // Header kèm cột rỗng + cột thừa (",," và "EXTRA") không được làm crash parse (trước đây
    // Commons
    // CSV ném "A header name is missing"). Vẫn đọc đúng dòng theo TÊN cột.
    String header =
        "S_ORDER_ID,PACKAGE_ID,SHIPPING_SEQ,BURGER_SKU,BGP_FF_SKU,PRODUCT,QUANTITY,"
            + "FRONT,BACK,OTHER_SIDES,S_PRODUCTION_METHOD,SCANLABEL,S_ADDITIONAL_SERVICE,"
            + "SELLER_ID,PARTNER_NAME,PAYMENT_DATE,D_ORDER,SELLER_PAID,BUYER_COST,"
            + "BUYER_SHIPPING_FEE,TAX,,EXTRA";
    String row =
        "A1-CT-1,P1,1,SKU-A,SKU-A,Tee,1,1,0,0,standard,,,"
            + "A1,TSC,05-06-2026 00:00:15,04-JUN-26,6.85,6.35,0.50,0.00,,junk";

    ParsedSaleSheet sheet = parser.parse((header + "\n" + row).getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.rows().get(0).orderId()).isEqualTo("A1-CT-1");
    assertThat(sheet.rows().get(0).sku()).isEqualTo("SKU-A");
  }

  @Test
  void skipsRow_missingSku() {
    String body =
        "A1-CT-1,P1,1,SKU-A,SKU-A,Tee,1,1,0,0,standard,,,A1,TSC,05-06-2026 00:00:15,04-JUN-26,6,6,0,0\n"
            + "A2-CT-2,P2,1,,,Tee,1,1,0,0,standard,,,A2,TSC,05-06-2026 00:00:15,04-JUN-26,6,6,0,0";

    ParsedSaleSheet sheet = parse(body);

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isEqualTo(1);
    assertThat(sheet.skipReasons()).hasSize(1);
  }

  @Test
  void parsesDiscountFallback() {
    String header = "S_ORDER_ID,PACKAGE_ID,SHIPPING_SEQ,BURGER_SKU,DISCOUNT,FULFILL_DISCOUNT";
    String row1 = "A1-CT-1,P1,1,SKU-A,1.50,2.50";
    String row2 = "A2-CT-2,P2,1,SKU-A,,2.50";
    String row3 = "A3-CT-3,P3,1,SKU-A,,";

    ParsedSaleSheet sheet =
        parser.parse(
            (header + "\n" + row1 + "\n" + row2 + "\n" + row3).getBytes(StandardCharsets.UTF_8));
    assertThat(sheet.rows()).hasSize(3);

    assertThat(sheet.rows().get(0).discount()).isEqualByComparingTo("1.50");
    assertThat(sheet.rows().get(1).discount()).isEqualByComparingTo("2.50");
    assertThat(sheet.rows().get(2).discount()).isNull();
  }

  @Test
  void readsOrderRefFromEitherColumnName() {
    // File export tay ghi S_REFERENCE_ORDER; query Oracle mới đổi tên thành REF_ORDER. Parser phải
    // đọc được CẢ HAI để không phải chọn một nguồn.
    String oldName = "S_ORDER_ID,BURGER_SKU,S_REFERENCE_ORDER\nO1,BG1,REF-CU\n";
    String newName = "S_ORDER_ID,BURGER_SKU,REF_ORDER\nO1,BG1,REF-MOI\n";
    String both = "S_ORDER_ID,BURGER_SKU,S_REFERENCE_ORDER,REF_ORDER\nO1,BG1,REF-CU,REF-MOI\n";
    String neither = "S_ORDER_ID,BURGER_SKU\nO1,BG1\n";

    assertThat(orderRefOf(oldName)).isEqualTo("REF-CU");
    assertThat(orderRefOf(newName)).isEqualTo("REF-MOI");
    // Có cả hai (file lai) → ưu tiên tên cũ, không nhân đôi dữ liệu.
    assertThat(orderRefOf(both)).isEqualTo("REF-CU");
    assertThat(orderRefOf(neither)).isNull();
  }

  private String orderRefOf(String csv) {
    return parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0).orderRef();
  }
}
