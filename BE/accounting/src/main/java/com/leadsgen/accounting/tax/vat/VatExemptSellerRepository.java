package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Truy vấn seller miễn VAT. DUMB repo — master tra cứu (~vài chục dòng), đọc toàn bộ để hiển thị.
 */
public interface VatExemptSellerRepository extends JpaRepository<VatExemptSeller, String> {

  /** Seller miễn VAT theo trạng thái, sắp theo tên công ty (FE chỉ hiển thị 'approved'). */
  List<VatExemptSeller> findByStateOrderByCompanyAsc(String state);

  /** Seller miễn VAT theo trạng thái (đối soát doanh thu / giá vốn lấy tập approved). */
  List<VatExemptSeller> findByState(String state);

  /** Kiểm tra đã có seller cùng user_id ở trạng thái này chưa (chặn thêm trùng khi approved). */
  boolean existsByUserIdAndState(String userId, String state);
}
