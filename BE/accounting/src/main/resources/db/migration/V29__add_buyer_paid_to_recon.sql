ALTER TABLE order_reconciliation_results
  ADD COLUMN buyer_paid_self DECIMAL(12,2) NULL COMMENT 'Buyer Paid (tinh) = self_total + scan_self',
  ADD COLUMN buyer_paid_actual DECIMAL(12,2) NULL COMMENT 'Amount tu payment_history (null = chua co payment)';
