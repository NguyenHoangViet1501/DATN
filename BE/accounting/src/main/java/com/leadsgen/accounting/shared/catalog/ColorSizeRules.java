package com.leadsgen.accounting.shared.catalog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Luật đọc cột "Size" và "Color" của các file catalog (bảng giá, thuế nhập khẩu) và luật khớp một ô
 * màu với variant trên DB.
 *
 * <p>Trước đây luật này chỉ có ở import GIÁ, còn import THUẾ tự viết một bản riêng thiếu ca "The
 * rest color" — hậu quả là hàng nghìn SKU không được áp thuế mà chỉ hiện ở danh sách dòng bỏ qua.
 * Gom về một chỗ để hai bên không lệch nhau nữa; module nghiệp vụ chỉ gọi, không tự định nghĩa lại.
 *
 * <p>Bốn dạng ô màu:
 *
 * <ul>
 *   <li>{@code "All color"} → mọi màu của (shortcode, size);
 *   <li>{@code "The rest color"} → các màu CHƯA được dòng màu-cụ-thể nào của cùng (shortcode, size)
 *       liệt kê;
 *   <li>{@code "A,B,C"} → từng màu trong danh sách;
 *   <li>một màu → đúng màu đó.
 * </ul>
 */
public final class ColorSizeRules {

  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

  private ColorSizeRules() {}

  /** Ô màu = mọi màu. Nhận cả số ít/số nhiều vì mỗi xưởng ghi một kiểu. */
  public static boolean isAllColor(String color) {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("All color") || c.equalsIgnoreCase("All colors");
  }

  /** Ô màu = phần màu còn lại (chưa được dòng nào liệt kê tường minh). */
  public static boolean isRestColor(String color) {
    String c = color == null ? "" : color.trim();
    return c.equalsIgnoreCase("The rest color")
        || c.equalsIgnoreCase("The rest colors")
        || c.equalsIgnoreCase("Rest color")
        || c.equalsIgnoreCase("Rest colors");
  }

  /** Ô size = mọi size của shortcode. */
  public static boolean isAllSize(String size) {
    String s = size == null ? "" : size.trim();
    return s.equalsIgnoreCase("All size") || s.equalsIgnoreCase("All sizes");
  }

  /** Ô size gộp "S,M,L" → từng size; rỗng → danh sách rỗng. */
  public static List<String> splitSizes(String size) {
    return splitByComma(size);
  }

  /**
   * Ô màu liệt kê nhiều màu "A,B,C" → từng màu. "All color"/"The rest color" KHÔNG phải danh sách
   * màu nên trả về rỗng — nơi gọi phải xử lý hai ca đó trước.
   */
  public static List<String> splitColors(String color) {
    if (isAllColor(color) || isRestColor(color)) {
      return List.of();
    }
    return splitByComma(color);
  }

  private static List<String> splitByComma(String value) {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    List<String> out = new ArrayList<>();
    for (String token : Arrays.asList(value.split(","))) {
      String t = token.trim();
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }

  /** Chuẩn hoá tên màu để so khớp: lowercase + bỏ mọi ký tự không phải [a-z0-9]. */
  public static String normalizeColor(String s) {
    return s == null ? "" : NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  /**
   * Token màu trong SKU = đoạn giữa dấu '-' ĐẦU và CUỐI ({@code prefix-Color-size}), đã chuẩn hoá.
   *
   * <p>SKU là căn cứ CHÍNH khi khớp màu vì {@code color_name} trên DB không nhất quán (SKU
   * "…-ForestGreen-S" nhưng color_name lưu "Forest").
   */
  public static String skuColorSegment(String sku) {
    if (sku == null) {
      return "";
    }
    int first = sku.indexOf('-');
    int last = sku.lastIndexOf('-');
    if (first < 0 || last <= first) {
      return "";
    }
    return normalizeColor(sku.substring(first + 1, last));
  }

  /**
   * Variant có khớp ô màu của file hay không: trùng token màu trong SKU HOẶC trùng {@code
   * colorName} (sau chuẩn hoá). So bằng TUYỆT ĐỐI để "Forest" không nhầm sang "Forest Green".
   */
  public static boolean colorMatches(String fileColor, String variantColorName, String variantSku) {
    String want = normalizeColor(fileColor);
    return !want.isEmpty()
        && (want.equals(skuColorSegment(variantSku))
            || want.equals(normalizeColor(variantColorName)));
  }

  /**
   * Variant này đã được liệt kê tường minh ở dòng khác hay chưa — dùng để dòng "The rest color"
   * loại nó ra.
   *
   * @param explicitColors tập màu ĐÃ CHUẨN HOÁ của cùng (shortcode, size)
   */
  public static boolean isExplicitColor(
      String variantColorName, String variantSku, Set<String> explicitColors) {
    return explicitColors.contains(skuColorSegment(variantSku))
        || explicitColors.contains(normalizeColor(variantColorName));
  }

  /** Khoá index màu tường minh theo (shortcode, size). */
  public static String sizeKey(String shortcode, String size) {
    return shortcode + "|" + size;
  }
}
