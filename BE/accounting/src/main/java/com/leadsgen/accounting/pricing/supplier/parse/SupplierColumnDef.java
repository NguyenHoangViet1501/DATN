package com.leadsgen.accounting.pricing.supplier.parse;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;

/**
 * Phân loại 1 cột của file bảng giá trả sup (suy từ NHÃN header, không hardcode index) → bộ cột
 * khác nhau giữa các xưởng vẫn đọc được.
 *
 * @param feeKey key long-format của phí mặt in / dịch vụ thêm.
 * @param adding cột là phần "Surcharge adding Item" của cặp giá.
 */
record SupplierColumnDef(
    int index,
    SupplierColumnDef.Kind kind,
    String feeKey,
    boolean adding,
    ShippingMethod method,
    String zone) {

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
    return new SupplierColumnDef(index, kind, null, false, null, null);
  }

  static SupplierColumnDef printFee(int index, String feeKey) {
    return new SupplierColumnDef(index, Kind.PRINT_FEE, feeKey, false, null, null);
  }

  static SupplierColumnDef addon(int index, String feeKey, boolean adding) {
    return new SupplierColumnDef(index, Kind.ADDON, feeKey, adding, null, null);
  }

  static SupplierColumnDef shipping(int index, ShippingMethod method, String zone, boolean adding) {
    return new SupplierColumnDef(index, Kind.SHIPPING, null, adding, method, zone);
  }
}
