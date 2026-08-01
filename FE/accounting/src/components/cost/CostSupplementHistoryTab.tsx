"use client";

import { useState } from "react";
import { RotateCcw, Undo2 } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import {
  useCostSupplementDetails,
  useCostSupplements,
  useRevokeCostSupplement,
} from "@/features/cost/hooks/use-cost-import";
import type {
  CostSupplementBatch,
  CostSupplementDetail,
  CostSupplementKind,
} from "@/features/cost/schemas/cost-import-schema";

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

const KIND_BADGE: Record<CostSupplementKind, { label: string; cls: string }> = {
  REPORT: { label: "File report", cls: "bg-sky-50 text-sky-700 border-sky-200" },
  WORKSHOP: { label: "File xưởng", cls: "bg-emerald-50 text-emerald-700 border-emerald-200" },
};

const STATUS_LABEL: Record<string, string> = {
  MATCHED: "Khớp",
  MISMATCH: "Lệch",
  NO_INFO: "Chưa có thông tin",
};

/**
 * Tab "Lịch sử bổ sung": mỗi lần import bổ sung là 1 thanh (tên file · ngày giờ · số dòng đổi),
 * bấm mở ra bảng chi tiết các đơn ĐỔI GIÁ kèm cặp giá cũ/mới. Có nút thu hồi cho lần mới nhất.
 */
