package com.leadsgen.accounting.pricing.supplier.ship;

import com.leadsgen.accounting.pricing.supplier.ship.domain.SupplierShipImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Lịch sử import giá ship trả sup (phân trang, lọc ngày tạo + tên file). */
public interface SupplierShipImportJobRepository
    extends JpaRepository<SupplierShipImportJob, UUID> {

  Page<SupplierShipImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  Page<SupplierShipImportJob>
      findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
          Instant from, Instant toExclusive, String sourceFile, Pageable pageable);
}
