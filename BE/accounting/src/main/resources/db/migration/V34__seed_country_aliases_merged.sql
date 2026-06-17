-- Bo sung alias cho cac nuoc XUAT HIEN o file gia day du (MERGED) ma V28 chua co: Mexico, Brazil,
-- Canada, Australia. country_name UPPERCASE khop cot COUNTRY trong sale report; iso2 khop
-- shipping_zone_members.member_code (zone C_MX/C_BR/C_CA/C_AU do import file MERGED tu tao).
INSERT INTO country_aliases (country_name, iso2) VALUES
('MEXICO', 'MX'),
('BRAZIL', 'BR'),
('CANADA', 'CA'),
('AUSTRALIA', 'AU');
