"use client";

import { type ReactNode, useMemo, useState } from "react";
import {
  AlertCircle,
  Building2,
  ChevronRight,
  Clock,
  FileSpreadsheet,
  RefreshCw,
  RotateCcw,
  TableProperties,
  Undo2,
} from "lucide-react";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Pagination } from "@/components/ui/Pagination";
import {
  useRevokeSupplierCostSupplement,
  useSupplierCostSupplementDetails,
  useSupplierCostSupplements,
} from "@/features/supplier-cost/hooks/use-supplier-cost";
import type {
  SupplierSupplementBatch,
  SupplierSupplementDetail,
  SupplierSupplementKind,
} from "@/features/supplier-cost/schemas/supplier-cost-schema";

const DETAIL_PAGE_SIZE = 50;

const DATE_FMT = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

function formatDateTime(iso: string | null): string {
  if (!iso) {
    return "—";
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "—" : DATE_FMT.format(d);
}

function fmtNum(n: number | null): string {
  if (n == null) {
    return "—";
  }
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function fmtText(s: string | null): string {
  return s == null || s === "" ? "—" : s;
}

const KIND_BADGE: Record<SupplierSupplementKind, { label: string; cls: string; icon: ReactNode }> =
  {
    REPORT: {
      label: "Sale report",
      cls: "bg-sky-50 text-sky-700 border-sky-200/70",
      icon: <FileSpreadsheet className="h-3 w-3" />,
    },
    WORKSHOP: {
      label: "File xưởng",
      cls: "bg-emerald-50 text-emerald-700 border-emerald-200/70",
      icon: <Building2 className="h-3 w-3" />,
    },
    PRICE_WINDOW: {
      label: "Đối soát lại theo bảng giá",
      cls: "bg-violet-50 text-violet-700 border-violet-200/70",
      icon: <RefreshCw className="h-3 w-3" />,
    },
  };

const STATUS_BADGE: Record<string, { label: string; cls: string }> = {
  MATCHED: { label: "Khớp", cls: "border-emerald-200 bg-emerald-50 text-emerald-700" },
  MISMATCH: { label: "Lệch", cls: "border-red-200 bg-red-50 text-red-700 font-semibold" },
  NO_INFO: { label: "Chưa có TT", cls: "border-zinc-200 bg-zinc-100 text-zinc-600" },
  MISSING_PRICE: { label: "Thiếu giá", cls: "border-amber-200 bg-amber-50 text-amber-800" },
};

/**
 * Tab "Lịch sử" của đối soát giá vốn TỰ TÍNH: giao diện thẻ card hiện đại đồng bộ.
 * Mỗi thao tác là 1 thẻ (tên file / đợt giá · ngày giờ · số dòng), bấm mở ra bảng chi tiết đẹp mắt.
 */
export function SupplierCostSupplementHistoryTab({ jobId }: { jobId: string }) {
  const query = useSupplierCostSupplements(jobId);

  if (query.isLoading) {
    return (
      <div className="flex h-36 flex-col items-center justify-center gap-2 rounded-2xl border border-dashed border-zinc-200 bg-white text-sm text-zinc-500 shadow-2xs">
        <div className="h-5 w-5 animate-spin rounded-full border-2 border-brand border-t-transparent" />
        <span>Đang tải lịch sử thao tác...</span>
      </div>
    );
  }
  if (query.isError) {
    return (
      <div className="flex flex-col items-start gap-3 rounded-2xl border border-red-200 bg-red-50/70 p-4 text-sm text-red-700 shadow-2xs">
        <span>Không tải được lịch sử thao tác đối soát.</span>
        <Button
          variant="outline"
          size="sm"
          leftIcon={<RotateCcw className="h-3.5 w-3.5" />}
          onClick={() => void query.refetch()}
        >
          Thử lại
        </Button>
      </div>
    );
  }
  const batches = query.data ?? [];
  if (batches.length === 0) {
    return (
      <div className="flex h-36 flex-col items-center justify-center gap-1.5 rounded-2xl border border-dashed border-zinc-200 bg-white p-6 text-center text-sm text-zinc-500 shadow-2xs">
        <p className="font-semibold text-zinc-700">
          Chưa có thao tác bổ sung nào trong lần đối soát này
        </p>
        <p className="text-xs text-zinc-400">
          Lần nạp đầu tiên không nằm ở đây — kể cả file xưởng nạp kèm lúc nhập.
        </p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-2.5">
      {batches.map((batch) => (
        <SupplementBatchRow key={batch.batchId} jobId={jobId} batch={batch} />
      ))}
    </div>
  );
}

/** 1 lần bổ sung: thẻ tóm tắt hiện đại + dropdown bảng chi tiết (lazy — chỉ fetch khi mở). */
function SupplementBatchRow({ jobId, batch }: { jobId: string; batch: SupplierSupplementBatch }) {
  const [open, setOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const details = useSupplierCostSupplementDetails(
    jobId,
    open ? batch.batchId : null,
    page,
    DETAIL_PAGE_SIZE,
  );
  const revoke = useRevokeSupplierCostSupplement(jobId);
  const kind = KIND_BADGE[batch.kind];
  const revoked = batch.revokedAt !== null;
  const isReport = batch.kind === "REPORT";
  const isPriceWindow = batch.kind === "PRICE_WINDOW";

  const onConfirmRevoke = () => {
    revoke.mutate(batch.batchId, { onSettled: () => setConfirmOpen(false) });
  };

  return (
    <div
      className={`group rounded-xl border border-zinc-200/80 bg-white shadow-2xs hover:border-zinc-300 hover:shadow-xs transition-all duration-150 ${
        revoked ? "opacity-75 bg-zinc-50/50" : ""
      }`}
    >
      <div className="flex w-full items-start sm:items-center gap-3.5 p-3.5 sm:p-4">
        {/* Nút mở rộng */}
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-start gap-3 text-left focus:outline-none cursor-pointer"
        >
          {/* Icon thao tác tương ứng theo kind kèm mũi tên xoay */}
          <div
            className={`relative mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border transition-colors ${
              isReport
                ? "border-sky-200/60 bg-sky-50/70 text-sky-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand"
                : isPriceWindow
                  ? "border-violet-200/60 bg-violet-50/70 text-violet-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand"
                  : "border-emerald-200/60 bg-emerald-50/70 text-emerald-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand"
            }`}
          >
            {isReport ? (
              <FileSpreadsheet className="h-4 w-4" />
            ) : isPriceWindow ? (
              <RefreshCw className="h-4 w-4" />
            ) : (
              <Building2 className="h-4 w-4" />
            )}
            <span className="absolute -bottom-1 -right-1 flex h-4 w-4 items-center justify-center rounded-full border border-zinc-200 bg-white shadow-2xs">
              <ChevronRight
                className={`h-2.5 w-2.5 text-zinc-400 transition-transform duration-200 ${
                  open ? "rotate-90 text-brand" : ""
                }`}
              />
            </span>
          </div>

          <div className="min-w-0 flex-1">
            {/* Dòng 1: Tên nguồn/file + Huy hiệu loại thao tác + Đã thu hồi */}
            <div className="flex flex-wrap items-center gap-2">
              <span className="truncate text-sm font-semibold text-brand-navy group-hover:text-brand transition-colors">
                {fmtText(batch.sourceFile)}
              </span>

              {/* Huy hiệu loại thao tác */}
              <span
                className={`inline-flex items-center gap-1 rounded-md border px-2 py-0.5 text-[11px] font-semibold ${kind.cls}`}
              >
                {kind.icon}
                {kind.label}
              </span>

              {/* Huy hiệu đã thu hồi */}
              {revoked ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-zinc-200 bg-zinc-100 px-2 py-0.5 text-[11px] font-medium text-zinc-600">
                  <RotateCcw className="h-3 w-3 text-zinc-400" />
                  Đã thu hồi
                </span>
              ) : null}
            </div>

            {/* Dòng 2: Thời gian & Chỉ số dòng thay đổi */}
            <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-zinc-500">
              <span className="inline-flex items-center gap-1 font-medium text-zinc-600">
                <Clock className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                {formatDateTime(batch.createdAt)}
              </span>
              <span className="text-zinc-300">·</span>
              {isReport ? (
                <span>
                  <strong className="font-semibold text-emerald-700">
                    +{batch.rowsAdded.toLocaleString()}
                  </strong>{" "}
                  dòng thêm mới
                </span>
              ) : isPriceWindow ? (
                <span>
                  <strong className="font-semibold text-violet-700">
                    {batch.rowsUpdated.toLocaleString()}
                  </strong>{" "}
                  dòng đổi số tự tính
                </span>
              ) : (
                <>
                  <span>
                    <strong className="font-semibold text-blue-700">
                      {batch.rowsUpdated.toLocaleString()}
                    </strong>{" "}
                    package đổi số
                  </span>
                  <span className="text-zinc-300">·</span>
                  <span>
                    <strong className="font-semibold text-emerald-700">
                      +{batch.rowsAdded.toLocaleString()}
                    </strong>{" "}
                    package mới có số xưởng
                  </span>
                </>
              )}
              {revoked ? (
                <>
                  <span className="text-zinc-300">·</span>
                  <span className="text-zinc-400">
                    Thu hồi lúc {formatDateTime(batch.revokedAt)}
                  </span>
                </>
              ) : null}
            </div>
          </div>
        </button>

        {/* Nút thu hồi */}
        {batch.canRevoke ? (
          <button
            type="button"
            onClick={() => setConfirmOpen(true)}
            disabled={revoke.isPending}
            title="Trả số về như trước lần bổ sung này rồi đối soát lại"
            className="shrink-0 inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-1.5 text-xs font-semibold text-red-600 shadow-2xs hover:bg-red-50 hover:border-red-300 hover:text-red-700 transition-all cursor-pointer disabled:opacity-40"
          >
            <Undo2 className="h-3.5 w-3.5 shrink-0" />
            <span>{revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}</span>
          </button>
        ) : null}
      </div>

      {/* Thông báo lỗi thu hồi */}
      {revoke.isError ? (
        <div className="border-t border-red-100 bg-red-50 px-4 py-2 text-xs text-red-700">
          Không thu hồi được. Chỉ thu hồi được lần bổ sung mới nhất — hãy thu hồi các lần sau nó
          trước.
        </div>
      ) : null}

      <ConfirmDialog
        open={confirmOpen}
        danger
        title="Thu hồi lần bổ sung này?"
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={onConfirmRevoke}
        onCancel={() => setConfirmOpen(false)}
        message={
          <>
            <p>
              File <strong className="text-brand-navy">{fmtText(batch.sourceFile)}</strong> (
              {kind.label.toLowerCase()}) nạp lúc {formatDateTime(batch.createdAt)}.
            </p>
            <ul className="mt-2 list-disc space-y-1 pl-5">
              {isReport ? (
                <li>
                  {batch.rowsAdded} dòng do lần này thêm sẽ bị{" "}
                  <strong className="text-red-600">xoá khỏi bảng đối soát</strong>.
                </li>
              ) : (
                <li>
                  {batch.rowsUpdated + batch.rowsAdded} package sẽ được trả về số xưởng TRƯỚC lần bổ
                  sung này.
                </li>
              )}
              <li>Chênh lệch và trạng thái của cả lần đối soát được tính lại.</li>
            </ul>
            {isReport ? (
              <div className="mt-3 rounded-lg border border-red-200 bg-red-50 p-2.5 text-xs text-red-800">
                <p className="font-semibold text-red-900">⚠️ Cảnh báo thu hồi Sale report:</p>
                <p className="mt-0.5 leading-relaxed">
                  Các dòng thêm trong lần này sẽ bị xoá. Nếu package liên quan đã được ghép số xưởng
                  hoặc có ghi chú, phần đi kèm với những dòng đó cũng mất theo.
                </p>
              </div>
            ) : null}
          </>
        }
      />

      {/* Chi tiết bảng dropdown khi mở */}
      {open ? (
        <div className="border-t border-zinc-100 bg-slate-50/50 p-4 rounded-b-xl text-xs">
          {details.isLoading ? (
            <div className="flex items-center gap-2 py-3 text-xs text-zinc-500">
              <div className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-brand border-t-transparent" />
              <span>Đang tải chi tiết thay đổi...</span>
            </div>
          ) : details.isError ? (
            <div className="flex items-center justify-between rounded-lg border border-red-200 bg-red-50/70 p-2.5 text-xs text-red-700">
              <div className="flex items-center gap-2">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>Không tải được chi tiết thay đổi.</span>
              </div>
              <button
                type="button"
                onClick={() => void details.refetch()}
                className="rounded-md border border-red-300 bg-white px-2.5 py-1 text-xs font-medium text-red-700 hover:bg-red-50 transition-colors cursor-pointer"
              >
                Thử lại
              </button>
            </div>
          ) : (
            <div className="flex flex-col gap-3">
              <div className="flex items-center justify-between text-xs text-zinc-500">
                <div className="flex items-center gap-1.5">
                  <TableProperties className="h-3.5 w-3.5 text-zinc-400" />
                  <span>
                    Chi tiết các dòng bị ảnh hưởng · Tổng số:{" "}
                    <b>{details.data?.totalElements ?? 0}</b> dòng
                  </span>
                </div>
              </div>

              <SupplementDetailTable kind={batch.kind} items={details.data?.items ?? []} />

              <Pagination
                page={page}
                totalPages={details.data?.totalPages ?? 1}
                totalElements={details.data?.totalElements}
                onPageChange={(p) => setPage(p)}
                itemLabel="dòng"
              />
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
}

const TH =
  "border-b border-zinc-200 bg-slate-100 px-3 py-2 text-left font-bold text-zinc-700 whitespace-nowrap";
const TD = "border-b border-zinc-100 px-3 py-2 align-middle whitespace-nowrap text-zinc-800";
const TD_NUM = TD + " text-right font-mono";

/** Nền so le THEO PACKAGE (đồng bộ với chi tiết đối soát). */
function packageBg(colorIdx: number): string {
  return colorIdx % 2 === 0 ? "bg-white" : "bg-sky-50";
}

/**
 * Bảng chi tiết, 3 dạng:
 * - WORKSHOP — gộp theo PACKAGE, có đủ 5 cặp số cũ/mới (số XƯỞNG).
 * - REPORT — danh sách dòng MỚI thêm (có SKU), không cột số nào: tiền dòng mới do hệ thống tự tính.
 * - PRICE_WINDOW — theo TỪNG DÒNG như REPORT, kèm 5 cặp số cũ/mới là số TỰ TÍNH.
 */
function SupplementDetailTable({
  kind,
  items,
}: {
  kind: SupplierSupplementKind;
  items: readonly SupplierSupplementDetail[];
}) {
  // Nền so le theo packageId (dòng cùng package tô chung 1 màu). Hook phải nằm TRƯỚC mọi
  // return sớm, nếu không thứ tự hook đổi giữa các lần render (bảng rỗng ↔ có dòng).
  const pkgMeta = useMemo(() => {
    const out: { colorIdx: number }[] = [];
    let colorIdx = -1;
    let prevKey: string | null = null;
    for (const [i, r] of items.entries()) {
      const key =
        (r.packageId && r.packageId.trim()) || (r.orderId && r.orderId.trim()) || `row-${i}`;
      const first = key !== prevKey;
      if (first) {
        colorIdx += 1;
      }
      out.push({ colorIdx });
      prevKey = key;
    }
    return out;
  }, [items]);

  if (items.length === 0) {
    return <p className="py-2 text-xs text-zinc-500">Lần bổ sung này không đổi số dòng nào.</p>;
  }
  const isReport = kind === "REPORT";
  const isPriceWindow = kind === "PRICE_WINDOW";
  const byLine = isReport || isPriceWindow;
  const showPairs = !isReport;

  return (
    <div className="overflow-x-auto rounded-xl border border-zinc-200/80 bg-white shadow-2xs">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead>
          <tr>
            {byLine ? <th className={TH}>Order ID</th> : null}
            <th className={TH}>Package ID</th>
            {byLine ? <th className={TH}>BURGER_SKU</th> : null}
            {byLine ? <th className={TH}>SUP_SKU</th> : null}
            <th className={TH}>Thay đổi</th>
            {showPairs ? (
              <>
                <PairHead label="Base" />
                <PairHead label="Ship" />
                <PairHead label="Label" />
                <PairHead label="Tax" />
                <PairHead label="Tổng" />
              </>
            ) : null}
            <th className={TH}>Trạng thái sau cập nhật</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-zinc-100">
          {items.map((d, i) => {
            const meta = pkgMeta[i] ?? { colorIdx: 0 };
            const bg = packageBg(meta.colorIdx);
            const statusInfo = STATUS_BADGE[d.reconStatusAfter ?? ""] ?? {
              label: d.reconStatusAfter || "—",
              cls: "border-zinc-200 bg-zinc-100 text-zinc-600",
            };

            return (
              <tr
                key={`${d.orderId}|${d.packageId}|${d.burgerSku}|${d.supSku}|${i}`}
                className={`${bg} hover:bg-amber-50/60 transition-colors`}
              >
                {byLine ? (
                  <td className={TD + " font-mono text-[11px]"}>{fmtText(d.orderId)}</td>
                ) : null}
                <td className={TD}>
                  <code
                    className={`rounded px-1.5 py-0.5 font-mono text-[11px] font-semibold transition-colors ${
                      meta.colorIdx % 2 === 0
                        ? "bg-zinc-100 text-zinc-800 border border-zinc-200/60"
                        : "bg-sky-100/90 text-sky-900 border border-sky-200"
                    }`}
                  >
                    {fmtText(d.packageId)}
                  </code>
                </td>
                {byLine ? (
                  <td className={TD + " font-mono text-[11px] text-zinc-600"}>
                    {fmtText(d.burgerSku)}
                  </td>
                ) : null}
                {byLine ? (
                  <td className={TD + " font-mono text-[11px] text-zinc-600"}>
                    {fmtText(d.supSku)}
                  </td>
                ) : null}
                <td className={TD}>
                  {d.changeType === "ADDED" ? (
                    <span className="inline-flex items-center gap-1 rounded-md border border-emerald-200 bg-emerald-50 px-1.5 py-0.5 text-[11px] font-medium text-emerald-700">
                      <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
                      {isReport ? "Thêm mới" : "Mới có số xưởng"}
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-1 rounded-md border border-amber-200 bg-amber-50 px-1.5 py-0.5 text-[11px] font-medium text-amber-700">
                      <span className="h-1.5 w-1.5 rounded-full bg-amber-500" />
                      Đổi số
                    </span>
                  )}
                </td>
                {showPairs ? (
                  <>
                    <PairCell oldValue={fmtNum(d.oldBase)} newValue={fmtNum(d.newBase)} />
                    <PairCell oldValue={fmtNum(d.oldShip)} newValue={fmtNum(d.newShip)} />
                    <PairCell oldValue={fmtNum(d.oldLabel)} newValue={fmtNum(d.newLabel)} />
                    <PairCell oldValue={fmtNum(d.oldTax)} newValue={fmtNum(d.newTax)} />
                    <PairCell oldValue={fmtNum(d.oldTotal)} newValue={fmtNum(d.newTotal)} />
                  </>
                ) : null}
                <td className={TD}>
                  <span
                    className={`inline-flex items-center rounded-md border px-1.5 py-0.5 text-[11px] ${statusInfo.cls}`}
                  >
                    {statusInfo.label}
                  </span>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

/** 2 cột đầu bảng cho 1 trường số: số cũ và số mới. */
function PairHead({ label }: { label: string }) {
  return (
    <>
      <th className={TH + " text-right text-zinc-500"}>{label} cũ</th>
      <th className={TH + " text-right"}>{label} mới</th>
    </>
  );
}

function PairCell({ oldValue, newValue }: { oldValue: string; newValue: string }) {
  const changed = oldValue !== newValue;
  return (
    <>
      <td className={TD_NUM + " text-zinc-400" + (changed ? " line-through" : "")}>{oldValue}</td>
      <td className={TD_NUM + (changed ? " font-semibold text-brand-navy" : " text-zinc-500")}>
        {newValue}
      </td>
    </>
  );
}
