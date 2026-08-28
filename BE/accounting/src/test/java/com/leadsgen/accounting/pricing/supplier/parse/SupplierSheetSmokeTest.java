package com.leadsgen.accounting.pricing.supplier.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.io.FileReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Smoke test trên file bảng giá trả sup THẬT (doc/). Skip khi thiếu data (CI chưa mount) — lưới
 * chặn ở tầng parser cho các thay đổi sau này.
 */
class SupplierSheetSmokeTest {

  private static final Path FILE = Path.of("../../doc/Bảng giá Dev Vận hành 2026 - TSC.csv");

  private final SupplierPriceSheetParser parser = new SupplierPriceSheetParser();

  @Test
  void fileTsc_đọcĐủDòngVàGiá() throws Exception {
    assumeTrue(Files.exists(FILE), "thiếu data: " + FILE);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(FILE.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();
    assertThat(sheet.rows()).allSatisfy(r -> assertThat(r.shortcode()).isNotBlank());
    assertThat(sheet.rows().stream().filter(r -> r.blankPrice() != null))
        .as("có giá blank")
        .isNotEmpty();
    assertThat(sheet.rows().stream().filter(r -> r.weightGram() != null))
        .as("có weight (gram)")
        .isNotEmpty();
    assertThat(
            sheet.rows().stream()
                .filter(r -> r.printFees().containsKey(SupplierFeeTypes.FRONT_PRINT)))
        .as("có phí in mặt trước")
        .isNotEmpty();
    assertThat(
            sheet.rows().stream()
                .filter(
                    r ->
                        r.addons().stream()
                            .anyMatch(a -> SupplierFeeTypes.ORDER_WITH_LABEL.equals(a.type()))))
        .as("có phí Label")
        .isNotEmpty();
    assertThat(sheet.rows().stream().flatMap(r -> r.printFees().keySet().stream()).distinct())
        .contains(
            SupplierFeeTypes.FRONT_PRINT,
            SupplierFeeTypes.BACK_PRINT,
            SupplierFeeTypes.INSIDE_NECK_LABEL);
    assertThat(
            sheet.rows().stream().flatMap(r -> r.addons().stream().map(a -> a.type())).distinct())
        .contains(
            SupplierFeeTypes.PRIORITY,
            SupplierFeeTypes.ORDER_WITH_LABEL,
            "PACKING_SLIP",
            "GIFT_MESSAGE",
            "STICKER_2X2",
            "ON_DEMAND_INSERT_PACK");
    // TSC: không có cột ship, không có ProActive Tracking.
    assertThat(sheet.zones()).isEmpty();
    assertThat(sheet.rows()).allSatisfy(r -> assertThat(r.shippingPrices()).isEmpty());
  }

  private static final Path ROCKY = Path.of("../../doc/Giá Sup - Print Logistic 26.3.25.csv");

  /**
   * File Rocky: header khối ship KHÔNG có chữ "Shipping service" (ô tầng 1 là đuôi công thức
   * Excel), tên zone có chú thích "(Kế toán …)", tầng 4 ghi mã nước thay cho "1st/Adding", và cùng
   * một zone khai ở nhiều cột theo đợt.
   */
  @Test
  void fileRocky_đọcĐượcGiáShipTheoTừngNước() throws Exception {
    assumeTrue(Files.exists(ROCKY), "thiếu data: " + ROCKY);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(ROCKY.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();
    assertThat(sheet.rows()).allSatisfy(r -> assertThat(r.shortcode()).isNotBlank());
    assertThat(sheet.rows().stream().map(ParsedSupplierRow::locationLabel).distinct())
        .containsExactlyInAnyOrder("Rocky", "Rocky UK");
    assertThat(sheet.zones().stream().map(ZoneDef::zoneKey))
        .contains("C_PL", "C_DE", "C_FR", "C_GB", "C_MT", "C_AT_IT_NL");

    ParsedSupplierRow first = sheet.rows().get(0);
    // Zone C_PL khai ở 2 cột ("PL (Kế toán)" 4.13/0.14 và "PL (Kế toán 13.4.26)" 4.38/0.15) →
    // cột PHẢI NHẤT thắng.
    ShippingValue pl =
        first.shippingPrices().stream()
            .filter(s -> ShippingMethod.STANDARD == s.method() && "C_PL".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(pl.firstAmount()).isEqualByComparingTo("4.38");
    assertThat(pl.addingAmount()).isEqualByComparingTo("0.15");
    // GB có tới 4 đợt: bản mới nhất (17.8.26) thắng.
    ShippingValue gb =
        first.shippingPrices().stream()
            .filter(s -> ShippingMethod.STANDARD == s.method() && "C_GB".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(gb.firstAmount()).isEqualByComparingTo("6.31");
    assertThat(gb.addingAmount()).isEqualByComparingTo("4.18");
  }

  private static final Path BREVA = Path.of("../../doc/Giá sup - Print Logistic US.csv");

  /**
   * File Breva: phí in khai theo THỨ TỰ mặt ("1st/2nd Print Price") nên sinh key riêng chứ KHÔNG
   * map về FRONT/BACK; cột cổ chỉ ghi "Neck Label" (không có chữ "Inside") vẫn phải lưu được.
   */
  @Test
  void fileBreva_đọcGiáMặt1Mặt2VàNeckLabel() throws Exception {
    assumeTrue(Files.exists(BREVA), "thiếu data: " + BREVA);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(BREVA.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();
    assertThat(sheet.rows().stream().map(ParsedSupplierRow::locationLabel).distinct())
        .containsExactly("Breva");
    // Không có cột ship nào.
    assertThat(sheet.zones()).isEmpty();
    assertThat(sheet.rows()).allSatisfy(r -> assertThat(r.shippingPrices()).isEmpty());

    ParsedSupplierRow first = sheet.rows().get(0);
    assertThat(first.shortcode()).isEqualTo("USG5000");
    assertThat(first.blankPrice()).isEqualByComparingTo("2.33");
    assertThat(first.printFees())
        .containsEntry(SupplierFeeTypes.FIRST_PRINT, new BigDecimal("2.67"))
        .containsEntry(SupplierFeeTypes.SECOND_PRINT, new BigDecimal("3.56"))
        .doesNotContainKey(SupplierFeeTypes.FRONT_PRINT)
        .doesNotContainKey(SupplierFeeTypes.BACK_PRINT);
    // Cột "Neck Label" của xưởng này toàn "Na" nên không có giá, nhưng nhãn đã được NHẬN DẠNG —
    // khoá hành vi bằng file TSC ("Inside Neck Label/Item") ở test trên.
    assertThat(
            sheet.rows().stream()
                .anyMatch(
                    r ->
                        r.addons().stream()
                            .anyMatch(a -> SupplierFeeTypes.ORDER_WITH_LABEL.equals(a.type()))))
        .as("có phí Label ở một số dòng")
        .isTrue();
  }

  private static final Path CHAMPY = Path.of("../../doc/Giá Sup - Champy.csv");

  /**
   * File Champy: khai giá ship theo 5 NHÓM NƯỚC thật (không chỉ US/WW như các xưởng trước) và ghi
   * nhóm bang xa của Mỹ gọn thành "US (AK,HI,PR,GU)" — nhãn này từng bị cắt ngoặc thành zone "US"
   * và ĐÈ giá US đất liền (7.30 → 10.30 cho mọi đơn Mỹ).
   */
  @Test
  void fileChampy_táchĐúngUsĐấtLiềnVàNhómBangXa() throws Exception {
    assumeTrue(Files.exists(CHAMPY), "thiếu data: " + CHAMPY);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(CHAMPY.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();
    assertThat(sheet.rows().stream().map(ParsedSupplierRow::locationLabel).distinct())
        .containsExactly("China");
    assertThat(sheet.zones().stream().map(ZoneDef::zoneKey))
        .contains("US_STATE", "C_AU_NZ", "C_CN", "C_CA", "C_HK_ID_JP_KP_MO_MY_PH_SG_TH_TW_VN");

    ParsedSupplierRow first = sheet.rows().get(0);
    ShippingValue us =
        first.shippingPrices().stream()
            .filter(s -> ShippingMethod.STANDARD == s.method() && "US".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(us.firstAmount()).isEqualByComparingTo("7.30");
    ShippingValue states =
        first.shippingPrices().stream()
            .filter(s -> ShippingMethod.STANDARD == s.method() && "US_STATE".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(states.firstAmount()).isEqualByComparingTo("10.30");
    // Xưởng chỉ khai Blank price, mọi cột in/label/priority đều "Na".
    assertThat(first.blankPrice()).isEqualByComparingTo("9.72");
    assertThat(first.printFees()).isEmpty();
    assertThat(first.addons()).isEmpty();
  }

  private static final Path ONEPRINT = Path.of("../../doc/Giá Sup - OnePrint (FR-EU).csv");

  /**
   * File OnePrint (Pura, xưởng EU): khối ship nằm dưới group {@code Production service} (không có
   * chữ "Shipping service"), và một cột ghi nhóm nước dạng "chữ mô tả + ngoặc chứa mã": {@code Rest
   * of EU (PL,NL,FI,…,BG)} — 17 nước.
   *
   * <p>Trước khi sửa, cột đó không nhận ra là zone nên rơi vào nhánh "vùng in tự khai" và giá ship
   * 10.99 bị lưu thành PHÍ MẶT IN {@code REST_OF_EU}, cộng thẳng vào base.
   */
  @Test
  void fileOnePrint_đọcNhómNướcGhiKèmChữMôTả() throws Exception {
    assumeTrue(Files.exists(ONEPRINT), "thiếu data: " + ONEPRINT);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(ONEPRINT.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();
    assertThat(sheet.rows().stream().map(ParsedSupplierRow::locationLabel).distinct())
        .containsExactly("Pura");
    assertThat(sheet.zones().stream().map(ZoneDef::zoneKey))
        .contains(
            "C_DE_FR_GB",
            "C_AT_BE_DK_ES_IE_IT_SE",
            "C_BG_CY_CZ_EE_FI_GR_HR_HU_LT_LU_LV_NL_PL_PT_RO_SI_SK");

    ParsedSupplierRow first = sheet.rows().get(0);
    ShippingValue restOfEu =
        first.shippingPrices().stream()
            .filter(
                s ->
                    ShippingMethod.STANDARD == s.method()
                        && "C_BG_CY_CZ_EE_FI_GR_HR_HU_LT_LU_LV_NL_PL_PT_RO_SI_SK".equals(s.zone()))
            .findFirst()
            .orElseThrow();
    assertThat(restOfEu.firstAmount()).isEqualByComparingTo("10.99");
    assertThat(restOfEu.addingAmount()).isEqualByComparingTo("5.99");
    // KHÔNG được lưu thành phí mặt in.
    assertThat(sheet.rows().stream().flatMap(r -> r.printFees().keySet().stream()).distinct())
        .doesNotContain("REST_OF_EU");
    // Cột US, WW của file này toàn "Na" → không sinh giá nào.
    assertThat(sheet.rows().stream().flatMap(r -> r.shippingPrices().stream()))
        .noneMatch(s -> "US".equals(s.zone()) || "WW".equals(s.zone()));
  }

  private static final Path SNAPFOX = Path.of("../../doc/Giá Sup - Snapfox (US).csv");

  /**
   * File Snapfox khai thêm 4 VÙNG IN ngoài bộ đã biết (Left hem/Right hem, Yoke, Pouch Pocket,
   * Hood) — trước đây parser bỏ hẳn các cột này, giờ lưu được với key suy từ nhãn.
   *
   * <p>Chỉ 2 vùng có GIÁ thật trong file: Pouch Pocket và Hood (16/102 dòng, {@code $2.00}). Cột
   * "Left hem/Right hem" và "Yoke" xưởng để "Na" hết nên không sinh key — đúng luật "Na = không có
   * giá". Việc 4 nhãn đều map đúng key được khoá ở {@code SupplierPriceSheetParserTest}.
   */
  @Test
  void fileSnapfox_đọcĐượcCácVùngInMới() throws Exception {
    assumeTrue(Files.exists(SNAPFOX), "thiếu data: " + SNAPFOX);
    ParsedSupplierSheet sheet;
    try (Reader reader = new FileReader(SNAPFOX.toFile(), StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    }
    assertThat(sheet.rows()).isNotEmpty();

    assertThat(sheet.rows().stream().flatMap(r -> r.printFees().keySet().stream()).distinct())
        .contains(
            SupplierFeeTypes.FRONT_PRINT,
            SupplierFeeTypes.BACK_PRINT,
            SupplierFeeTypes.SLEEVE_PRINT,
            SupplierFeeTypes.INSIDE_NECK_LABEL,
            "POUCH_POCKET",
            "HOOD",
            "SURCHARGE_FRONT_OVERSIZE",
            "SURCHARGE_BACK_OVERSIZE");
    // 2 cột phụ phí Oversize là 2 KEY RIÊNG (trước đây gộp thành dịch vụ thêm tên "STANDARD").
    assertThat(
            sheet.rows().stream()
                .filter(r -> r.printFees().get("SURCHARGE_FRONT_OVERSIZE") != null))
        .as("có dòng khai phụ phí Front Oversize")
        .isNotEmpty();
    assertThat(
            sheet.rows().stream().flatMap(r -> r.addons().stream().map(a -> a.type())).distinct())
        .doesNotContain("STANDARD");
    // Vùng mới phải có GIÁ thật, không chỉ có key.
    assertThat(sheet.rows().stream().filter(r -> r.printFees().get("HOOD") != null))
        .as("có dòng khai giá Hood")
        .isNotEmpty();
    assertThat(sheet.rows().stream().filter(r -> r.printFees().get("POUCH_POCKET") != null))
        .as("có dòng khai giá Pouch Pocket")
        .isNotEmpty();
    // 2 cột xưởng để "Na" hết → KHÔNG sinh key rỗng.
    assertThat(sheet.rows().stream().flatMap(r -> r.printFees().keySet().stream()).distinct())
        .doesNotContain("LEFT_HEM_RIGHT_HEM", "YOKE");
  }
}
