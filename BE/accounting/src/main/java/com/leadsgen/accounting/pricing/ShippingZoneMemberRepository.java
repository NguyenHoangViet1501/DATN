package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShippingZoneMemberRepository extends JpaRepository<ShippingZoneMember, Long> {

  /** Tra zone của 1 mã (state/country) trong phạm vi 1 tag. */
  Optional<ShippingZoneMember> findByTagAndMemberCode(String tag, String memberCode);

  /** Xoá toàn bộ membership của 1 tag (re-import bảng giá ghi đè). */
  void deleteByTag(String tag);
}
