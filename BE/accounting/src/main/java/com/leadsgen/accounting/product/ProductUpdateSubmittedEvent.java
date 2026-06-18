package com.leadsgen.accounting.product;

import java.util.UUID;

/** Sự kiện phát khi job "Update sản phẩm" được tạo → worker @Async xử lý nền. */
public record ProductUpdateSubmittedEvent(UUID jobId, byte[] content, String sourceFile) {}
