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

/** GET /api/v1/products — 20 product/trang, kèm giá summary. q = tìm tên/shortcode, tag = lọc theo tag. */
export async function fetchProductCatalog(
  page = 0,
  size = 20,
  q = "",
  tag = "",
): Promise<ProductCatalogPage> {
  const search = new URLSearchParams({ page: String(page), size: String(size) });
  if (q.trim()) {
    search.set("q", q.trim());
  }
  if (tag) {
    search.set("tag", tag);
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

/** GET /api/v1/products/{shortcode}/variants?size=&locationId= — SKU của đúng 1 dòng khi expand. */
export async function fetchProductVariants(
  shortcode: string,
  size: string,
  locationId: string,
): Promise<ProductRow[]> {
  const search = new URLSearchParams({ size, locationId });
  const res = await apiFetch(
    `/api/v1/products/${encodeURIComponent(shortcode)}/variants?${search.toString()}`,
    { schema: rowsEnvelope },
  );
  return res.data ?? [];
}
