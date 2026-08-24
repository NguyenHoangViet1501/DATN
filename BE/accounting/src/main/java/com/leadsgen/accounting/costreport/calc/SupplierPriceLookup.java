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

  /** Zone ship của đơn (US / US_STATE / WW / C_&lt;codes&gt;) theo xưởng + địa chỉ nhận. */
  String zone(String locationId, String country, String addState);
}
