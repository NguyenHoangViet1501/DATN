-- Seed master categories từ productcsv export (CATEGORY_ID → id, CATEGORY_NAME → name).
-- 10 category distinct, khớp 100% với S_CATALOG_ID/CATALOG trong base products.
-- active/version/timestamps dùng DEFAULT. Loose coupling: không FK.

INSERT INTO categories (id, name) VALUES
('NpQYY1JkxiHQSsF9', 'Accessories'),
('ymDBtA6DFk4Ms5SW', 'Decoration'),
('E6LZGYxqkJBolWDP', 'Footwear'),
('bbF0L6W8MFxm1XAN', 'Full Printed Apparel'),
('DxZXMDbZJaR0Otxs', 'Home & Living'),
('64TfHMpZN5ElDTqV', 'Licensing'),
('6tnIfaeIGT2xQFX1', 'Order With Label'),
('YG19IeK7YYhpZYlW', 'Printed Apparel'),
('TzdCF6PxyYnioSGv', 'Printed in EU'),
('p26BbzfPETQM5tbv', 'Printed in UK');
