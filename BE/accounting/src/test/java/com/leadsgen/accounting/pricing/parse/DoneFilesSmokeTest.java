package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.FileReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Smoke test các file giá ĐÃ IMPORT (thư mục excel_data_examples/csv/done) qua đúng luồng dispatch
 * ({@link PriceSheetParserRouter}). Bảo chứng thay đổi parser KHÔNG làm hỏng file đã import. Skip
 * khi thiếu data (CI chưa mount). KHÔNG thay thế golden test qua DB (PR1) — chỉ là lưới chặn ở tầng
 * parser.
 */
class DoneFilesSmokeTest {

  private static final Path DONE = Path.of("../../excel_data_examples/csv/done");
  private final PriceSheetParserRouter router =
      new PriceSheetParserRouter(
          new PriceSheetParser(),
          new SnowdonPriceParser(),
          new RockyPriceParser(),
          new PuraPriceParser(),
          new NevisPriceParser(),
          new HattaPriceParser(),
          new EmoryPriceParser(),
          new MoraineSubDimensionPriceParser());

  private void assertHealthy(String name, boolean expectDesignFee) throws Exception {
    assumeTrue(Files.exists(DONE.resolve(name)), "thiếu data: " + name);
    ParsedPriceSheet s;
    try (Reader r = new FileReader(DONE.resolve(name).toFile(), StandardCharsets.UTF_8)) {
      s = router.parseSheet(r);
    }
    assertThat(s.rows()).as("%s có dòng giá", name).isNotEmpty();
    assertThat(s.rows().stream().anyMatch(r -> r.tierPrices().get(TierCode.STARTER) != null))
        .as("%s có tier Starter", name)
        .isTrue();
    boolean hasDesign =
        s.rows().stream()
            .anyMatch(
                r -> r.addons().stream().anyMatch(a -> AddonType.DESIGN_FEE.equals(a.type())));
    assertThat(hasDesign).as("%s DESIGN_FEE", name).isEqualTo(expectDesignFee);
  }

  @Test
  void sáuFileChuẩn_quaParserChuẩn() throws Exception {
    // 6 file 1 khối US/USD → router chọn parser chuẩn, KHÔNG sinh DESIGN_FEE.
    for (String f :
        List.of(
            "Giá bán Matterhorn - TSC.csv",
            "Giá bán Grand - MadEngine.csv",
            "Giá bán Denali - SwiftPod.csv",
            "Giá bán Zion (US)-AnPrints.csv",
            "Bảng giá Dev Vận hành 2026 - Giá bán Vega-Dimona.csv",
            "Bảng giá Dev Vận hành 2026 - Giá bán Vini - Gearment.csv")) {
      assertHealthy(f, false);
    }
  }

  @Test
  void snowdon_quaParserRiêng_cóDesignFee() throws Exception {
    // Snowdon 2 khối £→$ → router chọn SnowdonPriceParser → CÓ DESIGN_FEE, tier lấy giá USD.
    assertHealthy("Bảng giá Dev Vận hành 2026 - Giá bán Snowdon - Beeful UK.csv", true);
  }
}
