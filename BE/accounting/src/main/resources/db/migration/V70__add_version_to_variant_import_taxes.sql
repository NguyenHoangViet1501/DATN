-- Bo sung cot version de phuc vu optimistic locking (@Version) cho variant_import_taxes
ALTER TABLE variant_import_taxes ADD COLUMN version BIGINT NOT NULL DEFAULT 0 COMMENT 'Phien ban de lock optimistic';
