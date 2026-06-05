import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { fetchProductCatalog, fetchProductVariants } from "../api/product-api";

/** §2.8: catalog product phân trang (20/trang) + tìm kiếm (q) + lọc tag. Giữ data cũ khi đổi trang. */
export function useProductCatalog(page: number, size = 20, q = "", tag = "") {
  return useQuery({
    queryKey: ["product-catalog", page, size, q, tag],
    queryFn: () => fetchProductCatalog(page, size, q, tag),
    placeholderData: keepPreviousData,
  });
}

/** Khoá 1 dòng để expand SKU: (shortcode, size, location). */
export interface VariantRowKey {
  shortcode: string;
  size: string;
  locationId: string;
}

/** Chi tiết SKU của đúng 1 dòng — chỉ fetch khi có dòng đang mở (key != null). */
export function useProductVariants(key: VariantRowKey | null) {
  return useQuery({
    queryKey: ["product-variants", key?.shortcode, key?.size, key?.locationId],
    queryFn: () =>
      key ? fetchProductVariants(key.shortcode, key.size, key.locationId) : Promise.resolve([]),
    enabled: key !== null,
  });
}
