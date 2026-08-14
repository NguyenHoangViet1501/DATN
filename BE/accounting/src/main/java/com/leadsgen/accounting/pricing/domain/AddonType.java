package com.leadsgen.accounting.pricing.domain;

/**
 * Key phí dịch vụ thêm (Additional Service) — LONG-FORMAT dạng String, đối xứng với {@link
 * VariantSideFee#getFeeType()}. KHÔNG phải enum: xưởng bật dịch vụ mới (Packing Slip, Sticker,
 * On-demand Insert…) thì parser tự suy key từ nhãn cột và lưu được ngay, không phải sửa code +
 * deploy. Cột DB {@code addon_type} là VARCHAR nên không có rào cản ở tầng dữ liệu.
 *
 * <p>Các hằng dưới đây CHỈ là những key mà code khác tham chiếu trực tiếp (đối soát, parser xưởng
 * riêng) — không phải danh sách đóng. Đừng đổi giá trị chuỗi: dữ liệu cũ và đối soát đang dùng đúng
 * các tên này.
 *
 * <p>PRIORITY và ORDER_WITH_LABEL có cặp 1st/adding; PROACTIVE_TRACKING và DESIGN_FEE chỉ dùng
 * first_amount (1 cột đơn giá trị — "Surcharge/Package", "Design fee").
 */
public final class AddonType {

  public static final String PRIORITY = "PRIORITY";
  public static final String ORDER_WITH_LABEL = "ORDER_WITH_LABEL";
  public static final String PROACTIVE_TRACKING = "PROACTIVE_TRACKING";
  public static final String DESIGN_FEE = "DESIGN_FEE";
  public static final String SLEEVE_PRINTING = "SLEEVE_PRINTING";
  public static final String EMBROIDERY_5K = "EMBROIDERY_5K";

  private AddonType() {}
}
