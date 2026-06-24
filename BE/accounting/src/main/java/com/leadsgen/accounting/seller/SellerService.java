package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.dto.SellerImportResultResponse;
import com.leadsgen.accounting.seller.dto.SellerTierPageResponse;

/** Trang quản lý seller: liệt kê tier theo kỳ (phân trang, tìm kiếm). */
public interface SellerService {

  /**
   * @param page trang (0-based), {@code size} số dòng/trang, {@code q} từ khoá
   *     (seller_id/tên/email, null = không lọc), {@code tier} lọc đúng bậc 0–6 (null = mọi bậc).
   */
  SellerTierPageResponse listTiers(int page, int size, String q, Integer tier);

  /**
   * Import dữ liệu tier seller từ file CSV (user_tier.csv).
   *
   * @param content nội dung file CSV.
   * @return thống kê kết quả import.
   */
  SellerImportResultResponse importSellers(byte[] content);
}
