package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VariantAddonFeeRepository extends JpaRepository<VariantAddonFee, Long> {

  Optional<VariantAddonFee> findByVariantIdAndAddonType(String variantId, AddonType addonType);

  /** Batch theo tập variant (trang catalog) — tránh N+1. */
  List<VariantAddonFee> findByVariantIdIn(Collection<String> variantIds);

  /** Tất cả loại addon có trong DB (cho bộ cột cố định toàn cục). */
  @Query("select distinct a.addonType from VariantAddonFee a")
  List<AddonType> findDistinctAddonTypes();
}