export function CostSupplementHistoryTab({ jobId }: { jobId: string }) {
  const query = useCostSupplements(jobId);

  if (query.isLoading) {
    return (
      <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
        Đang tải lịch sử bổ sung...
      </div>
    );
  }
  if (query.isError) {
    return (
      <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        <span>Không tải được lịch sử bổ sung.</span>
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
        <p>Kỳ này chưa có lần import bổ sung nào.</p>
        <p className="text-xs">
          Lần import đầu tiên không nằm ở đây — xem thẳng tab &ldquo;Chi tiết đối soát&rdquo;.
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
function SupplementBatchRow({ jobId, batch }: { jobId: string; batch: CostSupplementBatch }) {
  const [open, setOpen] = useState(false);
  const [page, setPage] = useState(0);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const details = useCostSupplementDetails(
    jobId,
    open ? batch.batchId : null,
    page,
    DETAIL_PAGE_SIZE,
  );
  const revoke = useRevokeCostSupplement(jobId);
  const kind = KIND_BADGE[batch.kind];
  const revoked = batch.revokedAt !== null;
  const changedCount = batch.rowsUpdated + batch.rowsAdded;
  const unit = batch.kind === "WORKSHOP" ? "package" : "đơn";

  const onConfirmRevoke = () => {
    revoke.mutate(batch.batchId, { onSettled: () => setConfirmOpen(false) });
  };

  return (
    <div
      className={
        "rounded-xl border bg-white " + (revoked ? "border-zinc-200 opacity-70" : "border-zinc-200")
      }
    >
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
                {batch.rowsUpdated} {unit} đổi giá · {batch.rowsAdded} thêm mới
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
            title="Trả giá về như trước lần bổ sung này rồi đối soát lại"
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
              {kind.label.toLowerCase()}) import lúc {formatDateTime(batch.createdAt)}.
            </p>
            <ul className="mt-2 list-disc space-y-1 pl-5">
              <li>
                {changedCount} {unit} sẽ được trả về giá TRƯỚC lần bổ sung này.
              </li>
              {batch.rowsAdded > 0 ? (
                <li>
                  {batch.rowsAdded} {unit} do lần này thêm mới sẽ bị{" "}
                  <strong className="text-red-600">xoá khỏi bảng đối soát</strong>.
                </li>
              ) : null}
              <li>Chênh lệch và trạng thái của cả kỳ được tính lại.</li>
            </ul>
            {batch.kind === "REPORT" ? (
              <div className="mt-3 rounded-lg border border-red-200 bg-red-50 p-2.5 text-xs text-red-800">
                <p className="font-semibold text-red-900">⚠️ Cảnh báo thu hồi Sale Report:</p>
                <p className="mt-0.5 leading-relaxed">
                  Thu hồi file report sẽ xóa các dòng dữ liệu report được thêm trong lần này. Nếu các kiện (Package) liên quan đã được ghép dữ liệu xưởng hoặc ghi chú, các thông tin xưởng/ghi chú đi kèm cũng sẽ bị xóa hoặc bị ảnh hưởng theo.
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
              {(details.data?.totalPages ?? 0) > 1 ? (
                <div className="mt-2 flex items-center justify-between text-xs text-zinc-500">
                  <span>
                    Trang {page + 1} / {details.data?.totalPages ?? 1} ·{" "}
                    {details.data?.totalElements ?? 0} dòng
                  </span>
                  <div className="flex items-center gap-2">
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => setPage(page - 1)}
                      disabled={page <= 0}
                    >
                      Trang trước
                    </Button>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => setPage(page + 1)}
                      disabled={page + 1 >= (details.data?.totalPages ?? 1)}
                    >
                      Trang sau
                    </Button>
                  </div>
                </div>
              ) : null}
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
 * Bảng chi tiết: mỗi cột giá là 1 cặp Cũ → Mới. File report ghi theo TỪNG ĐƠN (có SKU), file xưởng
 * gộp theo PACKAGE nên bỏ cột đơn hàng / SKU và thêm cột Tổng.
 */
function SupplementDetailTable({
  kind,
  items,
}: {
  kind: CostSupplementKind;
  items: readonly CostSupplementDetail[];
}) {
  if (items.length === 0) {
    return <p className="text-sm text-zinc-500">Lần bổ sung này không đổi giá dòng nào.</p>;
  }
  const isReport = kind === "REPORT";
  return (
    <div className="overflow-x-auto">
      <table className="w-full border-separate border-spacing-0 text-xs">
        <thead className="bg-zinc-50">
          <tr>
            {isReport ? <th className={TH}>Order ID</th> : null}
            <th className={TH}>Package ID</th>
            {isReport ? <th className={TH}>BURGER_SKU</th> : null}
            {isReport ? <th className={TH}>SUP_SKU</th> : null}
            <th className={TH}>Thay đổi</th>
            <PairHead label="Base" />
            <PairHead label="Ship" />
            <PairHead label="Label" />
            <PairHead label="Tax" />
            {isReport ? null : <PairHead label="Tổng" />}
            {isReport ? <PairHead label="Ship trả bởi" /> : null}
            <th className={TH}>Trạng thái sau update</th>
          </tr>
        </thead>
        <tbody>
          {items.map((d, i) => (
            <tr key={`${d.orderId}|${d.packageId}|${d.burgerSku}|${d.supSku}|${i}`}>
              {isReport ? <td className={TD + " font-mono"}>{fmtText(d.orderId)}</td> : null}
              <td className={TD + " font-mono"}>{fmtText(d.packageId)}</td>
              {isReport ? <td className={TD + " font-mono"}>{fmtText(d.burgerSku)}</td> : null}
              {isReport ? <td className={TD + " font-mono"}>{fmtText(d.supSku)}</td> : null}
              <td className={TD}>
                {d.changeType === "ADDED" ? (
                  <span className="rounded bg-emerald-50 px-1.5 py-0.5 text-emerald-700">
                    Thêm mới
                  </span>
                ) : (
                  <span className="rounded bg-amber-50 px-1.5 py-0.5 text-amber-700">Đổi giá</span>
                )}
              </td>
              <PairCell oldValue={fmtNum(d.oldBase)} newValue={fmtNum(d.newBase)} numeric />
              <PairCell oldValue={fmtNum(d.oldShip)} newValue={fmtNum(d.newShip)} numeric />
              <PairCell oldValue={fmtNum(d.oldLabel)} newValue={fmtNum(d.newLabel)} numeric />
              <PairCell oldValue={fmtNum(d.oldTax)} newValue={fmtNum(d.newTax)} numeric />
              {isReport ? null : (
                <PairCell oldValue={fmtNum(d.oldTotal)} newValue={fmtNum(d.newTotal)} numeric />
              )}
              {isReport ? (
                <PairCell
                  oldValue={fmtText(d.oldShippingPaidBy)}
                  newValue={fmtText(d.newShippingPaidBy)}
                />
              ) : null}
              <td className={TD}>{STATUS_LABEL[d.reconStatusAfter ?? ""] ?? "—"}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

/** 2 cột đầu bảng cho 1 trường giá: giá cũ và giá mới. */
function PairHead({ label }: { label: string }) {
  return (
    <>
      <th className={TH + " text-right text-zinc-500"}>{label} cũ</th>
      <th className={TH + " text-right"}>{label} mới</th>
    </>
  );
}

function PairCell({
  oldValue,
  newValue,
  numeric = false,
}: {
  oldValue: string;
  newValue: string;
  numeric?: boolean;
}) {
  const cls = numeric ? TD_NUM : TD;
  const changed = oldValue !== newValue;
  return (
    <>
      <td className={cls + " text-zinc-400" + (changed ? " line-through" : "")}>{oldValue}</td>
      <td className={cls + (changed ? " font-semibold text-brand-navy" : " text-zinc-500")}>
        {newValue}
      </td>
    </>
  );
}
