-- Ghi chú (note) kế toán nhập tay cho từng ORDER trong báo cáo Check detail của 1 job (giống
-- seller_summary_notes nhưng theo order). Check detail tổng hợp động nên note gắn theo (job_id,
-- order_id). version cho optimistic locking (§1.10/1.13).
CREATE TABLE check_detail_notes (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    job_id     BINARY(16)    NOT NULL COMMENT 'ref → sale_report_import_jobs.id (UUID)',
    order_id   VARCHAR(64)   CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    note       VARCHAR(2000) NULL,
    version    BIGINT        NOT NULL DEFAULT 0,
    created_at DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_check_detail_note_job_order (job_id, order_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
