package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.util.List;

/**
 * Phân loại 1 cột của file bảng giá trả sup (suy từ NHÃN header, không hardcode index) → bộ cột
 * khác nhau giữa các xưởng vẫn đọc được.
 *
 * @param feeKey key long-format của phí mặt in / dịch vụ thêm.
 * @param adding cột là phần "Surcharge adding Item" của cặp giá.
 * @param zones zone của cột ship — thường 1, nhưng nhãn trộn zone cố định ("US,WW") thì cùng một
 *     giá áp cho nhiều zone.
 */
record SupplierColumnDef(
    int index,
    SupplierColumnDef.Kind kind,
    String feeKey,
    boolean adding,
    ShippingMethod method,
    List<String> zones) {

  enum Kind {
    CATEGORY,
    PRODUCT,
    SIZE,
    COLOR,
    SHORTCODE,
    LOCATION,
    SUP_BASE_CODE,
    WEIGHT_OZ,
    WEIGHT_GRAM,
    BLANK_PRICE,
    PRINT_FEE,
    ADDON,
    SHIPPING,
    IGNORE
  }

  static SupplierColumnDef of(int index, Kind kind) {
    return new SupplierColumnDef(index, kind, null, false, null, List.of());
  }

  static SupplierColumnDef printFee(int index, String feeKey) {
    return new SupplierColumnDef(index, Kind.PRINT_FEE, feeKey, false, null, List.of());
  }

  static SupplierColumnDef addon(int index, String feeKey, boolean adding) {
    return new SupplierColumnDef(index, Kind.ADDON, feeKey, adding, null, List.of());
  }

  static SupplierColumnDef shipping(
      int index, ShippingMethod method, List<String> zones, boolean adding) {
    return new SupplierColumnDef(index, Kind.SHIPPING, null, adding, method, List.copyOf(zones));
  }
}
