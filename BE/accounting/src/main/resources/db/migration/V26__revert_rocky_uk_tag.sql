-- Revert V25: KHÔNG gộp tag 'Rocky UK' → 'Rocky' nữa. Print Logistics UK (xMpfnrJBLiHCZMCG) là
-- location RIÊNG (khác name với Print Logistics) nên giữ tag riêng 'Rocky UK'. Việc gộp giá Rocky UK
-- vào Rocky (nếu cần) xử lý ở tầng import/parser, KHÔNG gộp ở location master.
-- V25 đã apply (forward-only, không sửa/xoá V25) → revert bằng migration tiến này.
-- Định danh theo ID (sau V25 cả 2 location đều tag 'Rocky' nên không thể WHERE theo tag).
UPDATE locations SET tag = 'Rocky UK' WHERE id = 'xMpfnrJBLiHCZMCG';
