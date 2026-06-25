"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useState } from "react";
import { CostRecordsTable } from "@/components/cost/CostRecordsTable";
import { useCostRecords } from "@/features/cost/hooks/use-cost-import";

const PAGE_SIZE = 50;

export default function CostImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const [page, setPage] = useState(0);
  const [orderId, setOrderId] = useState("");

  const records = useCostRecords(jobId, page, PAGE_SIZE, orderId || undefined);
  const data = records.data;
  const totalPages = data?.totalPages ?? 0;

  const handleOrderIdChange = (value: string) => {
    setOrderId(value);
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Dữ liệu giá vốn đã lưu</h1>
          <p className="mt-1 text-sm text-zinc-500">
            6 cột: S_ORDER_ID, PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE.
            {data ? <> · {data.totalElements} dòng</> : null}
          </p>
        </div>
        <Link
          href="/dashboard/cost/import-report"
          className="shrink-0 rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
        >
          ← Quay lại
        </Link>
      </div>

      <div className="flex flex-wrap items-end gap-3">
        <Field label="Tìm theo S_ORDER_ID">
          <input
            type="text"
            value={orderId}
            placeholder="Nhập order id..."
            onChange={(e) => handleOrderIdChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
        </Field>
      </div>

      {records.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải dữ liệu...</p>
      ) : records.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được dữ liệu.</span>
          <button
            type="button"
            onClick={() => void records.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <p className="text-sm text-zinc-500">
          {orderId ? "Không có dòng nào khớp." : "Lần import này chưa có dữ liệu."}
        </p>
      ) : (
        <>
          <CostRecordsTable items={data.items} />

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} dòng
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

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="flex flex-col gap-1 text-xs font-medium text-zinc-500">
      {label}
      {children}
    </label>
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
