-- Bang tham chieu thue suat, tach 2 bang theo 2 module (eu/us) de sua doc lap, tranh de code.
-- rate luu dang phan so 4 chu so thap phan (handbook 1.8): 20% -> 0.2000; 25.5% -> 0.2550.
-- code = ma viet tat (ISO-2 cho EU / ma bang cho US) lam khoa chinh, map truc tiep voi report.

CREATE TABLE eu_tax_rates (
  code         VARCHAR(8)    NOT NULL COMMENT 'Ma viet tat ISO-2 (vd DE, FR)',
  country_name VARCHAR(64)   NOT NULL COMMENT 'Ten nuoc (Destination)',
  rate         DECIMAL(6, 4) NOT NULL COMMENT 'Thue suat dang phan so: 0.2000 = 20%',
  version      BIGINT        NULL,
  created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE us_tax_rates (
  code       VARCHAR(8)    NOT NULL COMMENT 'Ma bang (vd TX, FL)',
  state_name VARCHAR(64)   NOT NULL COMMENT 'Ten bang (Destination)',
  rate       DECIMAL(6, 4) NOT NULL COMMENT 'Thue suat dang phan so: 0.0875 = 8.75%',
  version    BIGINT        NULL,
  created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Seed thue suat EU (IOSS) tu bang tham chieu (28 nuoc).
INSERT INTO eu_tax_rates (code, country_name, rate) VALUES
('AT', 'Austria', 0.2000),
('BE', 'Belgium', 0.2100),
('BG', 'Bulgaria', 0.2000),
('HR', 'Croatia', 0.2500),
('CY', 'Cyprus', 0.1900),
('CZ', 'Czech Republic', 0.2100),
('DK', 'Denmark', 0.2500),
('EE', 'Estonia', 0.2400),
('FI', 'Finland', 0.2550),
('FR', 'France', 0.2000),
('DE', 'Germany', 0.1900),
('GR', 'Greece', 0.2400),
('HU', 'Hungary', 0.2700),
('IE', 'Ireland', 0.2300),
('IT', 'Italy', 0.2200),
('LV', 'Latvia', 0.2100),
('LT', 'Lithuania', 0.2100),
('LU', 'Luxembourg', 0.1700),
('MT', 'Malta', 0.1800),
('NL', 'Netherlands', 0.2100),
('PL', 'Poland', 0.2300),
('PT', 'Portugal', 0.2300),
('RO', 'Romania', 0.2100),
('SK', 'Slovakia', 0.2300),
('SI', 'Slovenia', 0.2200),
('ES', 'Spain', 0.2100),
('SE', 'Sweden', 0.2500),
('GB', 'United Kingdom', 0.2000);

-- Seed thue suat US theo bang tham chieu (combined tax rate).
INSERT INTO us_tax_rates (code, state_name, rate) VALUES
('WY', 'Wyoming', 0.0600),
('FL', 'Florida', 0.0750),
('MN', 'Minnesota', 0.0888),
('TX', 'Texas', 0.0875),
('OH', 'Ohio', 0.0880),
('WI', 'Wisconsin', 0.0550),
('KS', 'Kansas', 0.0850),
('VA', 'Virginia', 0.0630),
('IL', 'Illinois', 0.1075),
('IN', 'Indiana', 0.0700);
