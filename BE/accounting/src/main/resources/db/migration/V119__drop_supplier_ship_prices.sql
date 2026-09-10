-- Bỏ hẳn phân hệ "Giá ship trả sup".
--
-- Quyết định của chủ dự án (2026-09-10): đối soát giá vốn chỉ dùng BẢNG GIÁ TRẢ SUP, không tính
-- riêng phí ship xưởng nữa — coi như 3 xưởng đang có bảng giá ship (Breva, Hatta, Rocky) không thu
-- phí ship. Xoá hẳn khỏi schema thay vì để lại bảng rỗng, để sơ đồ ERD / tài liệu thiết kế không
-- còn thực thể không dùng tới.
--
-- Dữ liệu bị xoá tại thời điểm chạy migration:
--   supplier_ship_weight_prices : 1.686 dòng (Breva 126, Hatta 986, Rocky 287 đang hiệu lực;
--                                 Rocky UK 287 dòng đã tắt từ trước)
--   supplier_ship_import_jobs   : 4 đợt import
--
-- KHÔNG KHÔI PHỤC ĐƯỢC bằng migration. Nếu cần lấy lại: trích 2 bảng này từ file dump
-- doc/accounting_data.sql (bản trước 2026-09-10).
--
-- Ảnh hưởng tới đối soát: 3 calculator Breva/Hatta/Rocky đều đã có sẵn nhánh "bảng giá ship rỗng
-- thì bỏ qua phần ship", nên phí ship về 0 mà không cần sửa logic tính. Xem
-- SupplierCostPriceLookup#weightShipTiers.

DROP TABLE IF EXISTS supplier_ship_weight_prices;
DROP TABLE IF EXISTS supplier_ship_import_jobs;
