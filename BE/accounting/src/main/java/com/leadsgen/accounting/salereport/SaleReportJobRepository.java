package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportJob;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Lưu/đọc job lấy Sale report từ Oracle (async). */
public interface SaleReportJobRepository extends JpaRepository<SaleReportJob, UUID> {}
