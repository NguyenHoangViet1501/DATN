package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceImportJobRepository extends JpaRepository<PriceImportJob, UUID> {}
