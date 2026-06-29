package com.leadsgen.accounting.pricing.merged;

import java.time.LocalDate;
import java.util.UUID;

/** Sự kiện đã nhận file import giá đầy đủ → worker xử lý nền. {@code content} = bytes file CSV. */
public record MergedImportSubmittedEvent(
    UUID jobId, byte[] content, String sourceFile, LocalDate dateVersion) {}
