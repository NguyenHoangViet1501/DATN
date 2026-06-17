package com.leadsgen.accounting.tax.us;

import com.leadsgen.accounting.tax.us.dto.UsTaxRateResponse;
import java.util.List;

/** Nghiệp vụ thuế suất US. Đợt này chỉ đọc danh sách để hiển thị; tính thuế làm sau. */
public interface UsTaxRateService {

  /** Toàn bộ thuế suất US (sắp theo tên bang). */
  List<UsTaxRateResponse> listRates();
}
