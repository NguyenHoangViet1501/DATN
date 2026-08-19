-- Them cot uk vao bang locations de xac dinh xuong thuoc UK.
-- Rule VAT UK (tu 10/7/2026): chi tinh VAT UK khi xuong thuoc UK VA don ship den UK.
-- Ba co eu/us/uk loai tru nhau: thuoc UK thi khong the dong thoi thuoc EU hoac US.
ALTER TABLE locations
    ADD COLUMN uk TINYINT(1) NOT NULL DEFAULT 0
    COMMENT 'Xuong thuoc khu vuc UK (khong duoc dong thoi la EU/US): 0 = khong, 1 = co';
