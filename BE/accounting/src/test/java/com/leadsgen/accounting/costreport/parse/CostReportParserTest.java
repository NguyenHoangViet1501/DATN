package com.leadsgen.accounting.costreport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CostReportParserTest {

  private final CostReportParser parser = new CostReportParser();

  @Test
  void parse_keepsOnlySixCostColumns() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE,SELLER_ID,BUYER_PAID\n"
            + "O1,P1,BSKU1,SSKU1,$3.50,1.20,A1,99.99\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.orderId()).isEqualTo("O1");
    assertThat(row.packageId()).isEqualTo("P1");
    assertThat(row.burgerSku()).isEqualTo("BSKU1");
    assertThat(row.supSku()).isEqualTo("SSKU1");
    assertThat(row.supCost()).isEqualByComparingTo("3.50");
    assertThat(row.supShippingFee()).isEqualByComparingTo("1.20");
  }

  @Test
  void parse_readsCountryAndShippingMethodFromReport() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,COUNTRY,S_SHIPPING_METHOD,SUP_COST\n"
            + "O1,P1,BSKU1,SSKU1,United States,expedited,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.country()).isEqualTo("United States");
    assertThat(row.shippingMethod()).isEqualTo("expedited");
  }

  @Test
  void parse_missingCountryAndShippingMethodColumnsBecomeNull() {
    // Report cũ không có 2 cột này — vẫn phải import được, chỉ để trống.
    String csv = "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST\n" + "O1,P1,BSKU1,SSKU1,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.country()).isNull();
    assertThat(row.shippingMethod()).isNull();
  }

  @Test
  void parse_readsStateAndKeepsRawSpelling() {
    // Cả 2 định dạng đều đặt tên STATE. Giữ NGUYÊN VĂN: report ghi sai chính tả "not proccesed" thì
    // cột này cũng phải ra đúng như file (đối soát khớp theo giá trị thô).
    // ADD_STATE (bang trong địa chỉ) chuẩn hoá ra "addstate" nên không bị lẫn với STATE.
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,STATE,ADD_STATE,SUP_COST\n"
            + "O1,P1,BSKU1,SSKU1,not proccesed,CA,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows().get(0).state()).isEqualTo("not proccesed");
  }

  @Test
  void parse_missingStateColumnBecomesNull() {
    // Report không có cột trạng thái — vẫn import được, chỉ để trống.
    String csv = "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST\n" + "O1,P1,BSKU1,SSKU1,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows().get(0).state()).isNull();
  }

  @Test
  void parse_readsOrderDateFromBothFormats() {
    // Ngày TẠO đơn — import invoice theo tháng lọc theo cột này. File cũ đặt tên D_ORDER, file mới
    // đặt tên "Created Date" (khác hẳn nhau nên phải có alias).
    String oldFormat =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,D_ORDER,SUP_COST\n"
            + "O1,P1,BSKU1,SSKU1,15/07/2026,3.50\n";
    String newFormat =
        "Order ID,Package ID,BG SKU,Sup SKU,Created Date,Supplier Cost\n"
            + "O1,P1,BSKU1,SSKU1,15/07/2026 10:30,3.50\n";

    assertThat(parser.parse(oldFormat.getBytes(StandardCharsets.UTF_8)).rows().get(0).orderDate())
        .isEqualTo(LocalDateTime.of(2026, 7, 15, 0, 0));
    assertThat(parser.parse(newFormat.getBytes(StandardCharsets.UTF_8)).rows().get(0).orderDate())
        .isEqualTo(LocalDateTime.of(2026, 7, 15, 10, 30));
  }

  @Test
  void parse_readsAcceptedDateFromBothFormats() {
    // Ngày DUYỆT đơn — import invoice theo tháng lọc theo cột này. File cũ D_ACCEPTED, file mới
    // "Date Accepted".
    String oldFormat =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,D_ACCEPTED,SUP_COST\n"
            + "O1,P1,BSKU1,SSKU1,20/07/2026,3.50\n";
    String newFormat =
        "Order ID,Package ID,BG SKU,Sup SKU,Date Accepted,Supplier Cost\n"
            + "O1,P1,BSKU1,SSKU1,20/07/2026 09:15,3.50\n";

    assertThat(
            parser.parse(oldFormat.getBytes(StandardCharsets.UTF_8)).rows().get(0).acceptedDate())
        .isEqualTo(LocalDateTime.of(2026, 7, 20, 0, 0));
    assertThat(
            parser.parse(newFormat.getBytes(StandardCharsets.UTF_8)).rows().get(0).acceptedDate())
        .isEqualTo(LocalDateTime.of(2026, 7, 20, 9, 15));
  }

  @Test
  void parse_missingAcceptedDateColumnBecomesNull() {
    // File report không có cột ngày duyệt — vẫn import được cho đối soát giá vốn thường.
    String csv = "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST\n" + "O1,P1,BSKU1,SSKU1,3.50\n";

    assertThat(parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0).acceptedDate())
        .isNull();
  }

  @Test
  void parse_missingOrderDateColumnBecomesNull() {
    // Report không có cột ngày tạo đơn — vẫn import được cho đối soát giá vốn thường (chỉ luồng
    // invoice theo tháng mới cần cột này để lọc).
    String csv = "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST\n" + "O1,P1,BSKU1,SSKU1,3.50\n";

    assertThat(parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0).orderDate())
        .isNull();
  }

  @Test
  void parse_skipsRowsMissingOrderIdOrBurgerSku() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE\n"
            + "O1,P1,BSKU1,SSKU1,3.50,1.20\n"
            + ",P2,BSKU2,SSKU2,4.00,2.00\n"
            + "O3,P3,,SSKU3,5.00,3.00\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isEqualTo(2);
  }

  @Test
  void parse_emptyOrNaCostBecomesNull() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE\n"
            + "O1,P1,BSKU1,SSKU1,,Na\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.supCost()).isNull();
    assertThat(row.supShippingFee()).isNull();
  }

  @Test
  void parse_matchesHeadersIgnoringCaseAndSeparators() {
    // Mỗi nơi xuất report đặt tên cột một kiểu: "payment date" phải khớp PAYMENT_DATE.
    String csv =
        "s order id,Package-Id,burger sku,Sup Sku,payment date\n"
            + "O1,P1,BSKU1,SSKU1,04/07/2026\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.orderId()).isEqualTo("O1");
    assertThat(row.packageId()).isEqualTo("P1");
    assertThat(row.supSku()).isEqualTo("SSKU1");
    assertThat(row.paymentDate()).isEqualTo(LocalDateTime.of(2026, 7, 4, 0, 0));
  }

  @Test
  void parse_readsTwoDigitYearAsTwentyFirstCentury() {
    String csv = "S_ORDER_ID,BURGER_SKU,PAYMENT_DATE\n" + "O1,BSKU1,04/07/26\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows().get(0).paymentDate()).isEqualTo(LocalDateTime.of(2026, 7, 4, 0, 0));
  }

  @Test
  void parse_rejectsFileWithoutRequiredHeaders() {
    // "Order ID" là bí danh hợp lệ của S_ORDER_ID nhưng thiếu cột SKU → vẫn phải từ chối.
    String csv = "Order ID,Cost\nO1,3.50\n";

    assertThatThrownBy(() -> parser.parse(csv.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("BURGER_SKU");
  }

  // ----- Định dạng file MỚI (Order ID / BG SKU / Supplier Cost…) -----

  @Test
  void parse_readsNewFormatColumnNames() {
    String csv =
        "Order ID,Package ID,BG SKU,Sup SKU,Country,Shipping Method,Shipping Seq,Supplier Cost,"
            + "Supplier Shipping Fee,Supplier Label Cost,Supplier Tax Cost,Payment Date,"
            + "Shipping Paid By\n"
            + "O1,P1,BSKU1,SSKU1,Canada,standard,2,10.85,11.99,.5,0.25,28-07-2026 00:43:35,PARTNER\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.orderId()).isEqualTo("O1");
    assertThat(row.packageId()).isEqualTo("P1");
    assertThat(row.burgerSku()).isEqualTo("BSKU1");
    assertThat(row.supSku()).isEqualTo("SSKU1");
    assertThat(row.country()).isEqualTo("Canada");
    assertThat(row.shippingMethod()).isEqualTo("standard");
    assertThat(row.shippingSeq()).isEqualTo("2");
    assertThat(row.supCost()).isEqualByComparingTo("10.85");
    assertThat(row.supShippingFee()).isEqualByComparingTo("11.99");
    // File mới ghi số lẻ dạng ".5" (không có số 0 đứng đầu).
    assertThat(row.supLabelCost()).isEqualByComparingTo("0.50");
    assertThat(row.supTaxCost()).isEqualByComparingTo("0.25");
    assertThat(row.paymentDate()).isEqualTo(LocalDateTime.of(2026, 7, 28, 0, 43, 35));
  }

  @Test
  void parse_newFormatCountsShipOnlyForPartner() {
    String csv =
        "Order ID,BG SKU,Supplier Cost,Shipping Paid By\n"
            + "O1,BSKU1,1.00,PARTNER\n"
            + "O2,BSKU2,2.00,GORI\n"
            + "O3,BSKU3,3.00,SELLER\n"
            + "O4,BSKU4,4.00,\n"
            + "O5,BSKU5,5.00,partner\n"
            + "O6,BSKU6,6.00,EASYPOST\n"
            + "O7,BSKU7,7.00,EasyPost\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    // GIỮ mọi dòng (không loại bỏ dòng nào) — chỉ khác nhau ở cờ tính phí ship.
    assertThat(sheet.rows()).hasSize(7);
    assertThat(sheet.skipped()).isZero();
    // Định dạng MỚI: tính ship khi ô RỖNG (O4) hoặc PARTNER (không phân biệt hoa/thường);
    // GORI/SELLER/EASYPOST đều KHÔNG tính.
    assertThat(sheet.rows())
        .extracting(ParsedCostRow::orderId, ParsedCostRow::countShippingFee)
        .containsExactly(
            tuple("O1", true),
            tuple("O2", false),
            tuple("O3", false),
            tuple("O4", true),
            tuple("O5", true),
            tuple("O6", false),
            tuple("O7", false));
    assertThat(sheet.shipExcluded()).isEqualTo(4);
    assertThat(sheet.rows().get(0).shippingPaidBy()).isEqualTo("PARTNER");
  }

  @Test
  void parse_oldFormatCountsShipOnlyForPartner() {
    // Định dạng CŨ dùng CÙNG luật với file mới: tính ship khi ô RỖNG hoặc PARTNER;
    // GORI/SELLER/EASYPOST không tính.
    String csv =
        "S_ORDER_ID,BURGER_SKU,SUP_COST,S_SHIPPING_PAID_BY\n"
            + "O1,BSKU1,1.00,SELLER\n"
            + "O2,BSKU2,2.00,GORI\n"
            + "O3,BSKU3,3.00,EASYPOST\n"
            + "O4,BSKU4,4.00,PARTNER\n"
            + "O5,BSKU5,5.00,\n"
            + "O6,BSKU6,6.00,partner\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows())
        .extracting(ParsedCostRow::orderId, ParsedCostRow::countShippingFee)
        .containsExactly(
            tuple("O1", false),
            tuple("O2", false),
            tuple("O3", false),
            tuple("O4", true),
            tuple("O5", true),
            tuple("O6", true));
    assertThat(sheet.shipExcluded()).isEqualTo(3);
  }

  @Test
  void parse_readsProductDetailColumnsFromOldFormat() {
    String csv =
        "S_ORDER_ID,BURGER_SKU,QUANTITY,SIDE,FRONT,BACK,OTHER_SIDES\n" + "O1,BSKU1,2,3,1,0,\n";

    ParsedCostRow row = parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0);

    assertThat(row.quantity()).isEqualTo(2);
    assertThat(row.side()).isEqualTo(3);
    assertThat(row.front()).isEqualTo(1);
    assertThat(row.back()).isZero();
    // Other sides thường để trống trong report → null (FE hiện "—"), không phải 0.
    assertThat(row.otherSides()).isNull();
  }

  @Test
  void parse_readsProductDetailColumnsFromNewFormat() {
    // Tên cột định dạng mới chỉ khác hoa/thường + khoảng trắng ("Other Sides" ↔ OTHER_SIDES) nên
    // normalizeHeader tự khớp, không cần khai alias.
    String csv = "Order ID,BG SKU,Quantity,Side,Front,Back,Other Sides\n" + "O1,BSKU1,1,2,1,1,4\n";

    ParsedCostRow row = parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0);

    assertThat(row.quantity()).isEqualTo(1);
    assertThat(row.side()).isEqualTo(2);
    assertThat(row.front()).isEqualTo(1);
    assertThat(row.back()).isEqualTo(1);
    assertThat(row.otherSides()).isEqualTo(4);
  }

  @Test
  void parse_missingProductDetailColumnsBecomeNull() {
    // Report cũ hơn không có 5 cột này → vẫn import được, chỉ để trống.
    String csv = "S_ORDER_ID,BURGER_SKU,SUP_COST\n" + "O1,BSKU1,3.50\n";

    ParsedCostRow row = parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0);

    assertThat(row.quantity()).isNull();
    assertThat(row.side()).isNull();
    assertThat(row.front()).isNull();
    assertThat(row.back()).isNull();
    assertThat(row.otherSides()).isNull();
  }

  @Test
  void parse_readsProductDetailWrittenAsDecimalFromXlsx() {
    // XLSX qua DataFormatter có thể ra "2.00" cho ô số nguyên → phải hiểu là 2, không thành null.
    String csv = "S_ORDER_ID,BURGER_SKU,QUANTITY,SIDE\n" + "O1,BSKU1,2.00,1.00\n";

    ParsedCostRow row = parser.parse(csv.getBytes(StandardCharsets.UTF_8)).rows().get(0);

    assertThat(row.quantity()).isEqualTo(2);
    assertThat(row.side()).isEqualTo(1);
  }

  @Test
  void parse_readsAccountingNegativeAmountAsNegative() {
    // File report KHÔNG có cột tổng để đối chiếu dấu (khác file xưởng) → ô ghi trong ngoặc đành
    // theo quy ước kế toán = âm. Quan trọng là không bị bỏ thành null.
    String csv = "S_ORDER_ID,BURGER_SKU,SUP_COST,SUP_SHIPPING_FEE\n" + "O1,BSKU1,($1.25),-0.04\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.supCost()).isEqualByComparingTo("-1.25");
    assertThat(row.supShippingFee()).isEqualByComparingTo("-0.04");
  }

  @Test
  void parse_withoutPaidByColumnCountsShipForEveryRow() {
    // File CŨ chưa bổ sung cột paid-by → tính phí ship như trước, không đổi hành vi.
    String csv = "S_ORDER_ID,BURGER_SKU,SUP_COST\n" + "O1,BSKU1,1.00\n" + "O2,BSKU2,2.00\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(2);
    assertThat(sheet.rows()).allMatch(ParsedCostRow::countShippingFee);
    assertThat(sheet.rows()).allSatisfy(r -> assertThat(r.shippingPaidBy()).isNull());
    assertThat(sheet.shipExcluded()).isZero();
  }
}
