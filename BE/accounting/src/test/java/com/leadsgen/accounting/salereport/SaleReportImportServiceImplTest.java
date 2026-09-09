package com.leadsgen.accounting.salereport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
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

  // normalize("Swift POD") = "swiftpod" → id location.
  private final Map<String, String> locationIndex =
      Map.of("swiftpod", "LOC-SWIFT", "tsctts", "LOC-TSC", "oneprintus", "LOC-ONEPRINT");

  /** Không có bằng chứng SKU (map rỗng) → giữ hành vi cũ: cột PARTNER_NAME gốc thắng. */
  @Test
  void resolveLocation_uuTienCotPartnerNameGoc() {
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(
                "TSC TTS", "Swift POD", locationIndex, Set.of()))
        .isEqualTo("LOC-TSC");
  }

  @Test
  void resolveLocation_fallbackSangPartnerSuyTuShippingGroup() {
    // File KHÔNG điền cột PARTNER_NAME → trước đây location_id = null, đối soát phải đoán variant
    // theo SKU trần và bốc nhầm xưởng (mất giá ship). Nay lấy partner suy từ shipping_group.
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(null, "Swift POD", locationIndex, Set.of()))
        .isEqualTo("LOC-SWIFT");
    assertThat(
            SaleReportImportServiceImpl.resolveLocation("  ", "Swift POD", locationIndex, Set.of()))
        .isEqualTo("LOC-SWIFT");
  }

  @Test
  void resolveLocation_khongKhopCaHaiThiNull() {
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(null, "Xuong La", locationIndex, Set.of()))
        .isNull();
    assertThat(SaleReportImportServiceImpl.resolveLocation(null, null, locationIndex, Set.of()))
        .isNull();
  }

  /**
   * Ca thật A25226-CT-5879224: file ghi PARTNER_NAME "OnePrint US" nhưng shipping_group
   * "BGP-SG-18-SwiftPOD", và SKU chỉ có ở Swift POD. Trước đây chọn OnePrint US → đối soát không
   * tìm được variant ở xưởng đó → fallback SKU trần bốc variant xưởng thứ ba (ship 6.75 thay vì
   * 7.99).
   */
  @Test
  void resolveLocation_cotGocKhongBanSku_thiChonXuongTheoShippingGroup() {
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(
                "OnePrint US", "Swift POD", locationIndex, Set.of("LOC-SWIFT")))
        .isEqualTo("LOC-SWIFT");
  }

  /**
   * Ca ngược chiều (Snapfox / 240Express): cột gốc CÓ bán SKU thì giữ cột gốc, không được đảo ưu
   * tiên sang shipping_group — nếu đảo cứng, những dòng này sẽ sai.
   */
  @Test
  void resolveLocation_cotGocCoBanSku_thiGiuCotGocDuGroupKhac() {
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(
                "TSC TTS", "Swift POD", locationIndex, Set.of("LOC-TSC", "LOC-SWIFT")))
        .isEqualTo("LOC-TSC");
  }

  /** Không ứng viên nào bán SKU → không có bằng chứng → giữ hành vi cũ (cột gốc). */
  @Test
  void resolveLocation_khongUngVienNaoBanSku_thiGiuHanhViCu() {
    assertThat(
            SaleReportImportServiceImpl.resolveLocation(
                "OnePrint US", "Swift POD", locationIndex, Set.of("LOC-KHAC")))
        .isEqualTo("LOC-ONEPRINT");
  }

  @Test
  void locationsHavingSku_gopCaSkuVaFfSku() {
    Map<String, Set<String>> map =
        Map.of("BURGER-1", Set.of("LOC-A"), "FF-1", Set.of("LOC-B", "LOC-A"));

    assertThat(SaleReportImportServiceImpl.locationsHavingSku("BURGER-1", "FF-1", map))
        .containsExactlyInAnyOrder("LOC-A", "LOC-B");
    assertThat(SaleReportImportServiceImpl.locationsHavingSku("BURGER-1", null, map))
        .containsExactly("LOC-A");
    assertThat(SaleReportImportServiceImpl.locationsHavingSku("LA", "LA2", map)).isEmpty();
  }
}
