package com.leadsgen.accounting.pricing.supplier.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierFeeTypes;
import java.io.FileReader;
import java.io.Reader;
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
}
