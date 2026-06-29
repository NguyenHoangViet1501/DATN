package com.leadsgen.accounting.tax.us;

import com.leadsgen.accounting.tax.us.domain.UsTaxRate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Truy vấn thuế suất US. DUMB repo — bảng tham chiếu cố định, đọc toàn bộ để hiển thị. */
public interface UsTaxRateRepository extends JpaRepository<UsTaxRate, String> {

  /** Toàn bộ thuế suất US, sắp theo tên bang (hiển thị bảng tham chiếu). */
  List<UsTaxRate> findAllByOrderByStateNameAsc();
}
