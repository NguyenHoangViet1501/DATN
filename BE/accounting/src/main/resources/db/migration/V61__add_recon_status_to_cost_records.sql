-- Đối soát giá vốn: trạng thái đối soát 1 dòng, suy từ 3 chênh lệch base/ship/tổng.
-- Lưu tiếng Anh (EnumType.STRING): MATCHED | MISMATCH | NO_INFO. FE map sang nhãn tiếng Việt.
ALTER TABLE cost_records
    ADD COLUMN recon_status VARCHAR(16) NOT NULL DEFAULT 'NO_INFO'
        COMMENT 'Trang thai doi soat: MATCHED | MISMATCH | NO_INFO';
