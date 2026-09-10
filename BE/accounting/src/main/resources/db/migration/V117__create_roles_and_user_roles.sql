-- Phân quyền RBAC (SYSTEM_DESIGN §17). Thay cột users.role (1 user = 1 role) bằng quan hệ
-- nhiều-nhiều users <-> roles, vì sau này một người có thể vừa là kế toán vừa là quản trị.
--
-- Vai trò lấy từ doc/use_case_spec.md §1 (Actor): USER / ACCOUNTANT / ADMIN.
-- Ranh giới quyền theo spec: ADMIN = ACCOUNTANT + quyền XOÁ + đăng ký tài khoản.

CREATE TABLE roles (
    id          BINARY(16)   NOT NULL,
    code        VARCHAR(32)  NOT NULL COMMENT 'USER|ACCOUNTANT|ADMIN — khớp Actor trong use case spec',
    name        VARCHAR(128) NOT NULL COMMENT 'Tên hiển thị tiếng Việt',
    description VARCHAR(512) NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_code UNIQUE (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE user_roles (
    user_id BINARY(16) NOT NULL,
    role_id BINARY(16) NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id) ON DELETE RESTRICT
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Index chiều ngược (PK đã phủ chiều user_id -> role_id).
CREATE INDEX idx_user_roles_role ON user_roles (role_id);

-- UUID cố định để mọi môi trường (local/docker/server) có cùng id, tiện đối chiếu khi debug.
-- UUID_TO_BIN KHÔNG dùng cờ swap: Hibernate ghi/đọc cột UUID theo thứ tự byte chuẩn, bật cờ swap
-- sẽ khiến app đọc ra một UUID khác với chuỗi ghi ở đây.
INSERT INTO roles (id, code, name, description)
VALUES (UUID_TO_BIN('00000000-0000-0000-0000-000000000001'), 'USER', 'Người dùng',
        'Chỉ thao tác xác thực cơ bản: đăng nhập, đăng xuất, đổi mật khẩu, xem thông tin cá nhân.'),
       (UUID_TO_BIN('00000000-0000-0000-0000-000000000002'), 'ACCOUNTANT', 'Kế toán viên',
        'Nhập liệu danh mục, import báo cáo, đối soát doanh thu và giá vốn. KHÔNG có quyền xoá.'),
       (UUID_TO_BIN('00000000-0000-0000-0000-000000000003'), 'ADMIN', 'Quản trị viên',
        'Toàn quyền: mọi quyền của kế toán viên, cộng quyền xoá và đăng ký tài khoản.');

-- Chuyển dữ liệu từ cột users.role cũ sang bảng nối. Role lạ (nếu có) quy về USER để không mất user.
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u
         JOIN roles r
              ON r.code = CASE WHEN u.role IN ('USER', 'ACCOUNTANT', 'ADMIN') THEN u.role ELSE 'USER' END;

-- Cột role cũ không còn là nguồn sự thật — bỏ để tránh hai chỗ lưu quyền lệch nhau.
ALTER TABLE users DROP COLUMN role;

-- Nâng các tài khoản CÓ TỪ TRƯỚC migration này lên ADMIN.
--
-- Bắt buộc phải có: tất cả user hiện tại đang mang role mặc định 'USER', mà theo use_case_spec
-- thì USER không có quyền gọi bất kỳ API nghiệp vụ nào. Không có dòng này thì ngay sau khi
-- deploy sẽ KHÔNG CÒN AI vào được hệ thống, kể cả để tự cấp quyền cho mình.
--
-- Chỉ áp cho user đã tồn tại — tài khoản đăng ký sau này vẫn chỉ được 'USER', việc nâng quyền
-- là thao tác có chủ đích của quản trị viên.
--
-- Hạ quyền một người về đúng vai trò thật:
--   DELETE ur FROM user_roles ur JOIN users u ON u.id = ur.user_id
--     JOIN roles r ON r.id = ur.role_id
--    WHERE u.email = 'ai.do@example.com' AND r.code = 'ADMIN';
--   INSERT INTO user_roles (user_id, role_id)
--   SELECT u.id, r.id FROM users u JOIN roles r ON r.code = 'ACCOUNTANT'
--    WHERE u.email = 'ai.do@example.com';
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u
         JOIN roles r ON r.code = 'ADMIN'
WHERE NOT EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id);
