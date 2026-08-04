-- Fix: seed V66 chèn version = NULL → Hibernate @Version tăng version khi update / xoá mềm gây
-- NPE (LongJavaType.next(null)) → rollback. Backfill 0 và ép NOT NULL DEFAULT 0 (như bảng locations)
-- để mọi dòng luôn có version hợp lệ, không tái diễn.
UPDATE vat_exempt_sellers SET version = 0 WHERE version IS NULL;

ALTER TABLE vat_exempt_sellers MODIFY COLUMN version BIGINT NOT NULL DEFAULT 0;
