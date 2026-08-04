-- Them cot us vao bang locations de xac dinh xuong thuoc US
ALTER TABLE locations
    ADD COLUMN us TINYINT(1) NOT NULL DEFAULT 0
    COMMENT 'Xuong thuoc khu vuc US (khong duoc dong thoi la EU): 0 = khong, 1 = co';
