package com.leadsgen.accounting.salereport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Unit test cho suy partner từ đuôi shipping_group (logic thuần, không cần Spring context). */
class SaleReportImportServiceImplTest {

  // normalize("TSC TTS") = "tsctts"; normalize("Print Logistics US") = "printlogisticsus".
  private final Map<String, String> partnerIndex =
      Map.of("tsctts", "TSC TTS", "printlogisticsus", "Print Logistics US");

  @Test
  void partnerFromShippingGroup_matchesConcatenatedSuffixToLocationName() {
    // Đuôi "TSCTTS" viết liền vẫn khớp location "TSC TTS" (normalize bỏ dấu cách).
    assertThat(
            SaleReportImportServiceImpl.partnerFromShippingGroup("BGP-SG-77-TSCTTS", partnerIndex))
        .isEqualTo("TSC TTS");
    assertThat(
            SaleReportImportServiceImpl.partnerFromShippingGroup(
                "BGP-SG-107-PrintLogisticsUS", partnerIndex))
        .isEqualTo("Print Logistics US");
  }

  @Test
  void partnerFromShippingGroup_unknownSuffixReturnsRawSuffix() {
    assertThat(SaleReportImportServiceImpl.partnerFromShippingGroup("BGP-SG-9-Foo", partnerIndex))
        .isEqualTo("Foo");
  }

  @Test
  void partnerFromShippingGroup_noHyphenOrNullReturnsNull() {
    assertThat(SaleReportImportServiceImpl.partnerFromShippingGroup("NOHYPHEN", partnerIndex))
        .isNull();
    assertThat(SaleReportImportServiceImpl.partnerFromShippingGroup(null, partnerIndex)).isNull();
  }
}
