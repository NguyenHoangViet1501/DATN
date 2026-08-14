"use client";

import { type ReactNode, useEffect, useState } from "react";
import { TaxImportHistoryRow } from "@/components/tax/TaxImportHistoryRow";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import { useImportTaxHistory } from "@/features/tax/hooks/use-tax-rates";

const PAGE_SIZE = 10;

/** Tab "Lịch sử import" thuế: lọc khoảng ngày + danh sách job (expand xem cảnh báo) + thu hồi. */
export function TaxImportHistorySection() {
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

  const history = useImportTaxHistory(page, PAGE_SIZE, from, to, appliedQ);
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
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end gap-3">
        <Field label="Tìm file đã import">
          <SearchBar
            value={search}
            onChange={setSearch}
            placeholder="Tìm theo tên file đã import..."
            ariaLabel="Tìm theo tên file đã import"
            className="w-full sm:w-72"
          />
        </Field>
        <Field label="Từ ngày">
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => onFrom(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
        </Field>
        <Field label="Đến ngày">
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => onTo(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
        </Field>
        {filtering ? (
          <button
            type="button"
            onClick={clearFilter}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Xoá lọc
          </button>
        ) : null}
      </div>

      {history.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải lịch sử...</p>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử import thuế.</span>
          <button
            type="button"
            onClick={() => void history.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <p className="text-sm text-zinc-500">
          {filtering
            ? "Không có bản ghi nào trong khoảng ngày đã chọn."
            : "Chưa có lần import thuế nào."}
        </p>
      ) : (
        <>
          <div className="flex flex-col gap-2">
            {data.items.map((job) => (
              <TaxImportHistoryRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>

          <Pagination
            page={page}
            totalPages={totalPages}
            totalElements={data.totalElements}
            onPageChange={setPage}
            itemLabel="lần import"
          />
        </>
      )}
    </div>
  );
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="flex flex-col gap-1 text-xs font-medium text-zinc-500">
      {label}
      {children}
    </label>
  );
}
