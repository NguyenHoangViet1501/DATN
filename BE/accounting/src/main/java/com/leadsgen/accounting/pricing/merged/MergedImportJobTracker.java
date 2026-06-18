package com.leadsgen.accounting.pricing.merged;

import com.leadsgen.accounting.pricing.merged.dto.MergedImportJobResponse;
import com.leadsgen.accounting.pricing.merged.dto.MergedImportResultResponse;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Theo dõi trạng thái job import giá đầy đủ (async) trong bộ nhớ — client poll qua {@code GET
 * .../import/{jobId}}. Import là tác vụ admin thưa, 1 instance → map in-memory đủ; mất khi restart
 * (job phải import lại). Không multi-pod.
 */
@Component
public class MergedImportJobTracker {

  private final Map<UUID, MergedImportJobResponse> jobs = new ConcurrentHashMap<>();

  public UUID create(String sourceFile, LocalDate dateVersion) {
    UUID id = UUID.randomUUID();
    jobs.put(id, MergedImportJobResponse.pending(id.toString(), sourceFile, dateVersion));
    return id;
  }

  public void markRunning(UUID id) {
    update(id, j -> j.withStatus(MergedImportStatus.RUNNING));
  }

  public void markSucceeded(UUID id, MergedImportResultResponse result) {
    update(id, j -> j.succeeded(result));
  }

  public void markFailed(UUID id, String message) {
    update(id, j -> j.failed(message));
  }

  public MergedImportJobResponse get(UUID id) {
    return jobs.get(id);
  }

  private void update(UUID id, java.util.function.UnaryOperator<MergedImportJobResponse> fn) {
    jobs.computeIfPresent(id, (k, v) -> fn.apply(v));
  }
}
