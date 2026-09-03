import { apiFetch } from "@/lib/api/client";
import { apiEnvelope } from "@/lib/api/envelope";
import {
  productCatalogPageSchema,
  productRowListSchema,
  type ProductCatalogPage,
  type ProductRow,
} from "../schemas/product-schema";

const pageEnvelope = apiEnvelope(productCatalogPageSchema);
const rowsEnvelope = apiEnvelope(productRowListSchema);

/** Nguồn giá: giá xưởng (mặc định), giá khuyến mãi (tab KM), hoặc giá đầy đủ đã gộp (tab Giá merge). */
export type PriceSource = "FACTORY" | "PROMOTION" | "MERGED";

/** GET /api/v1/products — 20 product/trang, kèm giá summary. q = tìm tên/shortcode, tag = lọc theo tag, source = nguồn giá. */
export async function fetchProductCatalog(
  page = 0,
  size = 20,
  q = "",
  tag = "",
  source: PriceSource = "FACTORY",
  date = "",
): Promise<ProductCatalogPage> {
  const search = new URLSearchParams({ page: String(page), size: String(size), source });
  if (q.trim()) {
    search.set("q", q.trim());
  }
  if (tag) {
    search.set("tag", tag);
  }
  // Xem giá XƯỞNG hiệu lực vào 1 ngày cụ thể (yyyy-MM-dd); rỗng = hôm nay (BE mặc định).
  if (date) {
    search.set("date", date);
  }
  const res = await apiFetch(`/api/v1/products?${search.toString()}`, { schema: pageEnvelope });
  return (
    res.data ?? {
      items: [],
      columns: { tiers: [], sideFees: [], addons: [], shipping: [] },
      page,
      size,
      totalElements: 0,
      totalPages: 0,
    }
  );
}

/**
 * GET /api/v1/products/{shortcode}/variants?size=&locationId=&source=&date= — SKU của đúng 1 dòng
 * khi expand. `date` = ngày đang lọc ở bảng ngoài (rỗng = hôm nay): giá có nhiều ĐỢT nên không
 * truyền thì chi tiết SKU hiện giá đợt hôm nay còn bảng ngoài hiện đợt của ngày khác.
 */
export async function fetchProductVariants(
  shortcode: string,
  size: string,
  locationId: string,
  source: PriceSource = "FACTORY",
  date = "",
): Promise<ProductRow[]> {
  const search = new URLSearchParams({ size, locationId, source });
  if (date) {
    search.set("date", date);
  }
  const res = await apiFetch(
    `/api/v1/products/${encodeURIComponent(shortcode)}/variants?${search.toString()}`,
    { schema: rowsEnvelope },
  );
  return res.data ?? [];
}
