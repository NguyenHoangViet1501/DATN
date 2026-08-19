package com.leadsgen.accounting.pricing;

import java.util.UUID;

/**
 * Sự kiện phát khi người dùng xác nhận cập nhật giá tier 6 từ Oracle → worker @Async query lại
 * Oracle rồi ghi giá nền. Không mang dữ liệu giá theo event (hơn 20k dòng): worker tự query.
 */
public record Tier6OracleSubmittedEvent(UUID jobId, String shortcode, String tag) {}
