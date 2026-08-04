-- Xoá mềm 1 kỳ tier seller (import tay sai). deleted=1 → ẩn khỏi danh sách + đối soát; import lại
-- đúng (seller_id, effective_from) sẽ hồi sinh (deleted=0). UNIQUE (seller_id, effective_from) vẫn
-- giữ nên dòng đã xoá vẫn chiếm khoá — upsert tìm cả dòng đã xoá để cập nhật, tránh đụng khoá.
ALTER TABLE seller_tier_history
    ADD COLUMN deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'xoá mềm kỳ tier (1=ẩn)';
