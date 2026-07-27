package com.leadsgen.accounting.dashboard.dto;

import java.math.BigDecimal;

/**
 * 1 lát của biểu đồ phân bổ trạng thái đối soát.
 *
 * @param count số đơn ở trạng thái này
 * @param amount Σ buyer_paid_actual của các đơn đó (đơn chưa có payment → 0)
 * @param percentage count / tổng số đơn × 100
 */
public record DashboardStatusSliceResponse(long count, BigDecimal amount, BigDecimal percentage) {}
