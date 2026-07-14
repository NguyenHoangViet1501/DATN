package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import java.time.LocalDateTime;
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

  /** Mọi kỳ tier của 1 tập seller GỒM CẢ đã xoá mềm — dùng cho upsert (hồi sinh + tránh đụng khoá). */
  List<SellerTierHistory> findBySellerIdIn(Collection<String> sellerIds);

  /** Kỳ tier CÒN HIỆU LỰC (chưa xoá mềm) của 1 tập seller — dùng khi đối soát chọn tier. */
  List<SellerTierHistory> findBySellerIdInAndDeletedFalse(Collection<String> sellerIds);

  /**
   * Trang quản lý seller: tìm theo seller_id / tên / email (q null = không lọc) + lọc tier (tier
   * null = mọi bậc) + lọc THÁNG (kỳ tier giao với [monthStart, monthEndExclusive); null = mọi kỳ).
   * Điều kiện giao: {@code effective_from < monthEndExclusive} VÀ {@code effective_to >= monthStart}
   * (effective_to null = còn hiệu lực). Phân trang.
   */
  @Query(
      "select s from SellerTierHistory s where"
          + " (:q is null"
          + " or lower(s.sellerId) like lower(concat('%', :q, '%'))"
          + " or lower(s.sellerName) like lower(concat('%', :q, '%'))"
          + " or lower(s.sellerEmail) like lower(concat('%', :q, '%')))"
          + " and (:tier is null or s.tier = :tier)"
          + " and s.deleted = false"
          + " and (:monthStart is null"
          + " or (s.effectiveFrom < :monthEndExclusive"
          + " and (s.effectiveTo is null or s.effectiveTo >= :monthStart)))")
  Page<SellerTierHistory> search(
      @Param("q") String q,
      @Param("tier") Integer tier,
      @Param("monthStart") LocalDateTime monthStart,
      @Param("monthEndExclusive") LocalDateTime monthEndExclusive,
      Pageable pageable);

  /**
   * Đóng các kỳ tier đang active (effectiveTo is null hoặc kéo dài qua mốc newEffectiveFrom)
   * của các seller không nằm trong danh sách truyền vào bằng cách đặt effectiveTo = closeDate.
   * Chỉ áp dụng cho các kỳ bắt đầu trước mốc newEffectiveFrom.
   */
  @Modifying
  @Query("update SellerTierHistory s set s.effectiveTo = :closeDate "
      + "where s.sellerId not in :sellerIds "
      + "and (s.effectiveTo is null or s.effectiveTo >= :newEffectiveFrom) "
      + "and s.effectiveFrom < :newEffectiveFrom")
  int closeActiveTiersForSellersNotIn(
      @Param("sellerIds") Collection<String> sellerIds,
      @Param("closeDate") LocalDateTime closeDate,
      @Param("newEffectiveFrom") LocalDateTime newEffectiveFrom);

  /**
   * Cập nhật tier về 0 cho các kỳ tier bắt đầu từ mốc newEffectiveFrom trở đi
   * của các seller không nằm trong danh sách truyền vào.
   */
  @Modifying
  @Query("update SellerTierHistory s set s.tier = 0 "
      + "where s.sellerId not in :sellerIds "
      + "and s.effectiveFrom >= :newEffectiveFrom")
  int resetNewActiveTiersForSellersNotIn(
      @Param("sellerIds") Collection<String> sellerIds,
      @Param("newEffectiveFrom") LocalDateTime newEffectiveFrom);

  /**
   * Đóng các kỳ tier đang active của tất cả seller (khi danh sách import trống).
   */
  @Modifying
  @Query("update SellerTierHistory s set s.effectiveTo = :closeDate "
      + "where (s.effectiveTo is null or s.effectiveTo >= :newEffectiveFrom) "
      + "and s.effectiveFrom < :newEffectiveFrom")
  int closeAllActiveTiers(
      @Param("closeDate") LocalDateTime closeDate,
      @Param("newEffectiveFrom") LocalDateTime newEffectiveFrom);

  /**
   * Cập nhật tier về 0 cho các kỳ tier bắt đầu từ mốc newEffectiveFrom trở đi của tất cả seller.
   */
  @Modifying
  @Query("update SellerTierHistory s set s.tier = 0 "
      + "where s.effectiveFrom >= :newEffectiveFrom")
  int resetAllNewActiveTiers(@Param("newEffectiveFrom") LocalDateTime newEffectiveFrom);
}
