package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tích luỹ giá trị của 1 dòng file trả sup (mutable nội bộ) rồi xuất ra {@link ParsedSupplierRow}
 * bất biến. Cột lặp theo đợt cập nhật ("Blank Price" + "Blank Price Update"): chỉ ghi đè khi giá
 * trị mới non-null → khối bên PHẢI (mới hơn) thắng, ô Update trống thì giữ giá gốc.
 */
final class SupplierRowAccumulator {

  private String category;
  private String product;
  private String size = "";
  private String color;
  private String shortcode;
  private String location;
  private String supBaseCode;
  private BigDecimal weightOz;
  private BigDecimal weightGram;
  private BigDecimal blankPrice;
  private final Map<String, BigDecimal> printFees = new LinkedHashMap<>();
  private final Map<String, BigDecimal[]> addons = new LinkedHashMap<>();
  private final Map<String, BigDecimal[]> shipping = new LinkedHashMap<>();

  void setCategory(String v) {
    category = v;
  }

  void setProduct(String v) {
    product = v;
  }

  void setSize(String v) {
    size = v;
  }

  void setColor(String v) {
    color = v;
  }

  void setShortcode(String v) {
    shortcode = v;
  }

  void setLocation(String v) {
    location = v;
  }

  void putSupBaseCode(String v) {
    if (v != null) {
      supBaseCode = v;
    }
  }

  void putWeightOz(BigDecimal v) {
    if (v != null) {
      weightOz = v;
    }
  }

  void putWeightGram(BigDecimal v) {
    if (v != null) {
      weightGram = v;
    }
  }

  void putBlankPrice(BigDecimal v) {
    if (v != null) {
      blankPrice = v;
    }
  }

  void putPrintFee(String feeType, BigDecimal v) {
    if (v != null) {
      printFees.put(feeType, v);
    }
  }

  void putAddon(String type, boolean adding, BigDecimal v) {
    setPair(addons.computeIfAbsent(type, k -> new BigDecimal[2]), adding, v);
  }

  void putShipping(ShippingMethod method, String zone, boolean adding, BigDecimal v) {
    setPair(shipping.computeIfAbsent(method + "|" + zone, k -> new BigDecimal[2]), adding, v);
  }

  private static void setPair(BigDecimal[] pair, boolean adding, BigDecimal value) {
    if (value != null) {
      pair[adding ? 1 : 0] = value;
    }
  }

  String shortcode() {
    return shortcode;
  }

  /** Size gộp "S,M,L" → nhiều size; ô trống → rỗng (dòng sẽ bị bỏ). */
  List<String> sizeNames() {
    List<String> out = new ArrayList<>();
    for (String s : size.split(",")) {
      String t = s.trim();
      if (!t.isEmpty()) {
        out.add(t);
      }
    }
    return out;
  }

  ParsedSupplierRow toRow(int rowNumber) {
    List<AddonValue> addonList = new ArrayList<>();
    addons.forEach(
        (type, p) -> {
          if (p[0] != null || p[1] != null) {
            addonList.add(new AddonValue(type, p[0], p[1]));
          }
        });
    List<ShippingValue> shipList = new ArrayList<>();
    shipping.forEach(
        (key, p) -> {
          if (p[0] != null || p[1] != null) {
            String[] methodZone = key.split("\\|", 2);
            shipList.add(
                new ShippingValue(
                    ShippingMethod.valueOf(methodZone[0]), methodZone[1], p[0], p[1]));
          }
        });
    return new ParsedSupplierRow(
        rowNumber,
        category,
        product,
        sizeNames(),
        color,
        shortcode,
        location,
        supBaseCode,
        weightOz,
        weightGram,
        blankPrice,
        new LinkedHashMap<>(printFees),
        addonList,
        shipList);
  }
}
