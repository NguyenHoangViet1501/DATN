"use client";

import { useState } from "react";
import { RotateCcw, Undo2 } from "lucide-react";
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

const KIND_BADGE: Record<SupplierSupplementKind, { label: string; cls: string }> = {
  REPORT: { label: "Sale report", cls: "bg-sky-50 text-sky-700 border-sky-200" },
  WORKSHOP: { label: "File xưởng", cls: "bg-emerald-50 text-emerald-700 border-emerald-200" },
  PRICE_WINDOW: {
    label: "Đối soát lại theo bảng giá",
    cls: "bg-violet-50 text-violet-700 border-violet-200",
  },
};

const STATUS_LABEL: Record<string, string> = {
  MATCHED: "Khớp",
  MISMATCH: "Lệch",
  NO_INFO: "Chưa có TT",
  MISSING_PRICE: "Thiếu giá",
};

/**
 * Tab "Lịch sử" của đối soát giá vốn TỰ TÍNH: mỗi thao tác là 1 thanh (tên file / đợt giá · ngày
 * giờ · số dòng), bấm mở ra bảng chi tiết. Có nút thu hồi cho lần NẠP FILE mới nhất.
 *
 * <p>Khác luồng Import report ở một điểm nghiệp vụ: bổ sung Sale report ở đây chỉ THÊM dòng, tiền
 * vẫn do hệ thống tự tính từ bảng giá — nên batch REPORT không có cặp số cũ/mới, thu hồi = xoá đúng
 * những dòng đó.
 *
 * <p>Lượt "đối soát lại theo bảng giá" (PRICE_WINDOW) chỉ để XEM lại đã đổi số dòng nào: cặp số
 * cũ/mới là số TỰ TÍNH, và BE không cho thu hồi (chọn lại đúng đợt giá cũ là về như trước).
 */
export function SupplierCostSupplementHistoryTab({ jobId }: { jobId: string }) {
  const query = useSupplierCostSupplements(jobId);

  if (query.isLoading) {
    return (
      <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
        Đang tải lịch sử...
      </div>
    );
  }
  if (query.isError) {
    return (
      <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        <span>Không tải được lịch sử.</span>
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
      <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
        <p>Lần đối soát này chưa có thao tác nào được ghi lịch sử.</p>
        <p className="text-xs">
          Lần nạp đầu tiên không nằm ở đây — kể cả file xưởng nạp kèm lúc import.
        </p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-2">
      {batches.map((batch) => (
        <SupplementBatchRow key={batch.batchId} jobId={jobId} batch={batch} />
      ))}
    </div>
  );
}

/** 1 lần bổ sung: thanh tóm tắt + dropdown chi tiết (lazy — chỉ fetch khi mở). */
function SupplementBatchRow({
  jobId,
  batch,
}: {
  jobId: string;
  batch: SupplierSupplementBatch;
}) {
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
    <div className={"rounded-xl border border-zinc-200 bg-white " + (revoked ? "opacity-70" : "")}>
      <div className="flex items-center gap-3 px-4 py-3">
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-center gap-3 text-left"
        >
          <span className="text-zinc-400">{open ? "▾" : "▸"}</span>
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className="truncate font-medium text-brand-navy">
                {fmtText(batch.sourceFile)}
              </span>
              <span
                className={"shrink-0 rounded border px-2 py-0.5 text-xs font-medium " + kind.cls}
              >
                {kind.label}
              </span>
              {revoked ? (
                <span className="shrink-0 rounded border border-zinc-300 bg-zinc-100 px-2 py-0.5 text-xs font-medium text-zinc-600">
                  Đã thu hồi
                </span>
              ) : null}
            </div>
            <p className="mt-0.5 text-xs text-zinc-500">
              {formatDateTime(batch.createdAt)} ·{" "}
              <span className="text-zinc-600">
                {isReport
                  ? `${batch.rowsAdded} dòng thêm mới`
                  : isPriceWindow
                    ? `${batch.rowsUpdated} dòng đổi số tự tính`
                    : `${batch.rowsUpdated} package đổi số · ${batch.rowsAdded} package mới có số xưởng`}
              </span>
              {revoked ? (
                <span className="text-zinc-500">
                  {" "}
                  · thu hồi lúc {formatDateTime(batch.revokedAt)}
                </span>
              ) : null}
            </p>
          </div>
        </button>
        {batch.canRevoke ? (
          <Button
            variant="outline"
            size="sm"
            leftIcon={<Undo2 className="h-3.5 w-3.5 text-rose-600" />}
            onClick={() => setConfirmOpen(true)}
            disabled={revoke.isPending}
            loading={revoke.isPending}
            title="Trả số về như trước lần bổ sung này rồi đối soát lại"
          >
            {revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}
          </Button>
        ) : null}
      </div>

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

      {open ? (
        <div className="border-t border-zinc-100 px-4 py-3">
          {details.isLoading ? (
            <p className="text-sm text-zinc-500">Đang tải chi tiết...</p>
          ) : details.isError ? (
            <div className="flex items-center gap-2 text-sm text-red-700">
              <span>Không tải được chi tiết.</span>
              <Button variant="outline" size="sm" onClick={() => void details.refetch()}>
                Thử lại
              </Button>
            </div>
          ) : (
            <>
              <SupplementDetailTable kind={batch.kind} items={details.data?.items ?? []} />
              <Pagination
                page={page}
                totalPages={details.data?.totalPages ?? 1}
                totalElements={details.data?.totalElements}
                onPageChange={(p) => setPage(p)}
                itemLabel="dòng"
                className="mt-2"
              />
            </>
          )}
        </div>
      ) : null}
    </div>
  );
}

