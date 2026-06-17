ALTER TABLE order_reconciliation_results
  ADD COLUMN note VARCHAR(255) NULL COMMENT 'Ghi chu doi soat (mac dinh "state: not processed"); sua tay duoc',
  ADD COLUMN seller_paid_only TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'Don state=not processed & buyer_paid=0: chi so seller_paid tong don voi payment, bo doi soat base/ship';
