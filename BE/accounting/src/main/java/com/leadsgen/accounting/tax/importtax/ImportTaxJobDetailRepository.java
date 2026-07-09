package com.leadsgen.accounting.tax.importtax;

import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJobDetail;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository chi tiet job import thue nhap khau. */
public interface ImportTaxJobDetailRepository extends JpaRepository<ImportTaxJobDetail, Long> {

  List<ImportTaxJobDetail> findByJobIdOrderById(UUID jobId);
}
