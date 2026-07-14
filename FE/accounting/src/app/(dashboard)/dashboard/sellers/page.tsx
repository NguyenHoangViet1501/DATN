"use client";

import { type ReactNode, useEffect, useState } from "react";
import { AutoSellerTierUpdateDialog } from "@/components/seller/AutoSellerTierUpdateDialog";
import { ImportSellerTierDialog } from "@/components/seller/ImportSellerTierDialog";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useDeleteSellerTier, useSellers } from "@/features/seller/hooks/use-sellers";
import type { SellerTier } from "@/features/seller/schemas/seller-schema";
import { useToastStore } from "@/stores/toast-store";

const PAGE_SIZE = 20;

/**
 * Tạo & tải file CSV mẫu để import tier seller. Cột đúng theo parser BE (S_USER_ID, S_NAME, S_EMAIL,
 * N_TIER, D_CREATE, D_EXPIRE); ngày dạng yyyy-MM-dd HH:mm:ss. Có BOM để Excel đọc UTF-8.
 */
function downloadTierTemplate() {
  const header = "S_USER_ID,S_NAME,S_EMAIL,N_TIER,D_CREATE,D_EXPIRE";
  const rows = [
    "A36124,Nguyen Van A,sellera@example.com,3,2026-07-01 00:00:00,2026-12-31 23:59:59",
    "A36125,Tran Thi B,sellerb@example.com,5,2026-07-01 00:00:00,",
  ];
  const csv = "﻿" + [header, ...rows].join("\r\n") + "\r\n";
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "mau_import_tier_seller.csv";
  a.click();
  URL.revokeObjectURL(url);
}

/** Nhãn bậc tier 0–6 (0–5 = Starter→Diamond; 6 = Tier 6). */
const TIER_LABEL: Record<number, string> = {
  0: "Starter",
  1: "Bronze",
  2: "Silver",
  3: "Gold",
  4: "Platinum",
  5: "Diamond",
  6: "Tier 6",
};

