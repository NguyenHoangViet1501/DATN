-- Handbook §1.11.7: Flyway migration, zero-downtime.
-- Naming: V<version>__<description>.sql  (vd V1.2.3__add_index_orders_user_id.sql)
-- KHÔNG sửa migration đã apply prod, chỉ tạo migration mới.
-- KHÔNG DROP COLUMN / RENAME COLUMN / DROP TABLE trong single deploy → expand-and-contract.
-- Mỗi migration nên có rollback script (ghi chú ở comment hoặc file riêng).

-- Baseline rỗng — bảng đầu tiên sẽ được thêm ở các migration tiếp theo (V2__...).
SELECT 1;
