import { downloadCsvTemplate } from "@/lib/csv-template";

/**
 * File CSV mẫu cho "Import tier seller". Cột khớp SellerTierParser (BE đọc theo TÊN cột):
 * S_USER_ID (hoặc S_ID), S_NAME, S_EMAIL, N_TIER, D_CREATE, D_EXPIRE (hoặc D_UPDATE). D_EXPIRE để
 * trống = tier không hết hạn.
 */
const TEMPLATE_HEADER = [
  "S_USER_ID",
  "S_NAME",
  "S_EMAIL",
  "N_TIER",
  "D_CREATE",
  "D_EXPIRE",
] as const;

// Mã seller cố ý KHÔNG trùng seller thật (mẫu cũ dùng A36124/A36125 là seller có thật → lỡ upload
// nguyên file mẫu sẽ ghi đè tier của họ).
const TEMPLATE_ROWS = [
  "MAU-SELLER-01,Nguyen Van A,sellera@example.com,3,2026-07-01 00:00:00,2026-12-31 23:59:59",
  "MAU-SELLER-02,Tran Thi B,sellerb@example.com,5,2026-07-01 00:00:00,",
] as const;

export const SELLER_TIER_REQUIRED_COLUMNS = ["S_USER_ID", "N_TIER", "D_CREATE"] as const;

export function downloadSellerTierTemplate(): void {
  downloadCsvTemplate("mau_import_tier_seller.csv", TEMPLATE_HEADER, TEMPLATE_ROWS);
}
