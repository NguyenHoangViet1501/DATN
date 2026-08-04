-- Seller mien thue VAT (nguon Oracle: psp.TB_USER_VAT_NUMBERS, chi lay s_state = 'approved').
-- Bang doc lap, KHONG khoa ngoai (master tra cuu). s_id giu nguyen S_ID goc lam khoa chinh.
-- Dot nay chi tao bang + seed du lieu mau tu file export + hien thi len FE; dong bo Oracle lam sau.
CREATE TABLE vat_exempt_sellers (
    s_id           VARCHAR(64)  NOT NULL COMMENT 'S_ID he thong nguon (giu nguyen ID goc)',
    user_id        VARCHAR(32)  NOT NULL COMMENT 'S_USER_ID',
    vat_number     VARCHAR(32)  NULL     COMMENT 'S_VAT_NUMBER',
    country_code   VARCHAR(2)   NULL     COMMENT 'S_COUNTRY_CODE (ISO-2)',
    company        VARCHAR(255) NULL     COMMENT 'S_COMPANY',
    valid          BIT(1)       NOT NULL DEFAULT b'1' COMMENT 'N_VALID (1 = hop le)',
    state          VARCHAR(32)  NOT NULL COMMENT 'S_STATE (vd approved)',
    source_created DATE         NULL     COMMENT 'D_CREATE tu he thong nguon',
    source_updated DATE         NULL     COMMENT 'D_UPDATE tu he thong nguon',
    version        BIGINT       NULL,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (s_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Seed du lieu mau tu file export (chi cac dong s_state = 'approved').
INSERT INTO vat_exempt_sellers
    (s_id, user_id, vat_number, country_code, company, valid, state, source_created, source_updated)
VALUES
('Srl4deadJ0aEkOPj', 'A27428', 'PL7272445205', 'PL', 'ROBERT JAZGARA', b'1', 'approved', '2025-08-11', NULL),
('W8IGSijuQ4B216N5', 'A29476', 'ATU74581419', 'AT', 'Schneidhofer-Derler Bernhard', b'1', 'approved', '2025-08-11', '2025-08-11');
