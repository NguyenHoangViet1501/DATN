"use client";

import { useEffect, useState } from "react";
import {
  Building2,
  Calendar,
  ChevronRight,
  Clock,
  FileSpreadsheet,
  RotateCcw,
  X,
} from "lucide-react";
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

function formatDate(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "—" : DATE_FMT.format(d);
}

/** Mốc đợt là LocalDateTime (không timezone) → hiện đúng giờ đã nhập, KHÔNG quy đổi. */
function formatWall(iso: string | null | undefined): string {
  if (!iso) {
    return "—";
  }
  const [datePart = "", timePart = "00:00"] = iso.split("T");
  const [y, m, d] = datePart.split("-");
  return y && m && d ? `${d}/${m}/${y} ${timePart.slice(0, 5)}` : "—";
}

/**
 * Lịch sử import GIÁ SHIP TRẢ SUP + thu hồi.
 * Cùng giao diện hiện đại đồng bộ với tab Giá bán và tab Giá trả sup.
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
    <div className="flex flex-col gap-5">
      {/* Bộ lọc đồng bộ 100% với các tab khác */}
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm theo tên file đã import..."
          ariaLabel="Tìm theo tên file đã import"
          className="w-full sm:w-72"
        />

        <div className="flex items-center gap-2 text-xs font-medium text-zinc-500">
          <Calendar className="h-4 w-4 text-zinc-400 shrink-0" />
          <span>Khoảng thời gian:</span>
        </div>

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
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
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
            className="rounded-lg border border-zinc-200 bg-white px-3 py-1.5 text-sm text-zinc-800 shadow-2xs hover:border-zinc-300 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/20 cursor-pointer"
          />
        </div>

        {filtering ? (
          <Button
            variant="ghost"
            size="sm"
            leftIcon={<X className="h-3.5 w-3.5" />}
            onClick={clearFilter}
          >
            Xóa lọc
          </Button>
        ) : null}
      </div>

      {history.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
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
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>{filtering ? "Không có lần import nào khớp bộ lọc." : "Chưa có lần import nào."}</p>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <div className="flex flex-col gap-2.5">
            {data.items.map((job) => (
              <SupplierShipHistoryRow
                key={job.id}
                job={job}
                onRevoke={(targetJob) => setConfirming(targetJob)}
              />
            ))}
          </div>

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
            {formatWall(confirming?.applyFrom)}). Bảng giá sẽ về đợt còn hiệu lực trước đó; dữ liệu vẫn
            giữ để tra lịch sử.
          </>
        }
        confirmLabel="Thu hồi"
        loading={revoke.isPending}
        onConfirm={() => {
          if (!confirming) {
            return;
          }
          revoke.mutate(confirming.id, {
            onSettled: () => setConfirming(null),
          });
        }}
        onCancel={() => setConfirming(null)}
      />
    </div>
  );
}

