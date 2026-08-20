import { keepPreviousData, useQuery } from "@tanstack/react-query";
import {
  fetchSupplierCatalog,
  fetchSupplierRowVariants,
} from "../api/supplier-price-api";

/** 1 dòng đang mở rộng (size × xưởng của 1 shortcode) → khoá query chi tiết SKU. */
export interface SupplierRowKey {
  shortcode: string;
  size: string;
  locationId: string;
}

/** Bảng giá trả sup phân trang + lọc (từ khoá, xưởng, ngày xem). Giữ data cũ khi đổi trang. */
export function useSupplierCatalog(
  page: number,
  size: number,
  q: string,
  tag: string,
  date: string,
) {
  return useQuery({
    queryKey: ["supplier-catalog", page, size, q, tag, date],
    queryFn: () => fetchSupplierCatalog(page, size, q, tag, date),
    placeholderData: keepPreviousData,
  });
}

/** Chi tiết SKU của dòng đang mở (lazy: chỉ chạy khi có dòng mở). */
export function useSupplierRowVariants(row: SupplierRowKey | null, date: string) {
  return useQuery({
    queryKey: ["supplier-catalog-variants", row?.shortcode, row?.size, row?.locationId, date],
    queryFn: () =>
      fetchSupplierRowVariants(row?.shortcode ?? "", row?.size ?? "", row?.locationId ?? "", date),
    enabled: row !== null,
  });
}
