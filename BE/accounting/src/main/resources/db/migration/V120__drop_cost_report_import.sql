-- Bỏ hẳn phân hệ "Import report" của Đối soát giá vốn (đối soát theo số giá vốn đọc sẵn trong file
-- report, tạo từ V49).
--
-- Quyết định của chủ dự án: đối soát giá vốn chỉ dùng luồng "Tự tính theo bảng giá"
-- (supplier_cost_*). Tab "Import report" đã ẩn khỏi giao diện từ 2026-09-10; nay gỡ luôn code
-- backend / frontend và xoá bảng để schema không còn thực thể không dùng tới.
--
-- Không có FOREIGN KEY nào trỏ vào 5 bảng này; luồng tự tính đọc / ghi bảng supplier_cost_* riêng
-- nên không bị ảnh hưởng.
--
-- KHÔNG KHÔI PHỤC ĐƯỢC bằng migration. Nếu cần lấy lại dữ liệu cũ: trích 5 bảng này từ file dump
-- doc/accounting_data.sql.

DROP TABLE IF EXISTS cost_supplement_details;
DROP TABLE IF EXISTS cost_supplement_batches;
DROP TABLE IF EXISTS cost_record_notes;
DROP TABLE IF EXISTS cost_records;
DROP TABLE IF EXISTS cost_import_jobs;
