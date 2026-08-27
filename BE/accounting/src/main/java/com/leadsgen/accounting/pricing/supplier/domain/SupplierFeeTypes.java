package com.leadsgen.accounting.pricing.supplier.domain;

/**
 * Key phí của bảng giá trả sup — LONG FORMAT dạng String (cột DB là VARCHAR), KHÔNG phải enum:
 * xưởng thêm mặt in / dịch vụ mới thì parser tự suy key từ nhãn cột và lưu được ngay, không phải
 * deploy.
 *
 * <p>Các hằng dưới đây chỉ là những key mà code khác tham chiếu trực tiếp — không phải danh sách
 * đóng. Đừng đổi giá trị chuỗi: dữ liệu đã import đang dùng đúng các tên này.
 */
public final class SupplierFeeTypes {

  /** Phí mặt in ({@link SupplierPrintFee#getFeeType()}). */
  public static final String FRONT_PRINT = "FRONT_PRINT";

  public static final String BACK_PRINT = "BACK_PRINT";
  public static final String SLEEVE_PRINT = "SLEEVE_PRINT";
  public static final String INSIDE_NECK_LABEL = "INSIDE_NECK_LABEL";

  /**
   * Xưởng khai phí in theo THỨ TỰ mặt ("1st Print Price" / "2nd Print Price") thay vì theo vị trí
   * mặt (front/back/sleeve) — vd Breva. Key do parser tự suy từ nhãn cột, khai hằng ở đây vì công
   * thức giá vốn của xưởng đó tham chiếu trực tiếp.
   */
  public static final String FIRST_PRINT = "1ST_PRINT";

  public static final String SECOND_PRINT = "2ND_PRINT";

  /** Dịch vụ thêm ({@link SupplierAddonFee#getAddonType()}). */
  public static final String PRIORITY = "PRIORITY";

  /** Cột "Label" của file trả sup — tương ứng "Order with Label" bên bảng giá bán. */
  public static final String ORDER_WITH_LABEL = "ORDER_WITH_LABEL";

  public static final String PROACTIVE_TRACKING = "PROACTIVE_TRACKING";

  private SupplierFeeTypes() {}
}