export default function SellersPage() {
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState("");
  const [appliedQ, setAppliedQ] = useState("");
  const [tier, setTier] = useState<number | null>(null);
  const [month, setMonth] = useState(() => {
    const now = new Date();
    const yyyy = now.getFullYear();
    const mm = String(now.getMonth() + 1).padStart(2, "0");
    return `${yyyy}-${mm}`;
  });
  const [importOpen, setImportOpen] = useState(false);
  const [autoOpen, setAutoOpen] = useState(false);
  // Kỳ tier đang chờ xác nhận xoá (dialog render ở cấp trang, KHÔNG trong bảng — tránh bị cắt bởi
  // overflow-x-auto của bảng).
  const [deleteTarget, setDeleteTarget] = useState<SellerTier | null>(null);
  const del = useDeleteSellerTier();
  const showToast = useToastStore((s) => s.show);

  const confirmDelete = () => {
    if (!deleteTarget) {
      return;
    }
    del.mutate(deleteTarget.id, {
      onSuccess: () => {
        setDeleteTarget(null);
        showToast("Đã xoá kỳ tier seller.", "success");
      },
      onError: () => showToast("Xoá kỳ tier thất bại.", "error"),
    });
  };

  // Debounce ô tìm kiếm 300ms → đổi appliedQ + về trang đầu.
  useEffect(() => {
    const timer = setTimeout(() => {
      setAppliedQ(search.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);

  const query = useSellers(page, PAGE_SIZE, appliedQ, tier, month);
  const data = query.data;
  const totalPages = data?.totalPages ?? 0;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Quản lý seller</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Tier (bậc) của seller theo từng kỳ hiệu lực. Dùng để chọn giá base khi đối soát.
            {data ? <> · {data.totalElements} kỳ tier</> : null}
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <button
            type="button"
            onClick={downloadTierTemplate}
            title="Tải file CSV mẫu để import tier seller"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
          >
            ⬇ Tải mẫu file
          </button>
          <button
            type="button"
            onClick={() => setAutoOpen(true)}
            className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10"
          >
            Tự động cập nhật (Oracle)
          </button>
          <button
            type="button"
            onClick={() => setImportOpen(true)}
            className="rounded-md bg-brand px-3 py-2 text-sm font-medium text-white hover:bg-brand/90"
          >
            + Import file Tier
          </button>
        </div>
      </div>

      <ImportSellerTierDialog open={importOpen} onClose={() => setImportOpen(false)} />
      <AutoSellerTierUpdateDialog open={autoOpen} onClose={() => setAutoOpen(false)} />

      <ConfirmDialog
        open={deleteTarget != null}
        title="Xoá kỳ tier seller"
        message={
          deleteTarget
            ? `Xoá kỳ tier của ${deleteTarget.sellerId} (Tier ${deleteTarget.tier}, hiệu lực ${fmtDate(
                deleteTarget.effectiveFrom,
              )})? Kỳ này sẽ bị ẩn khỏi danh sách và đối soát. Import lại đúng sẽ khôi phục.`
            : ""
        }
        confirmLabel="Xoá"
        danger
        loading={del.isPending}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />


      <div className="flex flex-wrap items-center gap-3">
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Tìm theo Seller ID, tên hoặc email..."
          aria-label="Tìm seller theo ID, tên hoặc email"
          className="w-full max-w-sm rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        />
        <select
          value={tier ?? ""}
          onChange={(e) => {
            setTier(e.target.value === "" ? null : Number(e.target.value));
            setPage(0);
          }}
          aria-label="Lọc theo tier"
          className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        >
          <option value="">Tất cả tier</option>
          {Object.entries(TIER_LABEL).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
        <label className="flex items-center gap-2 text-sm text-zinc-600">
          Tháng
          <input
            type="month"
            value={month}
            onChange={(e) => {
              setMonth(e.target.value);
              setPage(0);
            }}
            aria-label="Lọc theo tháng hiệu lực"
            className="rounded-md border border-zinc-300 px-3 py-2 text-sm focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
          />
          {month ? (
            <button
              type="button"
              onClick={() => {
                setMonth("");
                setPage(0);
              }}
              className="text-xs text-zinc-500 underline hover:text-zinc-700"
            >
              Xoá
            </button>
          ) : null}
        </label>
      </div>

      {query.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải danh sách seller...</p>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách seller.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <p className="text-sm text-zinc-500">
          {appliedQ || tier !== null || month
            ? "Không tìm thấy seller khớp bộ lọc."
            : "Chưa có dữ liệu tier seller."}
        </p>
      ) : (
        <>
          <div className="overflow-x-auto rounded-md border border-zinc-200">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-zinc-200 bg-zinc-100 text-left text-zinc-600">
                  <Th>Seller ID</Th>
                  <Th>Tên</Th>
                  <Th>Email</Th>
                  <Th>Tier</Th>
                  <Th>Hiệu lực từ</Th>
                  <Th>Đến</Th>
                  <Th> </Th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((s) => (
                  <SellerRow key={s.id} seller={s} onDelete={setDeleteTarget} />
                ))}
              </tbody>
            </table>
          </div>

          <div className="flex items-center justify-between text-sm text-zinc-600">
            <span>
              Trang {page + 1} / {Math.max(totalPages, 1)} · {data.totalElements} kỳ tier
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

function SellerRow({
  seller,
  onDelete,
}: {
  seller: SellerTier;
  onDelete: (s: SellerTier) => void;
}) {
  return (
    <tr className="border-b border-zinc-100 last:border-0 hover:bg-zinc-50">
      <Td mono>{seller.sellerId}</Td>
      <Td>{seller.sellerName ?? "—"}</Td>
      <Td>{seller.sellerEmail ?? "—"}</Td>
      <Td>
        <span className="rounded bg-brand/10 px-1.5 py-0.5 text-xs font-medium text-brand-navy">
          {TIER_LABEL[seller.tier] ?? `Tier ${seller.tier}`}
        </span>
      </Td>
      <Td>{fmtDate(seller.effectiveFrom)}</Td>
      <Td>{fmtDate(seller.effectiveTo)}</Td>
      <Td>
        <button
          type="button"
          onClick={() => onDelete(seller)}
          title="Xoá kỳ tier này (import tay sai) — ẩn khỏi danh sách + đối soát"
          className="rounded-md border border-red-200 px-2 py-1 text-xs font-medium text-red-600 transition-colors hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-40"
        >
          Xoá
        </button>
      </Td>
    </tr>
  );
}

function Th({ children }: { children: ReactNode }) {
  return <th className="whitespace-nowrap px-3 py-2 font-semibold">{children}</th>;
}

function Td({ children, mono }: { children: ReactNode; mono?: boolean }) {
  return (
    <td className={`whitespace-nowrap px-3 py-2 text-zinc-700 ${mono ? "font-mono" : ""}`}>
      {children}
    </td>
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

/** LocalDateTime (không TZ) → ngày giờ nguyên văn, không convert. */
function fmtDate(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s
    .replace("T", " ")
    .replace(/\.\d+$/, "")
    .slice(0, 19);
}
