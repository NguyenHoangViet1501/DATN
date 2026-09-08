"use client";

import { useEffect, useState } from "react";
import { Calendar, X } from "lucide-react";
import { SupplierImportHistoryRow } from "@/components/product/SupplierImportHistoryRow";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import { useSupplierImportHistory } from "@/features/supplier-price/hooks/use-supplier-price-import";

const PAGE_SIZE = 10;

/**
 * Lịch sử import bảng giá TRẢ SUP (nằm chung trang Lịch sử import với giá bán). Bộ lọc giữ ở state
 * cục bộ, giống hệt danh sách lịch sử giá bán — ô nhập ngày không được điều khiển bởi URL, nếu
 * không mỗi lần gõ dở phần năm sẽ bị ghi đè giá trị (nhập không xuôi được).
 */
export function SupplierImportHistoryPanel() {
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");

  // Debounce 300ms: gõ xong mới bắn request.
  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const history = useSupplierImportHistory(page, PAGE_SIZE, from, to, appliedQ);
  const data = history.data;
  const filtering = from !== "" || to !== "" || appliedQ !== "";

  const clearFilter = () => {
    setSearch("");
    setFrom("");
    setTo("");
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm theo tên file đã import..."
          ariaLabel="Tìm theo tên file đã import"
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
            onChange={(e) => {
              setFrom(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc từ ngày"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          />
          <span className="text-xs text-zinc-400">đến</span>
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => {
              setTo(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc đến ngày"
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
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
          Đang tải lịch sử import...
        </div>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử import giá trả sup.</span>
          <Button variant="outline" size="sm" onClick={() => void history.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {filtering
              ? "Không tìm thấy lượt import nào khớp bộ lọc."
              : "Chưa có lượt import bảng giá trả sup nào. Dùng nút “Import bảng giá” ở tab Danh sách sản phẩm, chọn loại giá “Giá trả sup”."}
          </p>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <div className="flex flex-col gap-2.5">
            {data.items.map((job) => (
              <SupplierImportHistoryRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>
          <Pagination
            page={page}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            onPageChange={setPage}
            itemLabel="lượt import"
          />
        </div>
      )}
    </div>
  );
}
