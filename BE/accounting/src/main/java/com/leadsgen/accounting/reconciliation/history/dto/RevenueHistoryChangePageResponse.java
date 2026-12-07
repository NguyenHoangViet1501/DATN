package com.leadsgen.accounting.reconciliation.history.dto;

import com.leadsgen.accounting.reconciliation.history.calc.HistoryChange;
import java.util.List;

/** 1 trang danh sách thay đổi của 1 đợt (§1.16 shape danh sách). */
public record RevenueHistoryChangePageResponse(
    List<HistoryChange> items, int page, int size, long totalElements, int totalPages) {}
