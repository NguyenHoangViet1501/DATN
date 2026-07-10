"use client";

import { type ReactNode, useState } from "react";
import { CostImportRow } from "@/components/cost/CostImportRow";
import { ImportCostReportDialog } from "@/components/cost/ImportCostReportDialog";
import { useCostImportHistory } from "@/features/cost/hooks/use-cost-import";

const PAGE_SIZE = 10;

export default function CostImportReportPage() {
  const [importOpen, setImportOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  // Tab: đối soát chưa hoàn thành (mặc định) / đã hoàn thành. Đổi tab reset về trang 0.
  const [tab, setTab] = useState<"pending" | "completed">("pending");

  const history = useCostImportHistory(page, PAGE_SIZE, from, to, tab === "completed");
  const data = history.data;
  const totalPages = data?.totalPages ?? 0;
  const filtering = from !== "" || to !== "";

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
    setPage(0);
  };
  const changeTab = (next: "pending" | "completed") => {
    setTab(next);
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Đối soát giá vốn · Import report</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Import file report (CSV) và xem lịch sử các lần import. Hệ thống chỉ lưu các cột giá
            vốn: <b>S_ORDER_ID, PACKAGE_ID, BURGER_SKU, SUP_SKU, SUP_COST, SUP_SHIPPING_FEE</b>. Bấm{" "}
            <b>Xem</b> để xem dữ liệu đã lưu.
          </p>
        </div>
        <button
          type="button"
          onClick={() => setImportOpen(true)}
          className="shrink-0 rounded-md bg-brand px-3 py-2 text-sm font-medium text-white hover:bg-brand/90"
        >
          + Import CSV report
        </button>
      </div>

      <ImportCostReportDialog open={importOpen} onClose={() => setImportOpen(false)} />

      <div className="flex gap-1 border-b border-zinc-200">
        <TabButton active={tab === "pending"} onClick={() => changeTab("pending")}>
          Đối soát chưa hoàn thành
        </TabButton>
        <TabButton active={tab === "completed"} onClick={() => changeTab("completed")}>
          Đối soát đã hoàn thành
        </TabButton>
      </div>

      <div className="flex flex-wrap items-end gap-3">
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
          <span>Không tải được lịch sử import.</span>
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
            : tab === "completed"
              ? "Chưa có đối soát nào được đánh dấu hoàn thành."
              : "Chưa có lần import nào."}
        </p>
      ) : (
        <>
          <div className="flex flex-col gap-2">
            {data.items.map((job) => (
              <CostImportRow key={job.jobId ?? job.createdAt} job={job} />
            ))}
          </div>

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} lần import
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

function TabButton({
  active,
  onClick,
  children,
}: {
  active: boolean;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`-mb-px border-b-2 px-4 py-2 text-sm font-semibold transition-colors ${
        active
          ? "border-brand text-brand-navy"
          : "border-transparent text-zinc-500 hover:text-zinc-700"
      }`}
    >
      {children}
    </button>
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
