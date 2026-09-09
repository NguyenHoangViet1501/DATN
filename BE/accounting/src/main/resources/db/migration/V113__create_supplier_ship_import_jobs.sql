-- Lịch sử import giá ship trả sup (theo bậc cân) + mốc thu hồi.
--
-- id = batch_id đã gắn vào supplier_ship_weight_prices → thu hồi chỉ là tắt active theo batch.
-- KHÔNG có cột status như job giá bán/giá trả sup: import bảng này chạy ĐỒNG BỘ trong 1 transaction
-- nên file lỗi thì rollback, không sinh job dở dang; mọi dòng ở đây đều là lần import đã thành công.
CREATE TABLE supplier_ship_import_jobs
(
    id            BINARY(16)   NOT NULL,
    workshop_key  VARCHAR(64)  NOT NULL,
    source_file   VARCHAR(255) NULL,
    apply_from    DATETIME(6)  NOT NULL COMMENT 'Khoá đợt giá của lần import này',
    apply_to      DATETIME(6)  NULL,
    country_rows  INT          NOT NULL DEFAULT 0 COMMENT 'Số dòng nước x nhóm SP đọc được',
    price_rows    INT          NOT NULL DEFAULT 0 COMMENT 'Số BẬC giá đã ghi',
    replaced_rows INT          NOT NULL DEFAULT 0 COMMENT 'Số bản cũ cùng đợt bị tắt khi re-import',
    revoked_at    DATETIME(6)  NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sup_ship_job_created (created_at),
    INDEX idx_sup_ship_job_workshop (workshop_key, apply_from)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
