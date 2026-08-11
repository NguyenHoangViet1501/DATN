-- O "Color" cua file gia/thue khong phai luon la MOT mau: no co the la CA DANH SACH mau, vd
-- "Ash,Black,Cardinal Red,...,Sand,White" (191 ky tu). Logic import hieu duoc dang nay (tach theo
-- dau phay), nhung dong CANH BAO ghi vao bang chi tiet job thi luu nguyen o do -> vuot
-- VARCHAR(64) -> "Data too long for column 'color_name'" -> ca lan import bi rollback, nguoi dung
-- lai thay thong bao "Dinh dang file import khong hop le" nen di tim loi o header.
--
-- Noi cot len 512 cho CA HAI bang (bang gia da co san quy man tuong tu, chi la chua no). Tang kem
-- viec cat chuoi o tang luu (xem cap(...) trong service) de du lieu la khong bao gio lam hong ca
-- lan import nua.
ALTER TABLE import_tax_job_details
    MODIFY color_name VARCHAR(512) NULL COMMENT 'co the la danh sach mau lay nguyen tu file';

ALTER TABLE price_import_job_details
    MODIFY color_name VARCHAR(512) NULL COMMENT 'co the la danh sach mau lay nguyen tu file';
