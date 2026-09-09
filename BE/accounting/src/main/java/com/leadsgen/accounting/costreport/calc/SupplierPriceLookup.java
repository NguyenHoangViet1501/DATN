package com.leadsgen.accounting.costreport.calc;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Cổng tra BẢNG GIÁ TRẢ SUP cho tầng calc: service nạp sẵn giá của đợt hiệu lực rồi truyền vào, nên
 * class tính toán không cần repository và test được bằng {@code new} (§1.5.1).
 *
 * <p>Mọi hàm trả {@code null} khi xưởng không khai mục đó ("Na") — calc tự quy về 0 hoặc đánh dấu
 * thiếu giá tuỳ thành phần.
 *
 * <p>Mọi hàm nhận {@code at} = NGÀY GIÁ của dòng (payment_date của đơn): bảng giá trả sup có nhiều
 * đợt hiệu lực, mỗi đơn phải tra đúng đợt của ngày mình — giống hệt đối soát doanh thu.
 */
public interface SupplierPriceLookup {

  /** Giá phôi (Blank Price) của variant tại ngày giá; null = chưa có giá trả sup. */
  BigDecimal blankPrice(String variantId, LocalDateTime at);

  /** Phí 1 mặt in theo loại (FRONT_PRINT / BACK_PRINT / SLEEVE_PRINT…). */
  BigDecimal printFee(String variantId, String feeType, LocalDateTime at);

  /** Cặp [first, adding] của dịch vụ thêm; null = xưởng không thu dịch vụ này. */
  BigDecimal[] addon(String variantId, String addonType, LocalDateTime at);

  /** Cặp [first, adding] giá ship theo method × zone; null = không có giá ship. */
  BigDecimal[] shipping(String variantId, ShippingMethod method, String zone, LocalDateTime at);

  /**
   * Cân nặng 1 sản phẩm theo cột "Weight (gram)" của bảng giá; null = xưởng không khai.
   *
   * <p>Chỉ xưởng tính ship theo cân mới cần — xem {@code XufaSupplierCostCalculator}.
   */
  BigDecimal weightGram(String variantId, LocalDateTime at);

  /**
   * Zone ship của dòng (US / US_STATE / WW / C_&lt;codes&gt;) theo xưởng + địa chỉ nhận.
   *
   * <p>Nhận cả {@code variantId} vì membership zone lưu theo TAG mà nhiều xưởng có thể dùng chung
   * một tag: khi bản đồ theo tag không có nước đó, tầng dưới còn suy được zone từ CHÍNH các zone
   * nhóm mà variant này có giá — xem {@code SupplierCostPriceLookup}.
   */
  String zone(String variantId, String locationId, String country, String addState);

  /**
   * Bậc giá ship TÍNH THEO CÂN của (xưởng, nước nhận, nhóm sản phẩm) ở đợt hiệu lực tại {@code at}:
   * trần cân (gram) → giá cả kiện, sắp tăng dần. Rỗng = không có giá cho tổ hợp đó.
   *
   * <p>Trả cả BẢNG BẬC chứ không trả một giá: luật chọn bậc (làm tròn lên, kẹp ở bậc cuối) là
   * NGHIỆP VỤ CỦA XƯỞNG nên để tầng calc quyết định và test được bằng {@code new} — tầng này chỉ lo
   * dữ liệu (§1.5.1). Xem {@code RockySupplierCostCalculator}.
   *
   * @param workshopKey xưởng SỞ HỮU bảng giá ship, có thể khác tag của đơn: Rocky UK dùng chung
   *     bảng của Rocky vì giá hai bên y nhau
   * @param country tên nước của đơn (tầng dưới tự đổi sang ISO2)
   * @param productGroup nhóm trong bảng giá: {@code ALL}, {@code POSTER}, {@code OTHER_PRODUCTS}
   */
  java.util.NavigableMap<Integer, BigDecimal> weightShipTiers(
      String workshopKey, String country, String productGroup, LocalDateTime at);
}
