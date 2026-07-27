-- Dashboard analytics (GET /api/v1/dashboard/analytics) gộp số liệu qua NHIỀU job nên KHÔNG lọc theo
-- job_id — mọi truy vấn đều bắt đầu bằng khoảng payment_date rồi group theo seller_id/partner_name/
-- status. Bảng chỉ có index theo job_id (idx_order_recon_job*) nên các query này sẽ TABLE ACCESS FULL
-- (§1.11). Thêm index dẫn đường theo payment_date; 2 index composite phục vụ đúng 2 bộ lọc của
-- dashboard (Seller / Xưởng) để lọc + group không phải quay về bảng.
ALTER TABLE order_reconciliation_results
    ADD INDEX idx_order_recon_payment_date (payment_date),
    ADD INDEX idx_order_recon_payment_seller (payment_date, seller_id),
    ADD INDEX idx_order_recon_payment_partner (payment_date, partner_name);

-- Refund cũng được gộp theo khoảng ngày cho thẻ KPI "Tiền refund xưởng" (đang chỉ có index job_id).
ALTER TABLE refund_records
    ADD INDEX idx_refund_date (refund_date);
