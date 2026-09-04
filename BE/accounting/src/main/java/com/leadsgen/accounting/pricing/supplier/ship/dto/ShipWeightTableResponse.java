package com.leadsgen.accounting.pricing.supplier.ship.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Bảng ship theo cân của 1 xưởng ở 1 ĐỢT — trả đúng hình bảng để FE render như file gốc.
 *
 * @param weightCaps các bậc cân (gram) tăng dần = thứ tự cột giá
 * @param rows một nước × một nhóm sản phẩm
 */
public record ShipWeightTableResponse(
    String workshopKey,
    LocalDateTime applyFrom,
    LocalDateTime applyTo,
    List<Integer> weightCaps,
    List<ShipWeightRowResponse> rows) {

  public static ShipWeightTableResponse empty(String workshopKey) {
    return new ShipWeightTableResponse(workshopKey, null, null, List.of(), List.of());
  }
}
