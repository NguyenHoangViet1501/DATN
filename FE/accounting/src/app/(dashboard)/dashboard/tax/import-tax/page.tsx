"use client";

import { type ReactNode, useEffect, useMemo, useState } from "react";
import { ImportImportTaxDialog } from "@/components/tax/ImportImportTaxDialog";
import { ImportTaxCatalogTable } from "@/components/tax/ImportTaxCatalogTable";
import { TaxImportHistorySection } from "@/components/tax/TaxImportHistorySection";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useImportTaxes,
  useImportTaxVariants,
  useDeleteImportTax,
  type ImportTaxVariantRowKey,
} from "@/features/tax/hooks/use-tax-rates";

const PAGE_SIZE = 20;

export default function ImportTaxPage() {
  const [calcType, setCalcType] = useState<"quantity" | "package">("quantity");
  const [view, setView] = useState<"config" | "history">("config");
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tag, setTag] = useState("");
  const [importOpen, setImportOpen] = useState(false);

  // Collapse/Expand state for row detail SKUs
  const [expandedKey, setExpandedKey] = useState<string | null>(null);
  const [expandedRowKey, setExpandedRowKey] = useState<ImportTaxVariantRowKey | null>(null);

  // Debounce search input by 300ms
  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpandedKey(null);
      setExpandedRowKey(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const query = useImportTaxes(page, PAGE_SIZE, appliedQ, tag, calcType);
  const variantsQuery = useImportTaxVariants(expandedRowKey);
  const deleteMutation = useDeleteImportTax();

  // Load locations to filter by tag
  const locations = useLocations();
  const tags = useMemo(() => {
    const set = new Set((locations.data ?? []).map((l) => l.tag));
    return [...set].sort();
  }, [locations.data]);

  const data = query.data;
  const totalPages = data?.totalPages ?? 0;
  const filtering = appliedQ !== "" || tag !== "";

  const goPage = (next: number) => {
    setPage(next);
    setExpandedKey(null);
    setExpandedRowKey(null);
  };

  const onTagChange = (value: string) => {
    setTag(value);
    setPage(0);
    setExpandedKey(null);
    setExpandedRowKey(null);
  };

  const onToggle = (shortcode: string, size: string, locationId: string) => {
    const key = `${shortcode}|${size}|${locationId}`;
    if (expandedKey === key) {
      setExpandedKey(null);
      setExpandedRowKey(null);
    } else {
      setExpandedKey(key);
      setExpandedRowKey({ shortcode, size, locationId, calcType });
    }
  };

  const handleDelete = (id: number) => {
    if (confirm("Bạn có chắc chắn muốn xoá cấu hình thuế nhập khẩu này?")) {
      deleteMutation.mutate(id);
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Quản lý thuế nhập khẩu</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Cấu hình thuế nhập khẩu US/WW/EU của từng dòng sản phẩm (được phân giải và khớp từ file
            CSV).
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <button
            id="btn-open-import-tax-dialog"
            type="button"
            onClick={() => setImportOpen(true)}
            className="rounded-md bg-brand px-3 py-2 text-sm font-medium text-white hover:bg-brand/90 transition-colors"
          >
            + Import Thuế Nhập Khẩu
          </button>
        </div>
      </div>

      <ImportImportTaxDialog open={importOpen} onClose={() => setImportOpen(false)} />

      {/* Tabs Switcher */}
      <div className="flex border-b border-zinc-200">
        <button
          type="button"
          onClick={() => {
            setCalcType("quantity");
            setView("config");
            setPage(0);
            setExpandedKey(null);
            setExpandedRowKey(null);
          }}
          className={`border-b-2 px-4 py-2 text-sm font-medium transition-colors ${
            view === "config" && calcType === "quantity"
              ? "border-brand text-brand font-semibold"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Tính theo Quantity (US, WW)
        </button>
        <button
          type="button"
          onClick={() => {
            setCalcType("package");
            setView("config");
            setPage(0);
            setExpandedKey(null);
            setExpandedRowKey(null);
          }}
          className={`border-b-2 px-4 py-2 text-sm font-medium transition-colors ${
            view === "config" && calcType === "package"
              ? "border-brand text-brand font-semibold"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Tính theo Package (EU, WW)
        </button>
        <button
          type="button"
          onClick={() => setView("history")}
          className={`border-b-2 px-4 py-2 text-sm font-medium transition-colors ${
            view === "history"
              ? "border-brand text-brand font-semibold"
              : "border-transparent text-zinc-500 hover:text-zinc-700"
          }`}
        >
          Lịch sử import
        </button>
      </div>

      {view === "history" ? (
        <TaxImportHistorySection />
      ) : (
        <>
          <div className="flex flex-wrap items-center gap-3">
            <input
              id="input-search-import-tax"
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm theo tên, shortcode hoặc SKU..."
              aria-label="Tìm theo tên sản phẩm, shortcode hoặc SKU"
              className="w-full max-w-sm rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
            />
            <select
              id="select-filter-location-tag"
              value={tag}
              onChange={(e) => onTagChange(e.target.value)}
              aria-label="Lọc theo tag (location)"
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
            >
              <option value="">Tất cả tag</option>
              {tags.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>

          {query.isLoading ? (
            <p className="text-sm text-zinc-500">Đang tải danh sách thuế...</p>
          ) : query.isError ? (
            <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
              <span>Không tải được danh sách thuế nhập khẩu.</span>
              <button
                id="btn-retry-load-import-tax"
                type="button"
                onClick={() => void query.refetch()}
                className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
              >
                Thử lại
              </button>
            </div>
          ) : !data || data.items.length === 0 ? (
            <p className="text-sm text-zinc-500">
              {filtering
                ? "Không tìm thấy kết quả khớp bộ lọc."
                : "Chưa có cấu hình thuế nhập khẩu nào."}
            </p>
          ) : (
            <>
              <ImportTaxCatalogTable
                groups={data.items}
                expandedKey={expandedKey}
                onToggle={onToggle}
                variants={variantsQuery.data}
                variantsLoading={variantsQuery.isFetching}
                onDelete={handleDelete}
                deletingId={deleteMutation.isPending ? (deleteMutation.variables as number) : null}
                calcType={calcType}
              />

              <div className="flex items-center justify-between text-sm text-zinc-600">
                <span>
                  Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} sản phẩm
                </span>
                <div className="flex gap-2">
                  <PageButton
                    id="btn-prev-import-tax-page"
                    onClick={() => goPage(page - 1)}
                    disabled={page <= 0}
                  >
                    ← Trước
                  </PageButton>
                  <PageButton
                    id="btn-next-import-tax-page"
                    onClick={() => goPage(page + 1)}
                    disabled={page + 1 >= totalPages}
                  >
                    Sau →
                  </PageButton>
                </div>
              </div>
            </>
          )}
        </>
      )}
    </div>
  );
}

function PageButton({
  id,
  children,
  onClick,
  disabled,
}: {
  id?: string;
  children: ReactNode;
  onClick: () => void;
  disabled: boolean;
}) {
  return (
    <button
      id={id}
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {children}
    </button>
  );
}
