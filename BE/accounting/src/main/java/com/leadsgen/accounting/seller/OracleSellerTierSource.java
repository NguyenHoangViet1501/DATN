package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.parse.SellerTierParser.ParsedSellerSheet;

/**
 * Nguồn tier seller từ Oracle read-only (thay cho import CSV user_tier). Query cố định (không tham
 * số) trả về đúng các cột như file CSV để dùng lại nguyên logic update.
 */
public interface OracleSellerTierSource {

  /** Query Oracle master tier seller (approved, tier &gt; 0) → dòng hợp lệ + số dòng bỏ qua. */
  ParsedSellerSheet query();
}
