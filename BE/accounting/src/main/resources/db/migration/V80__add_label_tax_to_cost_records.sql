-- Doi soat gia von: them 2 cot moi tu report (SUP_LABEL_COST, SUP_TAX_COST = so CMS per-line) va 2
-- cot moi tu file xuong template (Label fee, Tax = so xuong per-package), cong don theo package giong
-- co che sup_cost/sup_shipping. Tong CMS package = base + ship + label + tax; tong xuong lay tu
-- total_amount (da co). Them chenh lech label/tax theo package.
ALTER TABLE cost_records
    ADD COLUMN sup_label_cost DECIMAL(18, 4) NULL COMMENT 'Label cost CMS per-line (report SUP_LABEL_COST)',
    ADD COLUMN sup_tax_cost   DECIMAL(18, 4) NULL COMMENT 'Tax cost CMS per-line (report SUP_TAX_COST)',
    ADD COLUMN label_fee      DECIMAL(18, 4) NULL COMMENT 'Label fee xuong theo package (file template)',
    ADD COLUMN tax_cost       DECIMAL(18, 4) NULL COMMENT 'Tax xuong theo package (file template)',
    ADD COLUMN pkg_label_cms  DECIMAL(18, 4) NULL COMMENT 'Tong label CMS theo package = sum(sup_label_cost)',
    ADD COLUMN pkg_tax_cms    DECIMAL(18, 4) NULL COMMENT 'Tong tax CMS theo package = sum(sup_tax_cost)',
    ADD COLUMN label_diff     DECIMAL(18, 4) NULL COMMENT 'Chenh lech label = pkg_label_cms - label_fee (xuong)',
    ADD COLUMN tax_diff       DECIMAL(18, 4) NULL COMMENT 'Chenh lech tax = pkg_tax_cms - tax_cost (xuong)';
