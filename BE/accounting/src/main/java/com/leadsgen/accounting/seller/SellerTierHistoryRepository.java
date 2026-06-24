package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Truy vấn tier seller. DUMB repo — logic chọn kỳ tier theo ngày ở tầng service. */
public interface SellerTierHistoryRepository extends JpaRepository<SellerTierHistory, Long> {

  /** Mọi kỳ tier của 1 seller (sắp xếp/chọn kỳ để resolver xử lý sau). */
  List<SellerTierHistory> findBySellerId(String sellerId);

  /** Mọi kỳ tier của 1 tập seller (batch cho đối soát theo lô order). */
  List<SellerTierHistory> findBySellerIdIn(Collection<String> sellerIds);

  /**
   * Trang quản lý seller: tìm theo seller_id / tên / email (q null = không lọc) + lọc tier (tier
   * null = mọi bậc). Phân trang.
   */
  @Query(
      "select s from SellerTierHistory s where"
          + " (:q is null"
          + " or lower(s.sellerId) like lower(concat('%', :q, '%'))"
          + " or lower(s.sellerName) like lower(concat('%', :q, '%'))"
          + " or lower(s.sellerEmail) like lower(concat('%', :q, '%')))"
          + " and (:tier is null or s.tier = :tier)")
  Page<SellerTierHistory> search(
      @Param("q") String q, @Param("tier") Integer tier, Pageable pageable);

  /** Cập nhật tier về 0 cho tất cả seller không nằm trong danh sách truyền vào. */
  @Modifying
  @Query("update SellerTierHistory s set s.tier = 0 where s.sellerId not in :sellerIds")
  int resetTiersForSellersNotIn(@Param("sellerIds") Collection<String> sellerIds);

  /** Cập nhật tier về 0 cho tất cả seller. */
  @Modifying
  @Query("update SellerTierHistory s set s.tier = 0")
  int resetAllTiersToZero();
}
