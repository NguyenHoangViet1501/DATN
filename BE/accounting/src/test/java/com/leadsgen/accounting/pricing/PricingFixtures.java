package com.leadsgen.accounting.pricing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Dựng nội dung CSV "Giá bán" inline cho test (KHÔNG commit file CSV thật). Tự build 4 dòng header
 * (group/sub/col/1st-Adding) bằng cách gán theo chỉ số cột → tránh đếm dấu phẩy sai.
 */
public final class PricingFixtures {

  private PricingFixtures() {}

  // ---------- Layout chuẩn (Matterhorn-like): Second side price = Front/Back, Sleeve ----------

  private static final int COLS = 27;

  private static String[] blank() {
    String[] a = new String[COLS];
    Arrays.fill(a, "");
    return a;
  }

  private static String[][] standardHeader() {
    String[] group = blank();
    group[8] = "Production Service";
    group[20] = "Additional Service";
    group[21] = "Shipping service";

    String[] sub = blank();
    sub[8] = "Standard Price";
    sub[14] = "Priority";
    sub[16] = "Order with Label";
    sub[18] = "Second side price";
    sub[20] = "ProActive Tracking";
    sub[21] = "Economy";

    String[] col = {
      "Category",
      "Product",
      "Size name",
      "Color",
      "Shortcode",
      "Location",
      "Point",
      "Markup rate",
      "Starter",
      "Bronze",
      "Silver",
      "Gold",
      "Platium",
      "Diamond",
      "Surcharge 1st item",
      "Surcharge adding item",
      "Surcharge 1st item",
      "Surcharge adding item",
      "Front/Back",
      "Sleeve",
      "Surcharge/Package",
      "US",
      "",
      "US State",
      "",
      "WW",
      ""
    };

    String[] sub2 = blank();
    sub2[21] = "1st";
    sub2[22] = "Adding";
    sub2[23] = "1st";
    sub2[24] = "Adding";
    sub2[25] = "1st";
    sub2[26] = "Adding";

    return new String[][] {group, sub, col, sub2};
  }

  /** 1 dòng dữ liệu layout chuẩn với giá mẫu cố định. */
  public static String[] standardRow(String shortcode, String size, String color) {
    String[] r = blank();
    r[0] = "Printed Apparel";
    r[1] = "Test Product";
    r[2] = size;
    r[3] = color;
    r[4] = shortcode;
    r[5] = "Matterhorn";
    r[6] = "0.5";
    // tier Starter..Diamond
    r[8] = "6.75";
    r[9] = "6.65";
    r[10] = "6.5";
    r[11] = "6.4";
    r[12] = "6.35";
    r[13] = "6.25";
    // Priority 1st/adding
    r[14] = "1.25";
    r[15] = "1.25";
    // Order with Label = Na (không lưu)
    r[16] = "Na";
    r[17] = "Na";
    // Second side price
    r[18] = "4"; // Front/Back
    r[19] = "4"; // Sleeve
    // ProActive
    r[20] = "0.5";
    // Economy: US 5.99/1.5, US State 8.99/1.5, WW Na
    r[21] = "5.99";
    r[22] = "1.5";
    r[23] = "8.99";
    r[24] = "1.5";
    r[25] = "Na";
    r[26] = "Na";
    return r;
  }

  /** CSV layout chuẩn từ danh sách dòng dữ liệu. */
  public static String standardCsv(List<String[]> dataRows) {
    List<String[]> all = new ArrayList<>(Arrays.asList(standardHeader()));
    all.addAll(dataRows);
    return toCsv(all);
  }

  // ---------- Layout mở rộng (Sierra-like): Second side price nhiều cột đặc thù ----------

  private static final int SIERRA_COLS = 25;

  /** CSV có Second side price = Front/Back, Surcharge Front Oversize, Yoke, Hood (cột động). */
  public static String sierraCsv() {
    String[] group = new String[SIERRA_COLS];
    Arrays.fill(group, "");
    group[8] = "Production Service";
    group[22] = "Additional Service";
    group[23] = "Shipping service";

    String[] sub = new String[SIERRA_COLS];
    Arrays.fill(sub, "");
    sub[8] = "Standard Price";
    sub[14] = "Priority";
    sub[16] = "Order with Label";
    sub[18] = "Second side price";
    sub[22] = "ProActive Tracking";
    sub[23] = "Economy";

    String[] col = {
      "Category",
      "Product",
      "Size name",
      "Color",
      "Shortcode",
      "Location",
      "Point",
      "Markup rate",
      "Starter",
      "Bronze",
      "Silver",
      "Gold",
      "Platium",
      "Diamond",
      "Surcharge 1st item",
      "Surcharge adding item",
      "Surcharge 1st item",
      "Surcharge adding item",
      "Front/Back",
      "Surcharge Front Oversize",
      "Yoke",
      "Hood",
      "Surcharge/Package",
      "US",
      ""
    };

    String[] sub2 = new String[SIERRA_COLS];
    Arrays.fill(sub2, "");
    sub2[23] = "1st";
    sub2[24] = "Adding";

    String[] data = new String[SIERRA_COLS];
    Arrays.fill(data, "");
    data[0] = "Printed Apparel";
    data[1] = "Sierra Hoodie";
    data[2] = "S";
    data[3] = "All color";
    data[4] = "SRA1";
    data[5] = "Sierra";
    data[6] = "0.5";
    data[8] = "10";
    data[9] = "9.9";
    data[10] = "9.8";
    data[11] = "9.7";
    data[12] = "9.6";
    data[13] = "9.5";
    data[18] = "4"; // Front/Back
    data[19] = "2"; // Surcharge Front Oversize
    data[20] = "1"; // Yoke
    data[21] = "3"; // Hood
    data[22] = "0.5"; // ProActive
    data[23] = "6.99"; // Economy US 1st
    data[24] = "1.5"; // adding

    return toCsv(List.of(group, sub, col, sub2, data));
  }

  private static String toCsv(List<String[]> rows) {
    return rows.stream().map(r -> String.join(",", r)).collect(Collectors.joining("\n")) + "\n";
  }
}
