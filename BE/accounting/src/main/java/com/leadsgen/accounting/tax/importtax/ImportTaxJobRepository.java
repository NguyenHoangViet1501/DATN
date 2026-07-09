package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository job import thue nhap khau. */
public interface ImportTaxJobRepository extends JpaRepository<ImportTaxJob, UUID> {

  /** List job theo khoang [from, toExclusive) tren created_at (dung idx_import_tax_job_created_at). */
  Page<ImportTaxJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);
}
