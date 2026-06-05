package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShippingZoneMemberRepository extends JpaRepository<ShippingZoneMember, Long> {

  /** Tra zone của 1 mã (state/country) trong phạm vi 1 tag. */
  Optional<ShippingZoneMember> findByTagAndMemberCode(String tag, String memberCode);

  /**
   * Xoá toàn bộ membership của 1 tag (re-import ghi đè). Bulk delete (@Modifying) để DELETE chạy
   * NGAY trước các insert — tránh bẫy thứ tự flush của Hibernate (insert trước delete → trùng key).
   */
  @Modifying
  @Query("delete from ShippingZoneMember m where m.tag = :tag")
  void deleteByTag(@Param("tag") String tag);
}
