-- Job async lấy Sale report từ Oracle theo khoảng ngày. Query nặng (2-3 phút) nên chạy nền:
-- client POST tạo job → poll trạng thái → khi SUCCEEDED thì lấy kết quả (result_json) / xuất CSV.
-- result_json = headers + rows đã format sẵn (LONGTEXT); truncated = chạm ngưỡng lưu.
CREATE TABLE sale_report_jobs (
    id            BINARY(16)    NOT NULL,
    from_date     DATE          NOT NULL,
    to_date       DATE          NOT NULL,
    status        VARCHAR(16)   NOT NULL COMMENT 'PENDING|RUNNING|SUCCEEDED|FAILED',
    row_count     INT           NOT NULL DEFAULT 0,
    col_count     INT           NOT NULL DEFAULT 0,
    truncated     TINYINT(1)    NOT NULL DEFAULT 0,
    result_json   LONGTEXT      NULL COMMENT 'headers + rows JSON (chỉ có khi SUCCEEDED)',
    error_message VARCHAR(1000) NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    started_at    DATETIME(6)   NULL,
    finished_at   DATETIME(6)   NULL,
    updated_at    DATETIME(6)   NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sale_report_job_created (created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
