package com.leadsgen.accounting.tax.vat;

import com.leadsgen.accounting.tax.vat.dto.CreateVatExemptSellerRequest;
import com.leadsgen.accounting.tax.vat.dto.VatExemptPreviewResponse;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSellerResponse;
import com.leadsgen.accounting.tax.vat.dto.VatExemptSyncResultResponse;
import java.util.List;

/** Nghiệp vụ seller miễn VAT: đọc (chỉ approved), đồng bộ Oracle (preview+apply), xoá mềm, thêm tay. */
public interface VatExemptSellerService {

  /** Danh sách seller miễn VAT đang approved (sắp theo tên công ty). */
  List<VatExemptSellerResponse> listApproved();

  /** Xem trước đồng bộ Oracle: đối chiếu Oracle với DB, trả số sẽ thêm/cập nhật/xoá (không ghi). */
  VatExemptPreviewResponse previewOracleSync();

  /**
   * Đồng bộ từ Oracle: dòng Oracle (approved) → upsert approved; seller approved cũ không còn trong
   * Oracle → chuyển 'deleted'. Trả thống kê.
   */
  VatExemptSyncResultResponse syncFromOracle();

  /** Xoá mềm 1 seller (chuyển state 'deleted'); trả seller sau khi cập nhật. */
  VatExemptSellerResponse softDelete(String id);

  /** Thêm seller thủ công (state 'approved'); chặn trùng user_id đang approved. */
  VatExemptSellerResponse addManual(CreateVatExemptSellerRequest request);
}
