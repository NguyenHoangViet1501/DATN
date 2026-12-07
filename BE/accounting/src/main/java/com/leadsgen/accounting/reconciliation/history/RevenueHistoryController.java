package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryBatchResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryChangePageResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueRevokeResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tab "Lịch sử" của kỳ đối soát doanh thu. */
@RestController
@RequestMapping("/api/v1/sale-report-imports/{jobId}/history")
@RequiredArgsConstructor
public class RevenueHistoryController {

  private final RevenueHistoryService historyService;

  @GetMapping
  public ApiResponse<List<RevenueHistoryBatchResponse>> list(@PathVariable UUID jobId) {
    return ApiResponse.ok(historyService.list(jobId));
  }

  @GetMapping("/{batchId}/changes")
  public ApiResponse<RevenueHistoryChangePageResponse> changes(
      @PathVariable UUID jobId,
      @PathVariable UUID batchId,
      @RequestParam(required = false) String orderId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size) {
    return ApiResponse.ok(historyService.changes(jobId, batchId, orderId, page, size));
  }

  /** POST (không phải DELETE): thu hồi là 1 hành động ghi trạng thái mới, đợt vẫn giữ trong lịch sử. */
  @PostMapping("/{batchId}/revoke")
  public ApiResponse<RevenueRevokeResponse> revoke(@PathVariable UUID jobId, @PathVariable UUID batchId) {
    return ApiResponse.ok(historyService.revoke(jobId, batchId));
  }
}
