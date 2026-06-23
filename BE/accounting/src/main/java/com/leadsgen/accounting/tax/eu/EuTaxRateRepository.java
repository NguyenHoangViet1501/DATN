package com.leadsgen.accounting.tax.eu;

import com.leadsgen.accounting.tax.eu.domain.EuTaxRate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Truy vấn thuế suất EU. DUMB repo — bảng tham chiếu cố định (~28 dòng), đọc toàn bộ để hiển thị.
 */
public interface EuTaxRateRepository extends JpaRepository<EuTaxRate, String> {

  /** Toàn bộ thuế suất EU, sắp theo tên nước (hiển thị bảng tham chiếu). */
  List<EuTaxRate> findAllByOrderByCountryNameAsc();
}
