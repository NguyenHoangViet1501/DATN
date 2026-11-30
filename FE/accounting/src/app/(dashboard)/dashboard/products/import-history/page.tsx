"use client";

import { useEffect, useState } from "react";
import { Calendar, History, X } from "lucide-react";
import { AdminOnly } from "@/components/auth/AdminOnly";
import { ImportHistoryRow } from "@/components/product/ImportHistoryRow";
import { SupplierImportHistoryPanel } from "@/components/product/SupplierImportHistoryPanel";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import { useImportHistory } from "@/features/product/hooks/use-price-import";

const PAGE_SIZE = 10;

/** Ba nguồn lịch sử — mỗi loại một bảng job riêng ở BE. */
const KINDS = [
  { key: "sale", label: "Giá bán / khuyến mãi" },
  { key: "supplier", label: "Giá trả sup" },
] as const;
type HistoryKind = (typeof KINDS)[number]["key"];

export default function ImportHistoryPage() {
  return (
    <AdminOnly>
      <ImportHistoryPageContent />
    </AdminOnly>
  );
}

function ImportHistoryPageContent() {
  const [kind, setKind] = useState<HistoryKind>("sale");
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  // Tìm theo tên file đã import; debounce 300ms để không bắn request mỗi lần gõ.
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");

  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const history = useImportHistory(page, PAGE_SIZE, from, to, appliedQ);
  const data = history.data;
  const totalPages = data?.totalPages ?? 0;
  const filtering = from !== "" || to !== "" || appliedQ !== "";

  const onFrom = (value: string) => {
    setFrom(value);
    setPage(0);
  };
  const onTo = (value: string) => {
    setTo(value);
    setPage(0);
  };
  const clearFilter = () => {
    setFrom("");
    setTo("");
    setSearch("");
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1">
        <div className="flex items-center gap-2">
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">
            Lịch sử nhập bảng giá
          </h1>
          {data ? (
            <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700 border border-slate-200">
              <History className="h-3 w-3" />
              {data.totalElements} lượt nhập
            </span>
          ) : null}
        </div>
        <p className="text-sm text-zinc-500">
          Nhật ký lưu vết mỗi lần nhập bảng giá xưởng/khuyến mãi và bảng giá trả sup. Bấm từng dòng
          để xem chi tiết sản phẩm tạo mới và dòng bị bỏ qua.
        </p>
      </div>

      <div className="inline-flex w-fit items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
        {KINDS.map((k) => (
          <button
            key={k.key}
            type="button"
            onClick={() => setKind(k.key)}
            className={
              "rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
              (kind === k.key
                ? "bg-white text-brand shadow-xs"
                : "text-zinc-600 hover:text-zinc-900")
            }
          >
            {k.label}
          </button>
        ))}
      </div>

      {kind === "supplier" ? (
        <SupplierImportHistoryPanel />
      ) : (
        <>
          <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
            <SearchBar
              value={search}
              onChange={setSearch}
              placeholder="Tìm theo tên file đã nhập..."
              ariaLabel="Tìm theo tên file đã nhập"
              className="w-full sm:w-72"
            />

            <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
              <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
              <span>Khoảng thời gian:</span>
            </div>

            <div className="flex items-center gap-2">
              <input
                type="date"
                value={from}
                max={to || undefined}
                onChange={(e) => onFrom(e.target.value)}
                aria-label="Lọc từ ngày"
                className="h-9 rounded-lg border border-zinc-200 bg-white px-3 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
              />
              <span className="text-xs text-zinc-400">đến</span>
              <input
                type="date"
                value={to}
                min={from || undefined}
                onChange={(e) => onTo(e.target.value)}
                aria-label="Lọc đến ngày"
                className="h-9 rounded-lg border border-zinc-200 bg-white px-3 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
              />
            </div>

            {filtering ? (
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<X className="h-3.5 w-3.5" />}
                onClick={clearFilter}
              >
                Xóa lọc
              </Button>
            ) : null}
          </div>

          {history.isLoading ? (
            <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
              Đang tải lịch sử nhập giá...
            </div>
          ) : history.isError ? (
            <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
              <span>Không tải được lịch sử nhập giá.</span>
              <Button variant="outline" size="sm" onClick={() => void history.refetch()}>
                Thử lại
              </Button>
            </div>
          ) : !data || data.items.length === 0 ? (
            <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
              <p>
                {filtering
                  ? "Không tìm thấy bản ghi nào trong khoảng ngày đã chọn."
                  : "Chưa có lượt nhập bảng giá nào."}
              </p>
            </div>
          ) : (
            <div className="flex flex-col gap-4">
              <div className="flex flex-col gap-2.5">
                {data.items.map((job) => (
                  <ImportHistoryRow key={job.jobId ?? job.createdAt} job={job} />
                ))}
              </div>

              <Pagination
                page={page}
                totalPages={totalPages}
                totalElements={data.totalElements}
                onPageChange={setPage}
                itemLabel="lượt nhập"
              />
            </div>
          )}
        </>
      )}
    </div>
  );
}