/** Từng dòng hiển thị lịch sử import giá ship: cấu trúc đồng bộ 100% với các tab khác */
function SupplierShipHistoryRow({
  job,
  onRevoke,
}: {
  job: ShipImportJob;
  onRevoke: (job: ShipImportJob) => void;
}) {
  const [open, setOpen] = useState(false);
  const isRevoked = Boolean(job.revokedAt);

  return (
    <div className="group rounded-xl border border-zinc-200/80 bg-white shadow-2xs hover:border-zinc-300 hover:shadow-xs transition-all duration-150">
      <div className="flex w-full items-start sm:items-center gap-3.5 p-3.5 sm:p-4">
        {/* Nút bấm mở rộng */}
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          className="flex min-w-0 flex-1 items-start gap-3 text-left focus:outline-none cursor-pointer"
        >
          {/* Icon file bảng tính kèm mũi tên xoay */}
          <div className="relative mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg border border-emerald-200/60 bg-emerald-50/70 text-emerald-600 group-hover:border-brand/40 group-hover:bg-brand/5 group-hover:text-brand transition-colors">
            <FileSpreadsheet className="h-4 w-4" />
            <span className="absolute -bottom-1 -right-1 flex h-4 w-4 items-center justify-center rounded-full border border-zinc-200 bg-white shadow-2xs">
              <ChevronRight
                className={`h-2.5 w-2.5 text-zinc-400 transition-transform duration-200 ${
                  open ? "rotate-90 text-brand" : ""
                }`}
              />
            </span>
          </div>

          <div className="min-w-0 flex-1">
            {/* Dòng 1: Tên file & Các huy hiệu trạng thái */}
            <div className="flex flex-wrap items-center gap-2">
              <span className="truncate text-sm font-semibold text-brand-navy group-hover:text-brand transition-colors">
                {job.sourceFile ?? "(không tên)"}
              </span>

              {/* Huy hiệu trạng thái */}
              <span className="inline-flex items-center gap-1.5 rounded-md border border-emerald-200/70 bg-emerald-50 px-2 py-0.5 text-[11px] font-semibold text-emerald-700">
                <span className="h-1.5 w-1.5 rounded-full bg-emerald-500" />
                Thành công
              </span>

              {/* Huy hiệu đã thu hồi */}
              {isRevoked ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-zinc-200 bg-zinc-100 px-2 py-0.5 text-[11px] font-medium text-zinc-600">
                  <RotateCcw className="h-3 w-3 text-zinc-400" />
                  Đã thu hồi
                </span>
              ) : null}

              {/* Huy hiệu xưởng */}
              {job.workshopKey ? (
                <span className="inline-flex items-center gap-1 rounded-md border border-slate-200 bg-slate-100/80 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                  <Building2 className="h-3 w-3 text-slate-400" />
                  Xưởng: {job.workshopKey}
                </span>
              ) : null}
            </div>

            {/* Dòng 2: Thời gian & Chỉ số dòng dữ liệu */}
            <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-zinc-500">
              <span className="inline-flex items-center gap-1 font-medium text-zinc-600">
                <Clock className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                {formatDate(job.createdAt)}
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-800">{job.countryRows.toLocaleString()}</strong> dòng nước
              </span>
              <span className="text-zinc-300">·</span>
              <span>
                <strong className="font-semibold text-zinc-800">{job.priceRows.toLocaleString()}</strong> bậc giá
              </span>
              {job.replacedRows > 0 ? (
                <>
                  <span className="text-zinc-300">·</span>
                  <span>
                    thay <strong className="font-semibold text-zinc-800">{job.replacedRows.toLocaleString()}</strong> bản cũ
                  </span>
                </>
              ) : null}
            </div>

            {/* Dòng 3: Khoảng thời gian áp dụng */}
            {job.applyFrom ? (
              <div className="mt-1 flex items-center gap-1.5 text-xs text-zinc-500">
                <Calendar className="h-3.5 w-3.5 text-zinc-400 shrink-0" />
                <span>Áp dụng:</span>
                <span className="font-semibold text-brand-navy">{formatWall(job.applyFrom)}</span>
                <span className="text-zinc-400">→</span>
                {job.applyTo ? (
                  <span className="font-semibold text-brand-navy">{formatWall(job.applyTo)}</span>
                ) : (
                  <span className="font-semibold text-emerald-700">vô thời hạn</span>
                )}
              </div>
            ) : null}
          </div>
        </button>

        {/* Nút thu hồi */}
        {!isRevoked ? (
          <button
            type="button"
            onClick={() => onRevoke(job)}
            title="Tắt (active=0) toàn bộ bậc giá ship của lần import này; giữ lịch sử."
            className="shrink-0 inline-flex items-center gap-1.5 rounded-lg border border-red-200 bg-white px-3 py-1.5 text-xs font-semibold text-red-600 shadow-2xs hover:bg-red-50 hover:border-red-300 hover:text-red-700 transition-all cursor-pointer disabled:opacity-40"
          >
            <RotateCcw className="h-3.5 w-3.5 shrink-0" />
            <span>Thu hồi</span>
          </button>
        ) : null}
      </div>

      {/* Khu vực chi tiết mở rộng */}
      {open ? (
        <div className="border-t border-zinc-100 bg-slate-50/50 p-4 rounded-b-xl text-xs">
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <div className="rounded-lg border border-zinc-200/80 bg-white p-2.5 shadow-2xs">
              <span className="text-[11px] text-zinc-500">Xưởng sản xuất</span>
              <p className="mt-0.5 font-semibold text-zinc-900">{job.workshopKey}</p>
            </div>
            <div className="rounded-lg border border-zinc-200/80 bg-white p-2.5 shadow-2xs">
              <span className="text-[11px] text-zinc-500">Số nước nhận ship</span>
              <p className="mt-0.5 font-semibold text-zinc-900">{job.countryRows} quốc gia</p>
            </div>
            <div className="rounded-lg border border-zinc-200/80 bg-white p-2.5 shadow-2xs">
              <span className="text-[11px] text-zinc-500">Tổng số bậc trần cân</span>
              <p className="mt-0.5 font-semibold text-zinc-900">{job.priceRows} bậc cân</p>
            </div>
            <div className="rounded-lg border border-zinc-200/80 bg-white p-2.5 shadow-2xs">
              <span className="text-[11px] text-zinc-500">Bản ghi thay thế</span>
              <p className="mt-0.5 font-semibold text-zinc-900">{job.replacedRows} bản cũ</p>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}
