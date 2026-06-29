-- Người dùng đăng nhập hệ thống. Giai đoạn này chỉ email + mật khẩu (hash BCrypt), chưa JWT/xác thực
-- email/phân quyền. Để sẵn các cột mở rộng sau: status, email_verified, role, last_login_at.
CREATE TABLE users (
    id             BINARY(16)   NOT NULL,
    email          VARCHAR(255) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL COMMENT 'BCrypt (~60 ký tự)',
    display_name   VARCHAR(255) NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE|LOCKED|DISABLED (mở rộng)',
    email_verified BIT(1)       NOT NULL DEFAULT b'0'      COMMENT 'mở rộng: xác thực email',
    role           VARCHAR(32)  NOT NULL DEFAULT 'USER'    COMMENT 'mở rộng: phân quyền (RBAC)',
    last_login_at  DATETIME(6)  NULL                       COMMENT 'mở rộng: lần đăng nhập gần nhất',
    version        BIGINT       NOT NULL DEFAULT 0,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)  NULL     DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
