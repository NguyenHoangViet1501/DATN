import { downloadCsvTemplate } from "@/lib/csv-template";

/**
 * File CSV mẫu cho "Import giá Tier 6". Cột khớp Tier6SheetParser (BE đọc theo TÊN cột): S_SKU +
 * TIER_6_PRICE (số, chấp nhận dấu $ và dấu phẩy nghìn). SKU mẫu cố ý không trùng dữ liệu thật →
 * lỡ upload nguyên file mẫu thì BE chỉ báo "SKU không khớp", không đổi giá nào.
 */
const TEMPLATE_HEADER = ["S_SKU", "TIER_6_PRICE"] as const;

const TEMPLATE_ROWS = ["MAU-SP01-Black-M,12.50", "MAU-SP01-White-L,13.75"] as const;

export function downloadTier6ImportTemplate(): void {
  downloadCsvTemplate("mau_import_gia_tier6.csv", TEMPLATE_HEADER, TEMPLATE_ROWS);
}
