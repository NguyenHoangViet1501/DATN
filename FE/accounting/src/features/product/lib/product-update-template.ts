import { downloadCsvTemplate } from "@/lib/csv-template";

/**
 * File CSV mẫu cho "Import file cập nhật sản phẩm". Cột khớp ProductUpdateParser (BE đọc theo TÊN
 * cột, không phân biệt hoa thường, không phụ thuộc thứ tự). Bắt buộc: PRODUCT_VARIANT_ID, S_SKU.
 */
const TEMPLATE_HEADER = [
  "LOCATION_ID",
  "LOCATION_NAME",
  "LOCATION_INFO",
  "LOCATION_TAG",
  "PRODUCT_VARIANT_ID",
  "PRODUCT_VARIANT_COLOR",
  "PRODUCT_VARIANT_SIZE",
  "S_SKU",
  "S_SHORT_CODE",
  "PRODUCT_ID",
  "PRODUCT_NAME",
  "CATEGORY_ID",
  "CATEGORY_NAME",
] as const;

// Dữ liệu minh hoạ — shortcode/id cố ý KHÔNG trùng dữ liệu thật để lỡ upload nguyên file mẫu cũng
// không gắn variant giả vào sản phẩm có sẵn.
const TEMPLATE_ROWS = [
  "MAULOC0000000001,Xuong Mau A,Xuong Mau A,TagMau,MAUVAR0000000001,Black,M,MAU-SP01-Black-M,MAU-SP01,MAUPRD0000000001,San pham mau (US),MAUCAT0000000001,Danh muc mau",
  "MAULOC0000000001,Xuong Mau A,Xuong Mau A,TagMau,MAUVAR0000000002,White,L,MAU-SP01-White-L,MAU-SP01,MAUPRD0000000001,San pham mau (US),MAUCAT0000000001,Danh muc mau",
] as const;

export function downloadProductUpdateTemplate(): void {
  downloadCsvTemplate("mau_import_cap_nhat_san_pham.csv", TEMPLATE_HEADER, TEMPLATE_ROWS);
}
