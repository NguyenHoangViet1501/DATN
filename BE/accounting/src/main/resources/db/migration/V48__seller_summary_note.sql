-- Ghi chú (note) kế toán nhập tay cho từng seller trong báo cáo Seller của 1 job.
-- Báo cáo Seller là dữ liệu TỔNG HỢP động (group theo seller_id) nên note không có chỗ lưu sẵn:
-- bảng này gắn note theo cặp (job_id, seller_id). version cho optimistic locking (§1.10/1.13).
CREATE TABLE seller_summary_notes (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    job_id     BINARY(16)   NOT NULL COMMENT 'ref → sale_report_import_jobs.id (UUID)',
    seller_id  VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    note       VARCHAR(2000) NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_seller_summary_note_job_seller (job_id, seller_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
