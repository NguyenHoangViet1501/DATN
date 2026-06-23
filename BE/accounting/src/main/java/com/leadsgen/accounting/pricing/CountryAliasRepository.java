package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.CountryAlias;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Bảng tham chiếu nhỏ (~28 dòng) tên nước → ISO-2; load toàn bộ vào cache khi resolve zone ship.
 */
public interface CountryAliasRepository extends JpaRepository<CountryAlias, Long> {

  /** Tra theo tên nước UPPERCASE — phục vụ upsert khi sau này import CSV cập nhật alias. */
  Optional<CountryAlias> findByCountryName(String countryName);
}
