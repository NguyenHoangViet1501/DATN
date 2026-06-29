-- Tier (bậc) của từng seller theo kỳ hiệu lực — nguồn: file tier_user.csv (CMS export).
-- Map cột file: S_USER_ID→seller_id | S_NAME→seller_name | S_EMAIL→seller_email |
--   N_TIER→tier (LƯU NGUYÊN BẢN 0-6: 0-5 = Starter→Diamond; tier 6 sẽ có giá riêng, import sau) |
--   D_CREATE→effective_from | D_EXPIRE→effective_to.
-- 1 seller có thể có NHIỀU kỳ tier khác nhau (vd A44548 có 2 kỳ) → khóa nghiệp vụ (seller_id, effective_from).
-- API Sale report KHÔNG trả tier: report mang seller_id, tool tra bảng này để lấy tier → chọn giá base đúng.
-- Loose coupling: seller_id KHÔNG FK (giống sale_report_records.seller_id).
CREATE TABLE seller_tier_history (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    seller_id      VARCHAR(64)  CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT 'S_USER_ID (vd A36124)',
    seller_name    VARCHAR(255) NULL COMMENT 'S_NAME (có thể rỗng→NULL)',
    seller_email   VARCHAR(255) NULL COMMENT 'S_EMAIL',
    tier           INT          NOT NULL COMMENT 'N_TIER nguyên bản 0-6 (entity Integer)',
    effective_from DATETIME(6)  NULL COMMENT 'D_CREATE — tier có hiệu lực từ',
    effective_to   DATETIME(6)  NULL COMMENT 'D_EXPIRE — tier hết hiệu lực',
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_seller_tier_seller_from UNIQUE (seller_id, effective_from),
    INDEX idx_seller_tier_seller (seller_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
