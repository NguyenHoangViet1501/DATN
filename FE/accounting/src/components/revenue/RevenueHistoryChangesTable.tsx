"use client";

import { useEffect, useState } from "react";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import { useRevenueHistoryChanges } from "@/features/revenue/hooks/use-revenue-history";

const PAGE_SIZE = 50;

/** Tên hiển thị của trường thay đổi (khớp HistoryChange.field ở BE). */
const FIELD_LABELS: Record<string, string> = {
  STATUS: "Trạng thái",
  TIER: "Tier",
  BASE: "Base",
  SHIP: "Ship",
  TAX: "Tax",
  SCAN: "Scan",
  DISCOUNT: "Discount",
  TOTAL: "Buyer paid (tự tính)",
  PAID: "Buyer paid (thực tế)",
  DIFF: "Chênh lệch",
  NOTE: "Ghi chú",
  LINES: "Chi tiết dòng",
};

const STATUS_LABELS: Record<string, string> = {
  MATCHED: "Khớp",
  MISMATCH: "Lệch",
  MISSING_PRICE: "Thiếu giá",
  NO_PAYMENT: "Chưa TT",
};

function display(field: string, value: string | null): string {
  if (value === null || value === "") {
    return "—";
  }
  if (field === "STATUS") {
    return STATUS_LABELS[value] ?? value;
  }
  if (field === "TIER") {
    return `Tier ${value}`;
  }
  return value;
}

/** Bảng thay đổi trước → sau của 1 đợt, tìm theo Order ID, 50 dòng / trang. */
export function RevenueHistoryChangesTable({ jobId, batchId }: { jobId: string; batchId: string }) {
  const [search, setSearch] = useState("");
  const [orderId, setOrderId] = useState("");
  const [page, setPage] = useState(0);

  // Chờ ngừng gõ rồi mới gọi API.
  useEffect(() => {
    const timer = setTimeout(() => {
      setOrderId(search);
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const query = useRevenueHistoryChanges({ jobId, batchId, orderId, page, size: PAGE_SIZE });
  const items = query.data?.items ?? [];

  return (
    <div className="flex flex-col gap-3 border-t border-zinc-100 p-4">
      <SearchBar
        value={search}
        onChange={setSearch}
        placeholder="Tìm Order ID..."
        ariaLabel="Tìm thay đổi theo Order ID"
        className="sm:w-72"
      />
      <div className="overflow-x-auto rounded-lg border border-zinc-200">
        <table className="w-full min-w-[560px] text-sm">
          <thead className="bg-zinc-50 text-left text-xs uppercase tracking-wide text-zinc-500">
            <tr>
              <th className="px-3 py-2 font-semibold">Order ID</th>
              <th className="px-3 py-2 font-semibold">Mục</th>
              <th className="px-3 py-2 text-right font-semibold">Trước</th>
              <th className="px-3 py-2 text-right font-semibold">Sau</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-zinc-100">
            {query.isPending ? (
              <StateRow>Đang tải thay đổi...</StateRow>
            ) : query.isError ? (
              <StateRow>Không tải được danh sách thay đổi.</StateRow>
            ) : items.length === 0 ? (
              <StateRow>
                {orderId ? `Không có thay đổi của đơn khớp "${orderId}"` : "Không có thay đổi"}
              </StateRow>
            ) : (
              items.map((c, i) => (
                <tr key={`${c.orderId}-${c.field}-${i}`} className="hover:bg-zinc-50/70">
                  <td className="px-3 py-2 font-mono text-xs text-brand-navy">{c.orderId}</td>
                  <td className="px-3 py-2 text-zinc-600">{FIELD_LABELS[c.field] ?? c.field}</td>
                  <td className="px-3 py-2 text-right text-zinc-500 line-through decoration-zinc-300">
                    {display(c.field, c.before)}
                  </td>
                  <td className="px-3 py-2 text-right font-semibold text-zinc-900">
                    {display(c.field, c.after)}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      {query.data ? (
        <Pagination
          page={page}
          totalPages={query.data.totalPages}
          totalElements={query.data.totalElements}
          itemLabel="thay đổi"
          onPageChange={setPage}
          disabled={query.isFetching}
        />
      ) : null}
    </div>
  );
}

function StateRow({ children }: { children: React.ReactNode }) {
  return (
    <tr>
      <td colSpan={4} className="px-3 py-8 text-center text-zinc-500">
        {children}
      </td>
    </tr>
  );
}
