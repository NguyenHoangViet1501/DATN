"use client";

import { useEffect, useState } from "react";
import { X } from "lucide-react";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import { SearchBar } from "@/components/ui/SearchBar";
import {
  useRevokeShipImport,
  useShipImportHistory,
} from "@/features/supplier-ship/hooks/use-supplier-ship";
import type { ShipImportJob } from "@/features/supplier-ship/schemas/supplier-ship-schema";

const PAGE_SIZE = 10;

const DATE_FMT = new Intl.DateTimeFormat("vi-VN", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "Asia/Ho_Chi_Minh",
});

/** Mốc tạo job là Instant → quy về giờ VN. */
function fmtInstant(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "—" : DATE_FMT.format(d);
}

/** Mốc đợt là LocalDateTime (không timezone) → hiện đúng giờ đã nhập, KHÔNG quy đổi. */
function fmtWall(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const [datePart = "", timePart = "00:00"] = iso.split("T");
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y} ${timePart.slice(0, 5)}` : "—";
}

/**
 * Lịch sử import GIÁ SHIP TRẢ SUP + thu hồi. Thu hồi = tắt active mọi bậc giá của lần import đó,
 * bảng giá tự về đợt còn hiệu lực trước đó (dữ liệu cũ giữ lại làm lịch sử).
 */
export function SupplierShipHistoryPanel() {
  const [page, setPage] = useState(0);
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [confirming, setConfirming] = useState<ShipImportJob | null>(null);

  // Debounce 300ms: gõ xong mới bắn request.
  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const history = useShipImportHistory(page, PAGE_SIZE, from, to, appliedQ);
  const revoke = useRevokeShipImport();
  const data = history.data;
  const filtering = from !== "" || to !== "" || appliedQ !== "";

  const clearFilter = () => {
    setSearch("");
    setFrom("");
    setTo("");
    setPage(0);
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm theo tên file đã import..."
          ariaLabel="Tìm theo tên file đã import"
          className="w-full sm:w-72"
        />
        <div className="flex items-center gap-2">
          <input
            type="date"
            value={from}
            max={to || undefined}
            onChange={(e) => {
              setFrom(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc từ ngày"
            className="cursor-pointer rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
          />
          <span className="text-xs text-zinc-400">đến</span>
          <input
            type="date"
            value={to}
            min={from || undefined}
            onChange={(e) => {
              setTo(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc đến ngày"
            className="cursor-pointer rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20"
          />
        </div>
        {filtering ? (
          <button
            type="button"
            onClick={clearFilter}
            className="inline-flex items-center gap-1 rounded-lg border border-zinc-200 px-2.5 py-1.5 text-xs text-zinc-600 hover:bg-zinc-50"
          >
            <X className="h-3.5 w-3.5" /> Bỏ lọc
          </button>
        ) : null}
      </div>

      {history.isLoading ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải lịch sử import...
        </div>
      ) : history.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được lịch sử import giá ship.</span>
          <Button variant="outline" size="sm" onClick={() => void history.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          {filtering ? "Không có lần import nào khớp bộ lọc." : "Chưa có lần import nào."}
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          {data.items.map((job) => (
            <div
              key={job.id}
              className="flex flex-wrap items-center gap-3 rounded-md border border-zinc-200 bg-white px-4 py-3"
            >
              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2">
                  <span className="truncate text-sm font-semibold text-zinc-800">
                    {job.sourceFile ?? "(không tên)"}
                  </span>
                  <span className="shrink-0 rounded bg-brand/10 px-2 py-0.5 text-xs font-medium text-brand">
                    {job.workshopKey}
                  </span>
                  {job.revokedAt ? (
                    <span className="shrink-0 rounded bg-zinc-200 px-2 py-0.5 text-xs font-medium text-zinc-600">
                      Đã thu hồi
                    </span>
                  ) : null}
                </div>
                <p className="mt-0.5 text-xs text-zinc-500">
                  {fmtInstant(job.createdAt)} · đợt {fmtWall(job.applyFrom)} →{" "}
                  {job.applyTo ? fmtWall(job.applyTo) : "không hạn"} ·{" "}
                  <span className="text-zinc-600">
                    {job.countryRows} dòng nước · {job.priceRows} bậc giá
                    {job.replacedRows > 0 ? ` · thay ${job.replacedRows} bản cũ` : ""}
                  </span>
                </p>
              </div>

              {job.revokedAt ? null : (
                <button
                  type="button"
                  onClick={() => setConfirming(job)}
                  disabled={revoke.isPending}
                  title="Tắt (active=0) toàn bộ bậc giá ship của lần import này; giữ lịch sử."
                  className="shrink-0 rounded-md border border-red-300 px-3 py-1.5 text-sm font-medium text-red-700 hover:bg-red-50 disabled:opacity-40"
                >
                  {revoke.isPending ? "Đang thu hồi..." : "Thu hồi"}
                </button>
              )}
            </div>
          ))}

          <Pagination
            page={page}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            onPageChange={setPage}
            itemLabel="lần import"
          />
        </div>
      )}

      <ConfirmDialog
        open={confirming !== null}
        danger
        title="Thu hồi giá ship trả sup"
        message={
          <>
            Tắt toàn bộ <b>{confirming?.priceRows ?? 0}</b> bậc giá của lần import{" "}
            <b>{confirming?.sourceFile ?? ""}</b> (xưởng {confirming?.workshopKey ?? ""}, đợt{" "}
            {fmtWall(confirming?.applyFrom)}). Bảng giá sẽ về đợt còn hiệu lực trước đó; dữ liệu vẫn
            giữ để tra lịch sử.
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={() => {
          if (!confirming) {
            return;
          }
          revoke.mutate(confirming.id, { onSettled: () => setConfirming(null) });
        }}
        onCancel={() => setConfirming(null)}
      />
    </div>
  );
}
