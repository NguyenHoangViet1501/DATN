-- Tách membership zone ship theo NGUỒN GIÁ. Trước đây shipping_zone_members chỉ khoá theo tag →
-- import CTKM (PROMOTION) ghi đè zone của xưởng (FACTORY) cùng tag. Thêm price_source để 2 nguồn
-- giữ bộ zone riêng (giống price_source ở các bảng giá). Dữ liệu cũ = FACTORY.
ALTER TABLE shipping_zone_members
    ADD COLUMN price_source VARCHAR(16) NOT NULL DEFAULT 'FACTORY'
        COMMENT 'FACTORY | PROMOTION' AFTER member_code,
    DROP INDEX uk_zone_member_tag_code,
    ADD CONSTRAINT uk_zone_member_tag_code_source UNIQUE (tag, member_code, price_source);
