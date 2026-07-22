package com.leadsgen.accounting.salereport;

import java.time.LocalDate;
import java.util.UUID;

/** Sự kiện: đã tạo job Sale report (PENDING) → worker nền chạy query Oracle. */
public record SaleReportJobSubmittedEvent(UUID jobId, LocalDate from, LocalDate to) {}
