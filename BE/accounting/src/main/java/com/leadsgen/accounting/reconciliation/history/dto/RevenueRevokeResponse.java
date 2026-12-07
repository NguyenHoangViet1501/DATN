package com.leadsgen.accounting.reconciliation.history.dto;

/** Kết quả thu hồi 1 đợt: số đơn đã trả về trạng thái trước đợt, số package remade đã gỡ. */
public record RevenueRevokeResponse(int ordersRestored, int remakesRemoved) {}
