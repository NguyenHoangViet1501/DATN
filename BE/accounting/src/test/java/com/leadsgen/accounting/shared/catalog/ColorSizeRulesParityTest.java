package com.leadsgen.accounting.shared.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Chốt rằng {@link ColorSizeRules} cho ra ĐÚNG kết quả như bản cài đặt CŨ nằm trong module giá
 * (VariantResolver / ParsedPriceRow) trước khi tách ra dùng chung.
 *
 * <p>Bản cũ được chép nguyên văn xuống đây làm mốc so sánh và KHÔNG được sửa. Bảng giá đang khớp
 * thực tế (Denali phân màu rất chi tiết, nhiều màu có giá riêng) nên nếu ai đó chỉnh luật dùng
 * chung làm lệch hành vi của bên giá, test này phải đỏ trước khi kịp ra prod.
 */
class ColorSizeRulesParityTest {

  /** Ô Color/Size gặp thật trong các file giá (đặc biệt Denali) + các ca biên. */
  private static final List<String> COLOR_SAMPLES =
      Arrays.asList(
          null,
          "",
          "   ",
          "Black",
          " Black ",
          "Forest Green",
          "Dark Grey Heather",
          "Blue Jean",
          "CaroliNa Blue",
          "Antique Cherry Red",
          "Tie Dye Cotton Candy",
          "Black Camo",
          "All color",
          "All colors",
          "all COLOR",
          " All color ",
          "The rest color",
          "The rest colors",
          "Rest color",
          "Rest colors",
          "the REST color",
          "Ash,Black,Charcoal",
          " Ash , Black ,, Charcoal ",
          "Ash,Black,Cardinal Red,Daisy,Dark Heather,Irish Green,Light Blue,Light Pink,Lime,"
              + "Maroon,Navy,Orange,Red,Royal,Sapphire,Sport Grey,Purple,Azalea,Charcoal,"
              + "Dark Chocolate,Forest Green,Sand,White",
          "All color, Black",
          "The rest color, Black",
          "Blue/Jean",
          "Grey-Heather",
          ",",
          "Natural,White,Natural,White");

  private static final List<String> SKU_SAMPLES =
      Arrays.asList(
          null,
          "",
          "USG5000",
          "USG5000-Black-S",
          "USG5000-ForestGreen-S",
          "USG5000-Forest-S",
          "USG5000-DarkGreyHeather-2XL",
          "USG5000-Blue-Jean-S",
          "USMG5000UL-Ash-3XL",
          "-Black-",
          "-Black",
          "Black-",
          "USG5000--S");

  private static final List<String> SIZE_SAMPLES =
      Arrays.asList(
          null,
          "",
          " ",
          "S",
          "2XL",
          "One Size",
          "5-6T",
          "11oz",
          "All size",
          "All sizes",
          " all SIZES ",
          "S,M,L",
          " S , M ,, L ");

  @Test
  void isAllColor_giongBanCu() {
    for (String c : COLOR_SAMPLES) {
      assertThat(ColorSizeRules.isAllColor(c)).as("isAllColor(%s)", c).isEqualTo(oldIsAllColor(c));
    }
  }

  @Test
  void isRestColor_giongBanCu() {
    for (String c : COLOR_SAMPLES) {
      assertThat(ColorSizeRules.isRestColor(c))
          .as("isRestColor(%s)", c)
          .isEqualTo(oldIsRestColor(c));
    }
  }

  @Test
  void isAllSize_giongBanCu() {
    for (String s : SIZE_SAMPLES) {
      assertThat(ColorSizeRules.isAllSize(s)).as("isAllSize(%s)", s).isEqualTo(oldIsAllSize(s));
    }
  }

  @Test
  void normalizeColor_giongBanCu() {
    for (String c : COLOR_SAMPLES) {
      assertThat(ColorSizeRules.normalizeColor(c))
          .as("normalizeColor(%s)", c)
          .isEqualTo(oldNormalizeColor(c));
    }
  }

  @Test
  void skuColorSegment_giongBanCu() {
    for (String sku : SKU_SAMPLES) {
      assertThat(ColorSizeRules.skuColorSegment(sku))
          .as("skuColorSegment(%s)", sku)
          .isEqualTo(oldSkuColorSegment(sku));
    }
  }

