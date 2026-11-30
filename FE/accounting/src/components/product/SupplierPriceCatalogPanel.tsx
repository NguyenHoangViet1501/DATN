"use client";

import { useEffect, useMemo, useState } from "react";
import { ProductFilterBar } from "@/components/product/ProductFilterBar";
import { SupplierPriceTable } from "@/components/product/SupplierPriceTable";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useSupplierCatalog,
  useSupplierRowVariants,
  type SupplierRowKey,
} from "@/features/supplier-price/hooks/use-supplier-catalog";

const PAGE_SIZE = 20;

/**
 * Bảng giá trả sup: lọc (từ khoá, xưởng, ngày xem đợt giá) + bảng + phân trang — GIỮ STATE CỤC BỘ
 * y như tab giá xưởng.
 *
 * <p>KHÔNG đẩy bộ lọc lên URL: ô {@code <input type="date">} bắn onChange ngay khi người dùng mới
 * gõ dở phần năm ("26" → 0026-…); nếu ghi vào URL rồi render lại giá trị đó thì ô nhập bị ghi đè
 * giữa chừng, không nhập xuôi được (phải nhập ngược từ năm).
 */
export function SupplierPriceCatalogPanel() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  const [date, setDate] = useState("");
  const [expanded, setExpanded] = useState<SupplierRowKey | null>(null);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpanded(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const catalog = useSupplierCatalog(page, PAGE_SIZE, appliedQ, tag, date);
  const variantsQuery = useSupplierRowVariants(expanded, date);
  const locations = useLocations();
  const tags = useMemo(() => {
    const set = new Set((locations.data ?? []).map((l) => l.tag));
    return [...set].sort();
  }, [locations.data]);

  const data = catalog.data;
  const filtering = appliedQ !== "" || tag !== "";
  const expandedKey = expanded
    ? `${expanded.shortcode}|${expanded.size}|${expanded.locationId}`
    : null;

  const onToggleRow = (shortcode: string, size: string, locationId: string) => {
    setExpanded((cur) =>
      cur && cur.shortcode === shortcode && cur.size === size && cur.locationId === locationId
        ? null
        : { shortcode, size, locationId },
    );
  };

  return (
    <div className="flex flex-col gap-4">
      <ProductFilterBar
        search={search}
        onSearchChange={setSearch}
        tag={tag}
        onTagChange={(value) => {
          setTag(value);
          setPage(0);
          setExpanded(null);
        }}
        tags={tags}
        date={date}
        onDateChange={(value) => {
          setDate(value);
          setPage(0);
          setExpanded(null);
        }}
      />

      {catalog.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải bảng giá trả sup...
        </div>
      ) : catalog.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng giá trả sup.</span>
          <Button variant="outline" size="sm" onClick={() => void catalog.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {filtering
              ? "Không tìm thấy sản phẩm khớp bộ lọc (hoặc đợt giá của ngày đang xem không có dữ liệu)."
              : "Chưa có bảng giá trả sup nào. Dùng nút “Cập nhật sản phẩm & giá” ở trang Danh sách sản phẩm, chọn loại giá “Giá trả sup”."}
          </p>
        </div>
      ) : (
        <>
          <SupplierPriceTable
            groups={data.items}
            columns={data.columns}
            expandedKey={expandedKey}
            onToggle={onToggleRow}
            variants={variantsQuery.data}
            variantsLoading={variantsQuery.isLoading}
          />
          <Pagination
            page={page}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            onPageChange={(next) => {
              setExpanded(null);
              setPage(next);
            }}
            itemLabel="sản phẩm"
          />
        </>
      )}
    </div>
  );
}
