package com.leadsgen.accounting.pricing.domain;

/**
 * Zone ship giờ là <b>string key động theo từng file</b> (mỗi file định nghĩa tập zone riêng — vd
 * US_STATE của Matterhorn 11 bang, Grand 8 bang; file EU có nhóm country `C_AT_FR_NL`...). Lớp này
 * chỉ giữ 3 key cố định dùng chung; nhóm country sinh key dạng {@code C_<codes sorted>}.
 */
public final class ShippingZones {

  /** US đất liền (48 bang) — fallback khi country=US mà state không thuộc zone đặc biệt nào. */
  public static final String US = "US";

  /** Nhóm bang/territory rời (AA/AE/AP, AS/GU/PR/PW/VI/MP, AK/HI) — membership theo từng file. */
  public static final String US_STATE = "US_STATE";

  /** Phần còn lại của thế giới (catch-all). */
  public static final String WW = "WW";

  private ShippingZones() {}
}
