-- LỊCH SỬ BỔ SUNG của 1 kỳ đối soát giá vốn: mỗi lần "Import bổ sung (report)" hoặc
-- "Import bổ sung (xưởng)" ghi 1 batch + danh sách dòng CÓ ĐỔI GIÁ (kèm giá cũ → giá mới).
-- Dùng để (1) xem lại đã bổ sung file nào, lúc nào, đổi những gì; (2) THU HỒI khi import nhầm.
--
-- Chỉ ghi dòng thực sự ĐỔI GIÁ (hoặc dòng mới thêm). Import lại nguyên file report 20k dòng mà đa
-- số không đổi thì không ghi 20k dòng lịch sử vô nghĩa.
CREATE TABLE cost_supplement_batches (
    id                BINARY(16)   NOT NULL,
    import_job_id     BINARY(16)   NOT NULL COMMENT 'kỳ đối soát (cost_import_jobs.id)',
    kind              VARCHAR(16)  NOT NULL COMMENT 'REPORT = file report | WORKSHOP = file xuong',
    source_file       VARCHAR(255) NULL,
    rows_added        INT          NOT NULL DEFAULT 0 COMMENT 'so dong/package moi them',
    rows_updated      INT          NOT NULL DEFAULT 0 COMMENT 'so dong/package doi gia',
    revoked_at        DATETIME(6)  NULL COMMENT 'khac null = da thu hoi, gia da tra ve truoc batch',
    version           BIGINT       NOT NULL DEFAULT 0,
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_cost_suppl_batch_job (import_job_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- 1 dòng = 1 line-item (kind REPORT) hoặc 1 package (kind WORKSHOP) có đổi giá trong batch đó.
-- 5 cặp cột giá dùng CHUNG cho 2 kind, ý nghĩa suy từ batches.kind:
--   REPORT   → base/ship/label/tax = sup_cost / sup_shipping_fee / sup_label_cost / sup_tax_cost
--              (không có cột tổng nên old_total/new_total luôn NULL)
--   WORKSHOP → base/ship/label/tax/total = base_cost / shipping_fee / label_fee / tax_cost /
--              total_amount
-- KHÔNG đặt khoá ngoại sang cost_records: lịch sử phải sống sót khi dòng bị xoá (vd dòng
-- chỉ-có-ở-file-xưởng bị dọn khi report bổ sung sau đó đã có package).
CREATE TABLE cost_supplement_details (
    id                 BIGINT         NOT NULL AUTO_INCREMENT,
    batch_id           BINARY(16)     NOT NULL,
    order_id           VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    package_id         VARCHAR(64)    NOT NULL DEFAULT '',
    burger_sku         VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    sup_sku            VARCHAR(64)    NOT NULL DEFAULT '' COMMENT 'rong khi kind = WORKSHOP',
    shipping_seq       VARCHAR(16)    NOT NULL DEFAULT '' COMMENT 'thuoc khoa upsert cua report',
    change_type        VARCHAR(16)    NOT NULL COMMENT 'ADDED = dong moi | UPDATED = doi gia',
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
    -- "Ship trả bởi" không phải cột giá nhưng QUYẾT ĐỊNH có lấy phí ship bên CMS hay không, nên đổi
    -- giá trị này là đổi kết quả đối soát → phải ghi lại. Chỉ dùng cho kind = REPORT.
    old_shipping_paid_by VARCHAR(32)  NULL,
    new_shipping_paid_by VARCHAR(32)  NULL,
    -- Partner + Invoice no. đi kèm giá xưởng: không hiển thị ở dropdown (không phải giá) nhưng phải
    -- lưu để THU HỒI trả lại đúng như trước. Chỉ dùng cho kind = WORKSHOP.
    old_partner        VARCHAR(255)   NULL,
    new_partner        VARCHAR(255)   NULL,
    old_invoice_no     VARCHAR(255)   NULL,
    new_invoice_no     VARCHAR(255)   NULL,
    recon_status_after VARCHAR(16)    NULL COMMENT 'trang thai package sau khi ap gia moi',
    created_at         DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_cost_suppl_detail_batch (batch_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
