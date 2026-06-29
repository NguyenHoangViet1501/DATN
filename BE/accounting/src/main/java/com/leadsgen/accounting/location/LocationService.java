package com.leadsgen.accounting.location;

import com.leadsgen.accounting.location.dto.LocationResponse;
import java.util.List;

/** Use case đọc danh sách xưởng (location) cho trang quản lý xưởng. */
public interface LocationService {

  /** Danh sách location có tag (bỏ tag NULL), sắp theo tag → name để gom nhóm hiển thị. */
  List<LocationResponse> listTagged();
}
