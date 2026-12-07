package com.leadsgen.accounting.reconciliation.history.calc;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;

/**
 * Trạng thái 1 đơn trong kỳ đối soát tại 1 thời điểm: dòng kết quả theo đơn + các dòng kết quả theo
 * line-item, đã chép ra JSON (bản sao độc lập — không phải entity đang được JPA quản lý, nên thao tác
 * chạy sau đó sửa entity cũng không làm đổi bản chụp).
 *
 * @param order {@code null} = đơn KHÔNG tồn tại ở thời điểm chụp (đơn được tạo ra bởi đợt).
 */
public record OrderState(String orderId, ObjectNode order, List<ObjectNode> lines) {

  public OrderState {
    lines = lines == null ? List.of() : List.copyOf(lines);
  }

  public static OrderState absent(String orderId) {
    return new OrderState(orderId, null, List.of());
  }

  public boolean exists() {
    return order != null;
  }
}
