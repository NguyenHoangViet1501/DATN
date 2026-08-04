package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPreviewResponse;

/** Trang quản lý seller: liệt kê tier theo kỳ (phân trang, tìm kiếm). */
public interface SellerService {

  /**
   * @param page trang (0-based), {@code size} số dòng/trang, {@code q} từ khoá
   *     (seller_id/tên/email, null = không lọc), {@code tier} lọc đúng bậc 0–6 (null = mọi bậc),
   *     {@code month} lọc kỳ tier hiệu lực trong tháng ({@code yyyy-MM}, null/blank = mọi kỳ).
   */
  SellerTierPageResponse listTiers(int page, int size, String q, Integer tier, String month);

  /**
   * Import dữ liệu tier seller từ file CSV (user_tier.csv).
   *
   * @param content nội dung file CSV.
   * @return thống kê kết quả import.
   */
  SellerImportResultResponse importSellers(byte[] content);

  /** Xem trước tier seller query từ Oracle (không thay đổi dữ liệu). */
  SellerTierPreviewResponse previewOracleTiers();

  /** Cập nhật tier seller lấy trực tiếp từ Oracle (dùng chung logic update với import CSV). */
  SellerImportResultResponse importSellersFromOracle();

  /**
   * Xoá mềm 1 kỳ tier seller (import tay sai) theo id: đặt {@code deleted = true} → ẩn khỏi danh
   * sách + đối soát. Import lại đúng (seller_id, effective_from) sẽ hồi sinh. Ném lỗi nếu id không có.
   */
  void softDeleteTier(Long id);
}
