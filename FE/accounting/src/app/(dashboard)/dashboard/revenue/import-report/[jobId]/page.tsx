"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useMemo, useState } from "react";
import { SaleReportRecordsTable } from "@/components/revenue/SaleReportRecordsTable";
import {
  useExportReconciliationResults,
  useReconciliationLineResults,
  useReconciliationResults,
} from "@/features/revenue/hooks/use-reconciliation";
import {
  useSaleReportOrders,
  useSaleReportPartners,
} from "@/features/revenue/hooks/use-sale-report-import";
import type { LineRecon, OrderRecon } from "@/features/revenue/schemas/reconciliation-schema";

const PAGE_SIZE = 20;

export default function ImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const [page, setPage] = useState(0);
  // Lọc theo partner (rỗng = mọi partner). Đổi partner → về trang đầu để không lệch trang.
  const [partner, setPartner] = useState("");
  // Lọc theo trạng thái đối soát (rỗng = tất cả). Đổi filter → về trang đầu.
  const [status, setStatus] = useState("");

  const partnersQuery = useSaleReportPartners(jobId);

  const handlePartnerChange = (value: string) => {
    setPartner(value);
    setPage(0);
  };

  const handleStatusChange = (value: string) => {
    setStatus(value);
    setPage(0);
  };

  const exportMutation = useExportReconciliationResults(jobId);
  const handleExport = (mismatchOnly: boolean) => {
    exportMutation.mutate(partner ? { mismatchOnly, partner } : { mismatchOnly });
  };

  const query = useSaleReportOrders(jobId, page, PAGE_SIZE, partner, status);
  // Đối soát order-level (chênh lệch + trạng thái) — ghép theo order_id.
  const reconQuery = useReconciliationResults(jobId, page, PAGE_SIZE, partner, status);
  const reconByOrder = useMemo(() => {
    const map = new Map<string, OrderRecon>();
    for (const o of reconQuery.data?.items ?? []) {
      map.set(o.orderId, o);
    }
    return map;
  }, [reconQuery.data]);

  // Đối soát PER-LINE (base/ship/tổng tự tính từng dòng) — ghép theo order|package|seq|sku.
  const lineQuery = useReconciliationLineResults(jobId, page, PAGE_SIZE, partner, status);
  const reconByLine = useMemo(() => {
    const map = new Map<string, LineRecon>();
    for (const l of lineQuery.data ?? []) {
      map.set(`${l.orderId ?? ""}|${l.packageId ?? ""}|${l.shippingSeq ?? ""}|${l.sku ?? ""}`, l);
    }
    return map;
  }, [lineQuery.data]);

  const data = query.data;
  const totalPages = data?.totalPages ?? 0;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Dữ liệu Sale report đã import</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Mỗi dòng = 1 line-item (cuộn ngang để xem hết cột; cột định danh ghim bên trái). Dòng
            cùng 1 order tô nền xen kẽ.
            {data ? <> · {data.totalElements} order</> : null}
          </p>
        </div>
        <Link
          href="/dashboard/revenue/import-report"
          className="shrink-0 rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
        >
          ← Quay lại
        </Link>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <label htmlFor="partner-filter" className="text-sm font-medium text-zinc-700">
            Partner
          </label>
          <select
            id="partner-filter"
            value={partner}
            onChange={(e) => handlePartnerChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
          >
            <option value="">Tất cả partner</option>
            {(partnersQuery.data ?? []).map((p) => (
              <option key={p} value={p}>
                {p}
              </option>
            ))}
          </select>

          <label htmlFor="status-filter" className="ml-2 text-sm font-medium text-zinc-700">
            Đối soát
          </label>
          <select
            id="status-filter"
            value={status}
            onChange={(e) => handleStatusChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm text-zinc-700 focus:border-brand-navy focus:outline-none"
          >
            <option value="">Tất cả</option>
            <option value="MATCHED">Khớp</option>
            <option value="MISMATCH">Lệch</option>
            <option value="MISSING_PRICE">Thiếu giá</option>
          </select>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => handleExport(false)}
            disabled={exportMutation.isPending}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            Xuất toàn bộ đối soát
          </button>
          <button
            type="button"
            onClick={() => handleExport(true)}
            disabled={exportMutation.isPending}
            className="rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-sm font-medium text-amber-800 transition-colors hover:bg-amber-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            Xuất đơn chưa khớp
          </button>
        </div>
      </div>

      {exportMutation.isError ? (
        <p className="text-sm text-red-600">Không xuất được file CSV. Vui lòng thử lại.</p>
      ) : null}

      {query.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải dữ liệu...</p>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được dữ liệu import.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <p className="text-sm text-zinc-500">Không có dữ liệu cho lần import này.</p>
      ) : (
        <>
          <SaleReportRecordsTable
            orders={data.items}
            reconByLine={reconByLine}
            reconByOrder={reconByOrder}
          />

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} order
            </span>
            <div className="flex gap-2">
              <PageButton onClick={() => setPage(page - 1)} disabled={page <= 0}>
                ← Trước
              </PageButton>
              <PageButton onClick={() => setPage(page + 1)} disabled={page + 1 >= totalPages}>
                Sau →
              </PageButton>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

function PageButton({
  children,
  onClick,
  disabled,
}: {
  children: ReactNode;
  onClick: () => void;
  disabled: boolean;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 transition-colors hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-50"
    >
      {children}
    </button>
  );
}
