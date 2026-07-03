"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useRef, useState } from "react";
import { CostRecordsTable } from "@/components/cost/CostRecordsTable";
import {
  useCostRecords,
  useSupplementWorkshopCosts,
} from "@/features/cost/hooks/use-cost-import";
import {
  COST_RECON_STATUSES,
  type CostReconStatus,
} from "@/features/cost/schemas/cost-import-schema";

const PAGE_SIZE = 50;

/** Nhãn tiếng Việt cho từng trạng thái ở dropdown lọc. */
const STATUS_LABELS: Record<CostReconStatus, string> = {
  MATCHED: "Khớp",
  MISMATCH: "Lệch",
  NO_INFO: "Không có thông tin",
};

export default function CostImportRecordsPage() {
  const params = useParams<{ jobId: string }>();
  const jobId = params.jobId;
  const [page, setPage] = useState(0);
  const [orderId, setOrderId] = useState("");
  const [status, setStatus] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const workshopInputRef = useRef<HTMLInputElement>(null);

  // Chuỗi rỗng = không lọc (api/hook bỏ qua giá trị falsy) → khỏi cần undefined.
  const records = useCostRecords(jobId, page, PAGE_SIZE, { orderId, status, from, to });
  const supplement = useSupplementWorkshopCosts(jobId);
  const data = records.data;
  const totalPages = data?.totalPages ?? 0;

  const handleOrderIdChange = (value: string) => {
    setOrderId(value);
    setPage(0);
  };

  const handleStatusChange = (value: string) => {
    setStatus(value);
    setPage(0);
  };

  const handleFromChange = (value: string) => {
    setFrom(value);
    setPage(0);
  };

  const handleToChange = (value: string) => {
    setTo(value);
    setPage(0);
  };

  const onWorkshopFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại cùng file
    if (file) {
      supplement.mutate(file);
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Đối soát giá vốn</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Số CMS từ report; số xưởng + chênh lệch từ file template (khớp theo PackageID).
            {data ? <> · {data.totalElements} dòng</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <input
            ref={workshopInputRef}
            type="file"
            accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            onChange={onWorkshopFile}
            className="hidden"
          />
          <button
            type="button"
            onClick={() => workshopInputRef.current?.click()}
            disabled={supplement.isPending}
            className="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-2 text-sm font-medium text-emerald-800 transition-colors hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {supplement.isPending ? "Đang import..." : "+ Import bổ sung (xưởng)"}
          </button>
          <Link
            href="/dashboard/cost/import-report"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
          >
            ← Quay lại
          </Link>
        </div>
      </div>

      {supplement.isSuccess ? (
        supplement.data.matched === 0 ? (
          <p className="text-sm text-amber-700">
            File xưởng không khớp PackageID nào ({supplement.data.unmatched}/{supplement.data.total}{" "}
            dòng không khớp). Kiểm tra lại đúng file/đúng job chưa.
          </p>
        ) : (
          <p className="text-sm text-emerald-700">
            Đã bổ sung dữ liệu xưởng: khớp {supplement.data.matched}/{supplement.data.total} dòng
            (không khớp {supplement.data.unmatched}).
          </p>
        )
      ) : null}
      {supplement.isSuccess && supplement.data.conflicts.length > 0 ? (
        <div className="rounded-md border border-amber-300 bg-amber-50 p-3 text-xs text-amber-800">
          <p className="font-semibold">
            ⚠ PackageID đã được đối soát với 1 invoice khác trước đó (
            {supplement.data.conflicts.length} dòng):
          </p>
          <ul className="mt-1 max-h-48 list-disc overflow-y-auto pl-5">
            {supplement.data.conflicts.map((line, i) => (
              <li key={i}>{line}</li>
            ))}
          </ul>
        </div>
      ) : null}
      {supplement.isError ? (
        <p className="text-sm text-red-600">Không import được file xưởng. Vui lòng thử lại.</p>
      ) : null}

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
        <Field label="Trạng thái">
          <select
            value={status}
            onChange={(e) => handleStatusChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          >
            <option value="">Tất cả</option>
            {COST_RECON_STATUSES.map((s) => (
              <option key={s} value={s}>
                {STATUS_LABELS[s]}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Payment date từ">
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => handleFromChange(e.target.value)}
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
        </Field>
        <Field label="Payment date đến">
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => handleToChange(e.target.value)}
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
          {orderId || status || from || to
            ? "Không có dòng nào khớp bộ lọc."
            : "Lần import này chưa có dữ liệu."}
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
