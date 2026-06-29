-- date_version: ngay hieu luc cua file gia day du (MERGED) — nguoi import nhap khi upload. SKU lap
-- giua cac file: chi UPDATE khi date_version moi >= date_version dang luu (file moi hon thang). NULL
-- cho nguon FACTORY/PROMOTION (khong dung). Gate o cap variant qua header sheet (1 dong/variant+nguon).
ALTER TABLE variant_price_sheets
  ADD COLUMN date_version DATE NULL COMMENT 'Ngay hieu luc gia MERGED; file moi hon ghi de SKU trung';
