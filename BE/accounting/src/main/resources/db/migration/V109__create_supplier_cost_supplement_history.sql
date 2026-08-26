-- LỊCH SỬ BỔ SUNG của 1 lần đối soát giá vốn TỰ TÍNH (supplier_cost_import_jobs): mỗi lần
-- "Import bổ sung (report)" hoặc "Áp file xưởng" ghi 1 batch + danh sách dòng CÓ ĐỔI GIÁ.
-- Dùng để (1) xem lại đã bổ sung file nào, lúc nào, đổi những gì; (2) THU HỒI khi import nhầm.
--
-- BẢNG RIÊNG, không dùng chung cost_supplement_* của luồng Import report: hai luồng đối soát độc
-- lập, ghi vào hai bảng record khác nhau và thu hồi theo hai cách khác nhau.
CREATE TABLE supplier_cost_supplement_batches (
    id                BINARY(16)   NOT NULL,
    import_job_id     BINARY(16)   NOT NULL COMMENT 'lan doi soat (supplier_cost_import_jobs.id)',
    kind              VARCHAR(16)  NOT NULL COMMENT 'REPORT = sale report | WORKSHOP = file xuong',
    source_file       VARCHAR(255) NULL,
    rows_added        INT          NOT NULL DEFAULT 0 COMMENT 'so dong/package moi them',
    rows_updated      INT          NOT NULL DEFAULT 0 COMMENT 'so package doi so xuong',
    revoked_at        DATETIME(6)  NULL COMMENT 'khac null = da thu hoi, so da tra ve truoc batch',
    version           BIGINT       NOT NULL DEFAULT 0,
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sup_cost_suppl_batch_job (import_job_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 1 dòng = 1 line-item (kind REPORT) hoặc 1 package (kind WORKSHOP).
--   REPORT   → dòng MỚI thêm vào lần đối soát; tiền vẫn do hệ thống tự tính nên chỉ có change_type
--              = ADDED, 5 cặp cột giá để NULL (không có "giá cũ" để trả về, thu hồi = xoá dòng).
--   WORKSHOP → base/ship/label/tax/total = base_cost / shipping_fee / label_fee / tax_cost /
--              total_amount của file invoice xưởng.
-- KHÔNG đặt khoá ngoại sang supplier_cost_records: lịch sử phải sống sót khi dòng bị xoá.
CREATE TABLE supplier_cost_supplement_details (
    id                 BIGINT         NOT NULL AUTO_INCREMENT,
    batch_id           BINARY(16)     NOT NULL,
    order_id           VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    package_id         VARCHAR(64)    NOT NULL DEFAULT '',
    burger_sku         VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    sup_sku            VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    shipping_seq       VARCHAR(16)    NOT NULL DEFAULT '' COMMENT 'thuoc khoa upsert cua report',
    change_type        VARCHAR(16)    NOT NULL COMMENT 'ADDED = dong moi | UPDATED = doi so xuong',
    old_base           DECIMAL(18, 4) NULL,
    new_base           DECIMAL(18, 4) NULL,
    old_ship           DECIMAL(18, 4) NULL,
    new_ship           DECIMAL(18, 4) NULL,
    old_label          DECIMAL(18, 4) NULL,
    new_label          DECIMAL(18, 4) NULL,
    old_tax            DECIMAL(18, 4) NULL,
    new_tax            DECIMAL(18, 4) NULL,
    old_total          DECIMAL(18, 4) NULL,
    new_total          DECIMAL(18, 4) NULL,
    -- Invoice no. đi kèm số xưởng: không hiện ở dropdown (không phải giá) nhưng phải lưu để THU HỒI
    -- trả lại đúng như trước. Chỉ dùng cho kind = WORKSHOP. Partner KHÔNG lưu vì luồng tự tính suy
    -- partner từ SKU chứ không lấy từ file xưởng.
    old_invoice_no     VARCHAR(255)   NULL,
    new_invoice_no     VARCHAR(255)   NULL,
    recon_status_after VARCHAR(16)    NULL COMMENT 'trang thai package sau khi ap so moi',
    created_at         DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_sup_cost_suppl_detail_batch (batch_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
