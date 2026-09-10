-- Rút mô hình phân quyền từ 3 vai trò xuống còn 2: USER và ADMIN.
--
-- Quyết định của chủ dự án (2026-09-10): USER chính là kế toán viên — người làm nghiệp vụ hằng
-- ngày. ADMIN = USER cộng thêm quyền quản lý tài khoản.
--
-- LƯU Ý: doc/use_case_spec.md §1 vẫn đang mô tả 3 Actor (User / Accountant / Admin). Sau thay đổi
-- này code KHÔNG còn khớp tài liệu — cần sửa tài liệu cho khớp trước khi bảo vệ đồ án.

-- 1) Ai đang là ACCOUNTANT thì phải có USER (thực tế V117 đã gán kèm USER cho mọi người, câu này
--    để phòng trường hợp dữ liệu được sửa tay ở môi trường khác).
INSERT INTO user_roles (user_id, role_id)
SELECT ur.user_id, u_role.id
FROM user_roles ur
         JOIN roles r ON r.id = ur.role_id AND r.code = 'ACCOUNTANT'
         JOIN roles u_role ON u_role.code = 'USER'
WHERE NOT EXISTS (SELECT 1
                  FROM user_roles x
                  WHERE x.user_id = ur.user_id
                    AND x.role_id = u_role.id);

-- 2) Gỡ liên kết tới ACCOUNTANT.
DELETE ur
FROM user_roles ur
         JOIN roles r ON r.id = ur.role_id
WHERE r.code = 'ACCOUNTANT';

-- 3) Xoá hẳn vai trò. BẮT BUỘC phải xoá: cột roles.code map sang enum RoleCode ở tầng Java, để sót
--    dòng 'ACCOUNTANT' sẽ làm Hibernate ném lỗi khi đọc bảng roles.
DELETE
FROM roles
WHERE code = 'ACCOUNTANT';

-- 4) USER giờ mang nghĩa khác hẳn V117 (trước: chỉ đăng nhập; nay: nhân viên làm nghiệp vụ).
UPDATE roles
SET name        = 'Kế toán viên',
    description = 'Nhân viên nghiệp vụ: danh mục, import báo cáo, đối soát doanh thu và giá vốn.'
WHERE code = 'USER';

UPDATE roles
SET description = 'Toàn quyền: mọi quyền của kế toán viên, cộng quyền quản lý tài khoản người dùng.'
WHERE code = 'ADMIN';
