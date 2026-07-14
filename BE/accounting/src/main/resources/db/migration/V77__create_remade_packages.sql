-- Đơn REMAKE: trong 1 order_id có package cũ bị huỷ + package mới làm lại (cùng report, ship bị tính
-- 2 lần nhưng chỉ 1 payment). Bảng lưu package CŨ (Old FF ID) cần LOẠI khỏi đối soát theo từng job.
-- Nguồn: file "Order Remake List" (cột Order ID + Old FF ID). Cộng dồn theo (job, order, package).
CREATE TABLE remade_packages (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    job_id        BINARY(16)  NOT NULL COMMENT 'loose ref -> sale_report_import_jobs.id',
    order_id      VARCHAR(64) NOT NULL,
    package_id    VARCHAR(64) NOT NULL COMMENT 'Old FF ID = package cũ bị remake, loại khỏi đối soát',
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_remade_pkg (job_id, order_id, package_id),
    INDEX idx_remade_pkg_job (job_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
