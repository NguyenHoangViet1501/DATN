package com.leadsgen.accounting.product;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import com.leadsgen.accounting.product.domain.ProductUpdateJobDetail;
import com.leadsgen.accounting.product.dto.ProductUpdateJobPageResponse;
import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Vòng đời job "Update sản phẩm" (submit + poll trạng thái). */
public interface ProductUpdateJobService {

  ProductUpdateJob submit(byte[] content, String sourceFile);

  ProductUpdateJob get(UUID id);

  /** Lịch sử chi tiết từng thay đổi của 1 job (drill-down). */
  List<ProductUpdateJobDetail> details(UUID id);

  ProductUpdateJobPageResponse listJobs(int page, int size, LocalDate from, LocalDate to);

  void markRunning(UUID id);

  void markSucceeded(UUID id, ProductUpdateSummary summary);

  void markFailed(UUID id, String errorMessage);
}
