package com.leadsgen.accounting.tax.eu;

import com.leadsgen.accounting.tax.eu.dto.EuTaxRateResponse;
import java.util.List;

/** Nghiệp vụ thuế suất EU (IOSS). Đợt này chỉ đọc danh sách để hiển thị; tính thuế làm sau. */
public interface EuTaxRateService {

  /** Toàn bộ thuế suất EU (sắp theo tên nước). */
  List<EuTaxRateResponse> listRates();
}