  /** Toàn bộ ma trận (ô màu × color_name × sku) — đây là phép khớp quyết định giá vào SKU nào. */
  @Test
  void colorMatches_giongBanCu_trenMoiToHop() {
    for (String fileColor : COLOR_SAMPLES) {
      for (String colorName : COLOR_SAMPLES) {
        for (String sku : SKU_SAMPLES) {
          assertThat(ColorSizeRules.colorMatches(fileColor, colorName, sku))
              .as("colorMatches(%s, %s, %s)", fileColor, colorName, sku)
              .isEqualTo(oldColorMatches(fileColor, colorName, sku));
        }
      }
    }
  }

  /** Phép loại màu của dòng "The rest color". */
  @Test
  void isExplicitColor_giongBanCu() {
    List<Set<String>> excludedSets =
        List.of(
            Set.of(),
            Set.of("black"),
            Set.of("black", "ash", "forestgreen"),
            Set.of("darkgreyheather"),
            Set.of("bluejean"));
    for (Set<String> excluded : excludedSets) {
      for (String colorName : COLOR_SAMPLES) {
        for (String sku : SKU_SAMPLES) {
          assertThat(ColorSizeRules.isExplicitColor(colorName, sku, excluded))
              .as("isExplicitColor(%s, %s, %s)", colorName, sku, excluded)
              .isEqualTo(oldIsExplicit(colorName, sku, excluded));
        }
      }
    }
  }

  /**
   * Tách ô màu nhiều màu. Bản cũ tách ngay trong {@code explodeColors} và CHỈ chạy khi ô màu không
   * phải "All color" và có dấu phẩy — nên so trong đúng điều kiện đó.
   */
  @Test
  void tachDanhSachMau_giongBanCu_trongDungDieuKienExplode() {
    for (String c : COLOR_SAMPLES) {
      boolean explodes = !oldIsAllColor(c) && c != null && c.contains(",");
      if (!explodes) {
        continue;
      }
      assertThat(ColorSizeRules.splitColors(c)).as("splitColors(%s)", c).isEqualTo(oldSplit(c));
    }
  }

  @Test
  void tachSize_giongBanCu() {
    for (String s : SIZE_SAMPLES) {
      if (s == null) {
        continue; // bản cũ tách size từ chuỗi không null của parser
      }
      assertThat(ColorSizeRules.splitSizes(s)).as("splitSizes(%s)", s).isEqualTo(oldSplit(s));
    }
  }

  @Test
  void sizeKey_giongBanCu() {
    assertThat(ColorSizeRules.sizeKey("USG5000", "S")).isEqualTo("USG5000" + "|" + "S");
  }

  // ===== Bản CŨ chép nguyên văn từ VariantResolver / ParsedPriceRow (mốc so sánh, đừng sửa) =====

  private static final Pattern OLD_NON_ALNUM = Pattern.compile("[^a-z0-9]");

  private static boolean oldIsAllColor(String color) {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("All color") || c.equalsIgnoreCase("All colors");
  }

  private static boolean oldIsRestColor(String color) {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("The rest color")
        || c.equalsIgnoreCase("The rest colors")
        || c.equalsIgnoreCase("Rest color")
        || c.equalsIgnoreCase("Rest colors");
  }

  private static boolean oldIsAllSize(String size) {
    if (size == null) {
      return false;
    }
    String s = size.trim();
    return s.equalsIgnoreCase("All size") || s.equalsIgnoreCase("All sizes");
  }

  private static String oldNormalizeColor(String s) {
    return s == null ? "" : OLD_NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  private static String oldSkuColorSegment(String sku) {
    if (sku == null) {
      return "";
    }
    int first = sku.indexOf('-');
    int last = sku.lastIndexOf('-');
    if (first < 0 || last <= first) {
      return "";
    }
    return oldNormalizeColor(sku.substring(first + 1, last));
  }

  private static boolean oldColorMatches(String fileColor, String variantColorName, String sku) {
    String want = oldNormalizeColor(fileColor);
    if (want.isEmpty()) {
      return false;
    }
    return want.equals(oldSkuColorSegment(sku)) || want.equals(oldNormalizeColor(variantColorName));
  }

  private static boolean oldIsExplicit(String colorName, String sku, Set<String> excludedColors) {
    return excludedColors.contains(oldSkuColorSegment(sku))
        || excludedColors.contains(oldNormalizeColor(colorName));
  }

  /** Cách tách của bản cũ (dùng cho cả color trong explodeColors và size trong sizeNames). */
  private static List<String> oldSplit(String value) {
    List<String> out = new ArrayList<>();
    for (String token : value.split(",")) {
      String t = token.trim();
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }
}
