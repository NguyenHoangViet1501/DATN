-- Ghi chú (note) kế toán nhập tay cho từng PACKAGE trong đối soát giá vốn của 1 job.
-- Bảng cost_records là line-item (nhiều dòng/package) và bị upsert khi bổ sung report nên note
-- không lưu chung ở đó: bảng này gắn note theo bộ (job_id, order_id, package_id) — trùng cấp hiển
-- thị theo package của bảng FE. version cho optimistic locking (§1.10/1.13).
CREATE TABLE cost_record_notes (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    job_id     BINARY(16)   NOT NULL COMMENT 'ref → cost_import_jobs.id (UUID)',
    order_id   VARCHAR(64)  NOT NULL,
    package_id VARCHAR(64)  NOT NULL DEFAULT '',
    note       VARCHAR(2000) NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cost_record_note_job_order_pkg (job_id, order_id, package_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
