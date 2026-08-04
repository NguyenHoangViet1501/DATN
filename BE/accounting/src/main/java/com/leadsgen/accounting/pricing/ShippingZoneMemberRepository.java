package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.domain.ZoneKind;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShippingZoneMemberRepository extends JpaRepository<ShippingZoneMember, Long> {

  /**
   * Tra zone của 1 mã trong phạm vi (tag, nguồn giá) THEO ĐÚNG LOẠI: đơn US tra {@code US_STATE},
   * đơn ngoài US tra {@code COUNTRY} — tránh state US trùng mã country (vd "CA" = California nhưng
   * cũng là mã Canada) ăn nhầm zone country.
   */
  Optional<ShippingZoneMember> findByTagAndMemberCodeAndPriceSourceAndKind(
      String tag, String memberCode, PriceSource priceSource, ZoneKind kind);

  /**
   * Xoá membership của 1 tag THEO NGUỒN (re-import ghi đè) — import FACTORY chỉ xoá zone FACTORY,
   * PROMOTION chỉ xoá PROMOTION, không đụng nhau. Bulk delete (@Modifying) để DELETE chạy NGAY
   * trước insert — tránh bẫy thứ tự flush của Hibernate (insert trước delete → trùng key).
   */
  @Modifying
  @Query("delete from ShippingZoneMember m where m.tag = :tag and m.priceSource = :source")
  void deleteByTagAndPriceSource(@Param("tag") String tag, @Param("source") PriceSource source);
}
