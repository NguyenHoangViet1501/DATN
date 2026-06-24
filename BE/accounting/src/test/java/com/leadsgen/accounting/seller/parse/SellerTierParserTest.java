package com.leadsgen.accounting.seller.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.seller.dto.SellerTierRow;
import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class SellerTierParserTest {

  private final SellerTierParser parser = new SellerTierParser();

  private static final String HEADER =
      "S_ID,S_NAME,S_EMAIL,N_TIER,D_CREATE,D_UPDATE";

  private ParsedSellerSheet parse(String body) {
    return parser.parse((HEADER + "\n" + body).getBytes(StandardCharsets.UTF_8));
  }

  @Test
  void parsesValidRowsAndHandlesDateFormats() {
    String csv =
        "A555,Thinh Nguyen,thinh@leadsgen.asia,0,13-MAR-18,14-MAY-23\n"
            + "A796,,girangopro@gmail.com,5,2026-06-01 00:00:00,2026-06-30 23:59:59";

    ParsedSellerSheet sheet = parse(csv);

    assertThat(sheet.rows()).hasSize(2);
    assertThat(sheet.skipped()).isZero();

    SellerTierRow r1 = sheet.rows().get(0);
    assertThat(r1.sellerId()).isEqualTo("A555");
    assertThat(r1.sellerName()).isEqualTo("Thinh Nguyen");
    assertThat(r1.sellerEmail()).isEqualTo("thinh@leadsgen.asia");
    assertThat(r1.tier()).isEqualTo(0);
    assertThat(r1.effectiveFrom()).isEqualTo(LocalDateTime.of(2018, 3, 13, 0, 0));
    assertThat(r1.effectiveTo()).isEqualTo(LocalDateTime.of(2023, 5, 14, 0, 0));

    SellerTierRow r2 = sheet.rows().get(1);
    assertThat(r2.sellerId()).isEqualTo("A796");
    assertThat(r2.sellerName()).isEmpty();
    assertThat(r2.sellerEmail()).isEqualTo("girangopro@gmail.com");
    assertThat(r2.tier()).isEqualTo(5);
    assertThat(r2.effectiveFrom()).isEqualTo(LocalDateTime.of(2026, 6, 1, 0, 0));
    assertThat(r2.effectiveTo()).isEqualTo(LocalDateTime.of(2026, 6, 30, 23, 59, 59));
  }

  @Test
  void parsesAlternateHeaderSchema() {
    String header = "S_USER_ID,S_NAME,S_EMAIL,N_TIER,D_CREATE,D_EXPIRE";
    String csv = "A3416,Phuc Vinh,phucduong2601@gmail.com,1,01-JUN-26,30-JUN-26";
    
    ParsedSellerSheet sheet = parser.parse((header + "\n" + csv).getBytes(StandardCharsets.UTF_8));
    
    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isZero();
    
    SellerTierRow r = sheet.rows().get(0);
    assertThat(r.sellerId()).isEqualTo("A3416");
    assertThat(r.sellerName()).isEqualTo("Phuc Vinh");
    assertThat(r.effectiveFrom()).isEqualTo(LocalDateTime.of(2026, 6, 1, 0, 0));
    assertThat(r.effectiveTo()).isEqualTo(LocalDateTime.of(2026, 6, 30, 0, 0));
  }

  @Test
  void skipsRowWhenIdOrTierIsMissing() {
    String csv =
        ",Thinh Nguyen,thinh@leadsgen.asia,0,13-MAR-18,14-MAY-23\n"
            + "A796,,girangopro@gmail.com,,2026-06-01 00:00:00,2026-06-30 23:59:59\n"
            + "A797,Tuấn Đàm,dalila@gmail.com,invalid_tier,13-MAR-18,14-MAY-23";

    ParsedSellerSheet sheet = parse(csv);

    assertThat(sheet.rows()).isEmpty();
    assertThat(sheet.skipped()).isEqualTo(3);
  }
}
