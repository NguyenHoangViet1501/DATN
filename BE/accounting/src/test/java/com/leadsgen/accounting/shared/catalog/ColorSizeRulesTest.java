package com.leadsgen.accounting.shared.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

/** Luật đọc cột Size/Color dùng chung cho import giá và import thuế. */
class ColorSizeRulesTest {

  @Test
  void nhanDangAllColor_caSoItVaSoNhieu() {
    assertThat(ColorSizeRules.isAllColor("All color")).isTrue();
    assertThat(ColorSizeRules.isAllColor("  all colors ")).isTrue();
    assertThat(ColorSizeRules.isAllColor("Black")).isFalse();
    assertThat(ColorSizeRules.isAllColor(null)).isFalse();
  }

  @Test
  void nhanDangRestColor_caBonCachViet() {
    assertThat(ColorSizeRules.isRestColor("The rest color")).isTrue();
    assertThat(ColorSizeRules.isRestColor("The rest colors")).isTrue();
    assertThat(ColorSizeRules.isRestColor("Rest color")).isTrue();
    assertThat(ColorSizeRules.isRestColor(" rest colors ")).isTrue();
    assertThat(ColorSizeRules.isRestColor("All color")).isFalse();
  }

  @Test
  void nhanDangAllSize() {
    assertThat(ColorSizeRules.isAllSize("All size")).isTrue();
    assertThat(ColorSizeRules.isAllSize("All sizes")).isTrue();
    assertThat(ColorSizeRules.isAllSize("2XL")).isFalse();
  }

  @Test
  void tachSizeVaMauGopTheoDauPhay() {
    assertThat(ColorSizeRules.splitSizes(" S, M ,L ")).containsExactly("S", "M", "L");
    assertThat(ColorSizeRules.splitSizes("")).isEmpty();
    assertThat(ColorSizeRules.splitColors("Ash, Black ,Sand"))
        .containsExactly("Ash", "Black", "Sand");
  }

  /** "All color"/"The rest color" là TỪ KHOÁ, không phải danh sách màu → không được tách ra. */
  @Test
  void tuKhoaKhongPhaiDanhSachMau() {
    assertThat(ColorSizeRules.splitColors("All color")).isEmpty();
    assertThat(ColorSizeRules.splitColors("The rest color")).isEmpty();
  }

  @Test
  void chuanHoaMau_boDauCachVaKyTuDacBiet() {
    assertThat(ColorSizeRules.normalizeColor("Forest Green")).isEqualTo("forestgreen");
    assertThat(ColorSizeRules.normalizeColor("Blue/Jean-2")).isEqualTo("bluejean2");
    assertThat(ColorSizeRules.normalizeColor(null)).isEmpty();
  }

  @Test
  void layTokenMauTuSku() {
    assertThat(ColorSizeRules.skuColorSegment("USG5000-ForestGreen-S")).isEqualTo("forestgreen");
    assertThat(ColorSizeRules.skuColorSegment("USG5000")).isEmpty();
    assertThat(ColorSizeRules.skuColorSegment(null)).isEmpty();
  }

  /** SKU là căn cứ CHÍNH: color_name lưu "Forest" nhưng SKU ghi "ForestGreen" thì vẫn khớp. */
  @Test
  void khopMau_theoSkuHoacColorName() {
    assertThat(ColorSizeRules.colorMatches("Forest Green", "Forest", "USG5000-ForestGreen-S"))
        .isTrue();
    assertThat(ColorSizeRules.colorMatches("Forest", "Forest", "USG5000-ForestGreen-S")).isTrue();
    // So bằng TUYỆT ĐỐI: "Forest" không được nhầm sang variant màu "Forest Green".
    assertThat(ColorSizeRules.colorMatches("Forest", "Forest Green", "USG5000-ForestGreen-S"))
        .isFalse();
    assertThat(ColorSizeRules.colorMatches("", "Black", "USG5000-Black-S")).isFalse();
  }

  @Test
  void nhanDangMauDaLietKeTuongMinh() {
    Set<String> explicit = Set.of("ash", "black");
    assertThat(ColorSizeRules.isExplicitColor("Black", "USG5000-Black-S", explicit)).isTrue();
    assertThat(ColorSizeRules.isExplicitColor("Sand", "USG5000-Sand-S", explicit)).isFalse();
  }
}
