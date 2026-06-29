-- Seed 28 nước có zone ship riêng (theo bảng "2.4.5.5 PEP - Tax rate" — danh sách EU/UK).
-- country_name UPPERCASE khớp cột COUNTRY trong sale report; iso2 khớp shipping_zone_members.member_code.
-- Nước ngoài danh sách này (Canada, Australia, Switzerland, Iceland...) cố tình KHÔNG map → fallback WW.
-- version/timestamps dùng DEFAULT.

INSERT INTO country_aliases (country_name, iso2) VALUES
('AUSTRIA', 'AT'),
('BELGIUM', 'BE'),
('BULGARIA', 'BG'),
('CROATIA', 'HR'),
('CYPRUS', 'CY'),
('CZECH REPUBLIC', 'CZ'),
('DENMARK', 'DK'),
('ESTONIA', 'EE'),
('FINLAND', 'FI'),
('FRANCE', 'FR'),
('GERMANY', 'DE'),
('GREECE', 'GR'),
('HUNGARY', 'HU'),
('IRELAND', 'IE'),
('ITALY', 'IT'),
('LATVIA', 'LV'),
('LITHUANIA', 'LT'),
('LUXEMBOURG', 'LU'),
('MALTA', 'MT'),
('NETHERLANDS', 'NL'),
('POLAND', 'PL'),
('PORTUGAL', 'PT'),
('ROMANIA', 'RO'),
('SLOVAKIA', 'SK'),
('SLOVENIA', 'SI'),
('SPAIN', 'ES'),
('SWEDEN', 'SE'),
('UNITED KINGDOM', 'GB');
