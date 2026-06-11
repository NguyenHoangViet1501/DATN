"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useMemo, useState } from "react";
import { SaleReportRecordsTable } from "@/components/revenue/SaleReportRecordsTable";
import {
  useReconciliationLineResults,
  useReconciliationResults,
} from "@/features/revenue/hooks/use-reconciliation";
import { useSaleReportOrders } from "@/features/revenue/hooks/use-sale-report-import";
import type { LineRecon, OrderRecon } from "@/features/revenue/schemas/reconciliation-schema";

const PAGE_SIZE = 20;

export default function ImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const [page, setPage] = useState(0);

  const query = useSaleReportOrders(jobId, page, PAGE_SIZE);
  // Đối soát order-level (chênh lệch + trạng thái) — ghép theo order_id.
  const reconQuery = useReconciliationResults(jobId, page, PAGE_SIZE);
  const reconByOrder = useMemo(() => {
    const map = new Map<string, OrderRecon>();
    for (const o of reconQuery.data?.items ?? []) {
      map.set(o.orderId, o);
    }
    return map;
  }, [reconQuery.data]);

  // Đối soát PER-LINE (base/ship/tổng tự tính từng dòng) — ghép theo order|package|seq|sku.
  const lineQuery = useReconciliationLineResults(jobId, page, PAGE_SIZE);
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
