package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import java.util.List;

/** Nghiệp vụ seller miễn VAT: đọc (chỉ approved), xoá mềm, thêm tay. */
public interface VatExemptSellerService {

  /** Danh sách seller miễn VAT đang approved (sắp theo tên công ty). */
  List<VatExemptSellerResponse> listApproved();

  /** Xoá mềm 1 seller (chuyển state 'deleted'); trả seller sau khi cập nhật. */
  VatExemptSellerResponse softDelete(String id);

  /** Thêm seller thủ công (state 'approved'); chặn trùng user_id đang approved. */
  VatExemptSellerResponse addManual(CreateVatExemptSellerRequest request);
}
