package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerRow;
import java.util.List;

/**
 * Nguồn seller miễn VAT từ Oracle read-only (thay import CSV thủ công). Query cố định (không tham
 * số) lấy đúng các dòng s_state = 'approved' từ psp.TB_USER_VAT_NUMBERS.
 */
public interface OracleVatExemptSource {

  /** Query Oracle seller miễn VAT (approved) → danh sách dòng hợp lệ (bỏ dòng thiếu S_ID). */
  List<VatExemptSellerRow> query();
}
