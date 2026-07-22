"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { type ReactNode, useRef, useState } from "react";
import { CostRecordsTable } from "@/components/cost/CostRecordsTable";
import {
  useAppendCostReport,
  useCostRecords,
  useExportCostRecords,
  useSaveCostNote,
  useSupplementWorkshopCosts,
  useCostReportImportJob,
  useSetCostImportCompleted,
} from "@/features/cost/hooks/use-cost-import";
import {
  COST_RECON_STATUSES,
  type CostReconStatus,
} from "@/features/cost/schemas/cost-import-schema";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useToastStore } from "@/stores/toast-store";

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
  const [packageId, setPackageId] = useState("");
  const [status, setStatus] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const workshopInputRef = useRef<HTMLInputElement>(null);
  const reportInputRef = useRef<HTMLInputElement>(null);

  // Trạng thái hoàn thành của lần đối soát (để hiện badge + nút Hoàn thành/Đưa lại ở đầu trang).
  const jobQuery = useCostReportImportJob(jobId);
  const completed = jobQuery.data?.completed ?? false;
  const sourceFile = jobQuery.data?.sourceFile ?? "";
  const setCompleted = useSetCostImportCompleted();
  const showToast = useToastStore((s) => s.show);
  const [completeConfirmOpen, setCompleteConfirmOpen] = useState(false);
  const completeBusy = setCompleted.isPending;
  const confirmToggleCompleted = () => {
    const target = !completed; // true = hoàn thành, false = đưa lại
    setCompleted.mutate(
      { jobId, completed: target },
      {
        onSuccess: () => {
          setCompleteConfirmOpen(false);
          // Hook đã invalidate query job → badge trạng thái tự cập nhật.
          showToast(
            target ? "Đã hoàn thành đối soát." : "Đã đưa lại tab CHƯA HOÀN THÀNH.",
            "success",
          );
        },
      },
    );
  };

  // Chuỗi rỗng = không lọc (api/hook bỏ qua giá trị falsy) → khỏi cần undefined.
  const records = useCostRecords(jobId, page, PAGE_SIZE, { orderId, packageId, status, from, to });
  const supplement = useSupplementWorkshopCosts(jobId);
  const appendReport = useAppendCostReport(jobId);
  const exportMismatch = useExportCostRecords(jobId);
  const saveNote = useSaveCostNote(jobId);
  const data = records.data;
  const totalPages = data?.totalPages ?? 0;

  // Xuất báo cáo CSV: chọn trạng thái (tất cả / khớp / lệch) trong popup rồi xác nhận. Vẫn theo bộ
  // lọc order/package/ngày đang xem. exportStatus "" = tất cả.
  const [exportOpen, setExportOpen] = useState(false);
  const [exportStatus, setExportStatus] = useState("MISMATCH");
  const handleExport = () => {
    exportMismatch.mutate(
      { orderId, packageId, status: exportStatus, from, to },
      {
        onSuccess: (r) => {
          setExportOpen(false);
          if (!r.exported) {
            window.alert("Không có dữ liệu để xuất theo trạng thái đã chọn.");
          }
        },
        onError: () => window.alert("Không xuất được file CSV. Vui lòng thử lại."),
      },
    );
  };

  const handleOrderIdChange = (value: string) => {
    setOrderId(value);
    setPage(0);
  };

  const handlePackageIdChange = (value: string) => {
    setPackageId(value);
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

  const onAppendReportFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = ""; // cho phép chọn lại cùng file
    if (file) {
      appendReport.mutate(file, {
        onSuccess: (r) =>
          showToast(
            `Đã bổ sung report: ${r.rowsImported} dòng (bỏ qua ${r.rowsSkipped}).`,
            "success",
          ),
        onError: () => showToast("Bổ sung report thất bại (kiểm tra đúng file report).", "error"),
      });
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-xl font-bold text-brand-navy">Đối soát giá vốn</h1>
            <span
              className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                completed ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"
              }`}
            >
              {completed ? "● Đã hoàn thành" : "○ Chưa hoàn thành"}
            </span>
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Số CMS từ report; số xưởng + chênh lệch từ file template (khớp theo PackageID).
            {data ? <> · {data.totalElements} dòng</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          {completed ? (
            <button
              type="button"
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
              className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100 disabled:cursor-not-allowed disabled:opacity-40"
            >
              ↩ Đưa lại
            </button>
          ) : (
            <button
              type="button"
              onClick={() => setCompleteConfirmOpen(true)}
              disabled={completeBusy}
              className="rounded-md border border-emerald-300 bg-emerald-50 px-3 py-2 text-sm font-medium text-emerald-800 hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-40"
            >
              ✓ Hoàn thành
            </button>
          )}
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
          <input
            ref={reportInputRef}
            type="file"
            accept=".csv,text/csv,.xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            onChange={onAppendReportFile}
            className="hidden"
          />
          <button
            type="button"
            onClick={() => reportInputRef.current?.click()}
            disabled={appendReport.isPending}
            title="Bổ sung thêm file Sale report vào kỳ này: dòng chưa có thì thêm, đã có thì cập nhật số mới"
            className="rounded-md border border-sky-300 bg-sky-50 px-3 py-2 text-sm font-medium text-sky-800 transition-colors hover:bg-sky-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {appendReport.isPending ? "Đang bổ sung..." : "+ Import bổ sung (report)"}
          </button>
          <button
            type="button"
            onClick={() => setExportOpen(true)}
            disabled={exportMismatch.isPending}
            className="rounded-md border border-red-300 bg-red-50 px-3 py-2 text-sm font-medium text-red-700 transition-colors hover:bg-red-100 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {exportMismatch.isPending ? "Đang xuất..." : "Xuất báo cáo CSV"}
          </button>
          <Link
            href="/dashboard/cost/import-report"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
          >
            ← Quay lại
          </Link>
        </div>
      </div>

      <ConfirmDialog
        open={completeConfirmOpen}
        title={completed ? "Đưa lại CHƯA HOÀN THÀNH" : "Hoàn thành đối soát"}
        message={
          completed
            ? `Đưa lần đối soát "${sourceFile}" về tab CHƯA HOÀN THÀNH?`
            : `Đánh dấu lần đối soát "${sourceFile}" ĐÃ HOÀN THÀNH? Nó sẽ chuyển sang tab đã hoàn thành.`
        }
        confirmLabel={completed ? "Đưa lại" : "Hoàn thành"}
        loading={completeBusy}
        onConfirm={confirmToggleCompleted}
        onCancel={() => setCompleteConfirmOpen(false)}
      />

      {exportOpen ? (
        <div
          className="fixed inset-0 z-[60] flex items-center justify-center bg-black/40 p-4"
          role="dialog"
          aria-modal="true"
          onClick={() => {
            if (!exportMismatch.isPending) setExportOpen(false);
          }}
        >
          <div
            className="w-full max-w-md rounded-lg bg-white p-6 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h2 className="text-base font-bold text-brand-navy">Xuất báo cáo CSV</h2>
            <p className="mt-1 text-sm text-zinc-500">
              Chọn trạng thái package cần xuất (vẫn theo bộ lọc order/package/ngày đang xem).
            </p>
            <label className="mt-4 flex flex-col gap-1 text-sm font-medium text-zinc-700">
              Trạng thái
              <select
                value={exportStatus}
                onChange={(e) => setExportStatus(e.target.value)}
                className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
              >
                <option value="">Tất cả</option>
                <option value="MATCHED">Khớp</option>
                <option value="MISMATCH">Lệch</option>
              </select>
            </label>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setExportOpen(false)}
                disabled={exportMismatch.isPending}
                className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100 disabled:opacity-40"
              >
                Huỷ
              </button>
              <button
                type="button"
                onClick={handleExport}
                disabled={exportMismatch.isPending}
                className="rounded-md bg-brand px-3 py-1.5 text-sm font-medium text-white hover:bg-brand-dark disabled:opacity-50"
              >
                {exportMismatch.isPending ? "Đang xuất..." : "Xác nhận"}
              </button>
            </div>
          </div>
        </div>
      ) : null}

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
        <Field label="Tìm theo PACKAGE_ID">
          <input
            type="text"
            value={packageId}
            placeholder="Nhập package id..."
            onChange={(e) => handlePackageIdChange(e.target.value)}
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
          {orderId || packageId || status || from || to
            ? "Không có dòng nào khớp bộ lọc."
            : "Lần import này chưa có dữ liệu."}
        </p>
      ) : (
        <>
          <CostRecordsTable
            items={data.items}
            onSaveNote={(oid, pid, note) =>
              saveNote.mutate(
                { orderId: oid, packageId: pid, note },
                {
                  onSuccess: () => showToast("Đã lưu ghi chú.", "success"),
                  onError: () => showToast("Không lưu được ghi chú. Thử lại.", "error"),
                },
              )
            }
          />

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
