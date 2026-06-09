package com.leadsgen.accounting.seller;

import com.leadsgen.accounting.seller.domain.SellerTierHistory;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Truy vấn tier seller. DUMB repo — logic chọn kỳ tier theo ngày ở tầng service. */
public interface SellerTierHistoryRepository extends JpaRepository<SellerTierHistory, Long> {

  /** Mọi kỳ tier của 1 seller (sắp xếp/chọn kỳ để resolver xử lý sau). */
  List<SellerTierHistory> findBySellerId(String sellerId);

  /** Mọi kỳ tier của 1 tập seller (batch cho đối soát theo lô order). */
  List<SellerTierHistory> findBySellerIdIn(Collection<String> sellerIds);
}
