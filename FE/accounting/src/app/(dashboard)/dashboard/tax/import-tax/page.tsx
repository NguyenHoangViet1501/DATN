"use client";

import { useEffect, useMemo, useState } from "react";
import { Upload } from "lucide-react";
import { ImportImportTaxDialog } from "@/components/tax/ImportImportTaxDialog";
import { ImportTaxCatalogTable } from "@/components/tax/ImportTaxCatalogTable";
import { ImportTaxFilterBar } from "@/components/tax/ImportTaxFilterBar";
import { ImportTaxTabs } from "@/components/tax/ImportTaxTabs";
import { useIsAdmin } from "@/stores/auth-store";
import { TaxImportHistorySection } from "@/components/tax/TaxImportHistorySection";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { useLocations } from "@/features/location/hooks/use-locations";
import {
  useDeleteImportTax,
  useImportTaxes,
  useImportTaxVariants,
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
  // Import / xem lịch sử / thu hồi / xoá cấu hình thuế chỉ dành cho quản trị viên — BE chặn bằng
  // @PreAuthorize. Xem danh mục thuế, lọc, tìm kiếm thì cả hai vai trò dùng chung.
  const isAdmin = useIsAdmin();
  // Thuế nhập khẩu có hiệu lực theo ngày → bảng xem tại 1 mốc; rỗng = hôm nay (BE tự lấy).
  const [viewAt, setViewAt] = useState("");

  const [expandedKey, setExpandedKey] = useState<string | null>(null);
  const [expandedRowKey, setExpandedRowKey] = useState<ImportTaxVariantRowKey | null>(null);

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
      setExpandedKey(null);
      setExpandedRowKey(null);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const query = useImportTaxes(page, PAGE_SIZE, appliedQ, tag, calcType, viewAt);
  const variantsQuery = useImportTaxVariants(expandedRowKey);
  const deleteMutation = useDeleteImportTax();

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

  const onViewAtChange = (value: string) => {
    setViewAt(value);
    setPage(0);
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
      setExpandedRowKey({ shortcode, size, locationId, calcType, at: viewAt });
    }
  };

  const handleDelete = (id: number) => {
    if (confirm("Bạn có chắc chắn muốn xoá cấu hình thuế nhập khẩu này?")) {
      deleteMutation.mutate(id);
    }
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
            Quản lý Thuế nhập khẩu
          </h1>
          <p className="mt-1 text-sm text-zinc-500">
            Cấu hình thuế nhập khẩu US/WW/EU cho từng dòng sản phẩm phân giải từ file CSV.
          </p>
        </div>
        {isAdmin ? (
          <div className="flex shrink-0 gap-2">
            <Button
              variant="primary"
              leftIcon={<Upload className="h-4 w-4" />}
              onClick={() => setImportOpen(true)}
            >
              Nhập file thuế nhập khẩu
            </Button>
          </div>
        ) : null}
      </div>

      <ImportImportTaxDialog open={importOpen} onClose={() => setImportOpen(false)} />

      <ImportTaxTabs
        calcType={calcType}
        view={view}
        onSelectConfig={(type) => {
          setCalcType(type);
          setView("config");
          setPage(0);
          setExpandedKey(null);
          setExpandedRowKey(null);
        }}
        onSelectHistory={() => setView("history")}
        canViewHistory={isAdmin}
      />

      {view === "history" && isAdmin ? (
        <TaxImportHistorySection />
      ) : (
        <>
          <ImportTaxFilterBar
            search={search}
            onSearchChange={setSearch}
            tag={tag}
            onTagChange={onTagChange}
            tags={tags}
            date={viewAt}
            onDateChange={onViewAtChange}
          />

          {query.isLoading ? (
            <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
              Đang tải danh sách thuế nhập khẩu...
            </div>
          ) : query.isError ? (
            <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
              <span>Không tải được danh sách thuế nhập khẩu.</span>
              <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
                Thử lại
              </Button>
            </div>
          ) : !data || data.items.length === 0 ? (
            <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
              <p>
                {filtering
                  ? "Không tìm thấy kết quả khớp với bộ lọc."
                  : "Chưa có cấu hình thuế nhập khẩu nào."}
              </p>
            </div>
          ) : (
            <div className="flex flex-col gap-4">
              <ImportTaxCatalogTable
                groups={data.items}
                expandedKey={expandedKey}
                onToggle={onToggle}
                variants={variantsQuery.data}
                variantsLoading={variantsQuery.isFetching}
                onDelete={handleDelete}
                canDelete={isAdmin}
                deletingId={deleteMutation.isPending ? (deleteMutation.variables as number) : null}
                calcType={calcType}
              />

              <Pagination
                page={page}
                totalPages={totalPages}
                totalElements={data.totalElements}
                onPageChange={goPage}
                itemLabel="sản phẩm"
              />
            </div>
          )}
        </>
      )}
    </div>
  );
}
