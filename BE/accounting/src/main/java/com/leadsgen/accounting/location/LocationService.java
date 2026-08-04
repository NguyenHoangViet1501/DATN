package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.dto.LocationResponse;
import com.leadsgen.accounting.location.dto.UpdateLocationFlagsRequest;
import java.util.List;

/** Use case đọc danh sách xưởng (location) cho trang quản lý xưởng. */
public interface LocationService {

  /** Danh sách location có tag (bỏ tag NULL), sắp theo tag -> name để gom nhóm hiển thị. */
  List<LocationResponse> listTagged();

  /**
   * Đặt cờ EU/US theo tag (mỗi tag set đồng loạt cho mọi location cùng tag). Trả lại danh sách đã
   * gom nhóm để FE hiển thị lại ngay.
   */
  List<LocationResponse> updateFlags(UpdateLocationFlagsRequest request);
}
