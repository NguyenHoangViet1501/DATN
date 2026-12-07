-- LỊCH SỬ THAY ĐỔI của 1 kỳ đối soát doanh thu (sale_report_import_jobs) sau khi đã đối soát xong.
-- Mỗi lần chạy 1 trong 4 thao tác sau ghi 1 đợt (batch):
--   PAYMENT_HISTORY  = Bổ sung payment_history
--   LINE_CORRECTION  = Nhập file sửa đối soát (tier / discount / base / ship / tax / scan / ghi chú)
--   REMAKE           = Nhập file remake
--   REPRICE          = Đối soát lại theo bảng giá hiện tại
-- Dùng để (1) xem lại ai làm gì, lúc nào, đơn nào đổi từ đâu sang đâu; (2) THU HỒI đợt làm nhầm.
--
-- Chỉ lưu những ĐƠN CÓ THAY ĐỔI. Hai cột dữ liệu nén gzip (JSON):
--   snapshot = trạng thái TRƯỚC đợt của các đơn đó (dòng order_reconciliation_results + các dòng
--              order_reconciliation_line_results), id remade_packages vừa thêm, và mã băm trạng thái
--              SAU đợt của từng đơn (để biết đơn có bị sửa tiếp hay chưa trước khi cho thu hồi).
--   changes  = danh sách thay đổi theo đơn: trường, giá trị trước, giá trị sau (hiển thị ở tab).
-- Không tách bảng chi tiết: 1 đợt bổ sung payment / đối soát lại có thể đổi hàng nghìn đơn; ghi từng
-- dòng với khoá IDENTITY không gộp lô được → chậm. Đọc lịch sử là thao tác hiếm, giải nén là đủ.
-- Không đặt khoá ngoại sang bảng kết quả: lịch sử phải sống sót khi dòng kết quả bị xoá / ghi lại.
CREATE TABLE revenue_history_batches (
    id                   BINARY(16)   NOT NULL,
    job_id               BINARY(16)   NOT NULL COMMENT 'ky doi soat (sale_report_import_jobs.id)',
    kind                 VARCHAR(24)  NOT NULL COMMENT 'PAYMENT_HISTORY | LINE_CORRECTION | REMAKE | REPRICE',
    source_file          VARCHAR(255) NULL COMMENT 'ten file nhap; NULL voi REPRICE',
    orders_changed       INT          NOT NULL DEFAULT 0 COMMENT 'so don co thay doi',
    changes_count        INT          NOT NULL DEFAULT 0 COMMENT 'so muc thay doi (don x truong)',
    orders_matched_after INT          NOT NULL DEFAULT 0 COMMENT 'so don thay doi ma sau dot o trang thai khop',
    remakes_added        INT          NOT NULL DEFAULT 0 COMMENT 'so package remade them moi (REMAKE)',
    snapshot             LONGBLOB     NOT NULL COMMENT 'gzip JSON: trang thai truoc dot cua cac don thay doi',
    changes              LONGBLOB     NOT NULL COMMENT 'gzip JSON: danh sach thay doi truoc -> sau',
    created_by           VARCHAR(255) NULL COMMENT 'email nguoi thuc hien',
    revoked_at           DATETIME(6)  NULL COMMENT 'khac null = da thu hoi, cac don da tra ve truoc dot',
    revoked_by           VARCHAR(255) NULL,
    version              BIGINT       NOT NULL DEFAULT 0,
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_revenue_history_job (job_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
