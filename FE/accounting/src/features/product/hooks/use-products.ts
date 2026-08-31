import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { fetchProductCatalog, fetchProductVariants, type PriceSource } from "../api/product-api";

/** §2.8: catalog product phân trang (20/trang) + tìm kiếm (q) + lọc tag + nguồn giá. Giữ data cũ khi đổi trang. */
export function useProductCatalog(
  page: number,
  size = 20,
  q = "",
  tag = "",
  source: PriceSource = "FACTORY",
  date = "",
) {
  return useQuery({
    queryKey: ["product-catalog", page, size, q, tag, source, date],
    queryFn: () => fetchProductCatalog(page, size, q, tag, source, date),
    placeholderData: keepPreviousData,
  });
}

/** Khoá 1 dòng để expand SKU: (shortcode, size, location). */
export interface VariantRowKey {
  shortcode: string;
  size: string;
  locationId: string;
}

/**
 * Chi tiết SKU của đúng 1 dòng — chỉ fetch khi có dòng đang mở (key != null). `date` nằm trong
 * queryKey để đổi ngày ở bảng ngoài là refetch, không hiện lại giá của đợt cũ trong cache.
 */
export function useProductVariants(
  key: VariantRowKey | null,
  source: PriceSource = "FACTORY",
  date = "",
) {
  return useQuery({
    queryKey: ["product-variants", key?.shortcode, key?.size, key?.locationId, source, date],
    queryFn: () =>
      key
        ? fetchProductVariants(key.shortcode, key.size, key.locationId, source, date)
        : Promise.resolve([]),
    enabled: key !== null,
  });
}
