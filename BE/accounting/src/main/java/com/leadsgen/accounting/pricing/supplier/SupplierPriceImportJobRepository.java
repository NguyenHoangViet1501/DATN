package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceImportJob;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Lịch sử job import bảng giá trả sup (phân trang, lọc theo ngày tạo + tên file). */
public interface SupplierPriceImportJobRepository
    extends JpaRepository<SupplierPriceImportJob, UUID> {

  Page<SupplierPriceImportJob> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
      Instant from, Instant toExclusive, Pageable pageable);

  Page<SupplierPriceImportJob>
      findByCreatedAtGreaterThanEqualAndCreatedAtLessThanAndSourceFileContainingIgnoreCase(
          Instant from, Instant toExclusive, String sourceFile, Pageable pageable);
}