const TH = "border-b border-zinc-200 px-2 py-1.5 text-left font-semibold whitespace-nowrap";
const TD = "border-b border-zinc-100 px-2 py-1.5 align-top whitespace-nowrap";
const TD_NUM = TD + " text-right font-mono";

/**
 * Bảng chi tiết, 3 dạng:
 *
 * <ul>
 *   <li>WORKSHOP — gộp theo PACKAGE, có đủ 5 cặp số cũ/mới (số XƯỞNG).
 *   <li>REPORT — danh sách dòng MỚI thêm (có SKU), không cột số nào: tiền dòng mới do hệ thống tự
 *       tính nên không có "số cũ" để đối chiếu.
 *   <li>PRICE_WINDOW — theo TỪNG DÒNG như REPORT, kèm 5 cặp số cũ/mới là số TỰ TÍNH.
 * </ul>
 */
function SupplementDetailTable({
  kind,
  items,
}: {
  kind: SupplierSupplementKind;
  items: readonly SupplierSupplementDetail[];
}) {
  if (items.length === 0) {
    return <p className="text-sm text-zinc-500">Lần bổ sung này không đổi số dòng nào.</p>;
  }
  const isReport = kind === "REPORT";
  const isPriceWindow = kind === "PRICE_WINDOW";
  /** Cột khoá theo dòng (order + SKU) — WORKSHOP gộp theo package nên không có. */
  const byLine = isReport || isPriceWindow;
  /** Cặp số cũ/mới — REPORT không có số cũ. */
  const showPairs = !isReport;
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead className="bg-zinc-50">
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
            <th className={TH}>Trạng thái sau update</th>
          </tr>
        </thead>
        <tbody>
          {items.map((d, i) => (
            <tr key={`${d.orderId}|${d.packageId}|${d.burgerSku}|${d.supSku}|${i}`}>
              {byLine ? <td className={TD + " font-mono"}>{fmtText(d.orderId)}</td> : null}
              <td className={TD + " font-mono"}>{fmtText(d.packageId)}</td>
              {byLine ? <td className={TD + " font-mono"}>{fmtText(d.burgerSku)}</td> : null}
              {byLine ? <td className={TD + " font-mono"}>{fmtText(d.supSku)}</td> : null}
              <td className={TD}>
                {d.changeType === "ADDED" ? (
                  <span className="rounded bg-emerald-50 px-1.5 py-0.5 text-emerald-700">
                    {isReport ? "Thêm mới" : "Mới có số xưởng"}
                  </span>
                ) : (
                  <span className="rounded bg-amber-50 px-1.5 py-0.5 text-amber-700">Đổi số</span>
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
              <td className={TD}>{STATUS_LABEL[d.reconStatusAfter ?? ""] ?? "—"}</td>
            </tr>
          ))}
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
