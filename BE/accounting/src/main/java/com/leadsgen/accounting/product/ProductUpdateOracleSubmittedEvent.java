package com.leadsgen.accounting.product;

import java.util.UUID;

/**
 * Sự kiện phát khi job "Tự động cập nhật" (nguồn Oracle) được tạo → worker @Async query Oracle theo
 * {@code shortcode}+{@code tag} rồi đối chiếu nền (không qua file CSV).
 */
public record ProductUpdateOracleSubmittedEvent(
    UUID jobId, String shortcode, String tag, String sourceFile) {}
