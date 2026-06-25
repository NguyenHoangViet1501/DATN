package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.dto.CostImportJobPageResponse;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import java.time.LocalDate;
import java.util.UUID;

/** Vòng đời job import giá vốn (submit + poll trạng thái). */
public interface CostImportJobService {

  CostImportJob submit(byte[] content, String sourceFile);

  /** Import report + kèm file xưởng (template) áp luôn sau import. {@code workshopContent} có thể null. */
  CostImportJob submit(byte[] content, String sourceFile, byte[] workshopContent);

  CostImportJob get(UUID id);

  CostImportJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to);

  void markRunning(UUID id);

  void markSucceeded(UUID id, CostImportSummary summary);

  void markFailed(UUID id, String errorMessage);
}
