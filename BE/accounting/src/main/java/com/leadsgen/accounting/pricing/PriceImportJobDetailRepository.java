package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceImportJobDetailRepository extends JpaRepository<PriceImportJobDetail, Long> {

  List<PriceImportJobDetail> findByJobIdOrderById(UUID jobId);
  
}
