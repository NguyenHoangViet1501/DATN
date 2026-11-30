"use client";

import { useEffect, useState } from "react";
import { Upload, Users } from "lucide-react";
import { ImportSellerTierDialog } from "@/components/seller/ImportSellerTierDialog";
import { SellerFilterBar } from "@/components/seller/SellerFilterBar";
import { SellerTable } from "@/components/seller/SellerTable";
import { Button } from "@/components/ui/Button";
import { ConfirmDialog } from "@/components/ui/ConfirmDialog";
import { useDeleteSellerTier, useSellers } from "@/features/seller/hooks/use-sellers";
import type { SellerTier } from "@/features/seller/schemas/seller-schema";
import { useIsAdmin } from "@/stores/auth-store";
import { useToastStore } from "@/stores/toast-store";

const PAGE_SIZE = 20;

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
  const [deleteTarget, setDeleteTarget] = useState<SellerTier | null>(null);
  const del = useDeleteSellerTier();
  const showToast = useToastStore((s) => s.show);
  // Nhập liệu tier (import CSV) và XOÁ kỳ tier chỉ dành cho quản trị viên — BE
  // chặn bằng @PreAuthorize trên SellerController. Xem danh sách, lọc, tìm kiếm thì cả hai vai trò
  // dùng chung.
  const isAdmin = useIsAdmin();

  const confirmDelete = () => {
    if (!deleteTarget) {
      return;
    }
    del.mutate(deleteTarget.id, {
      onSuccess: () => {
        setDeleteTarget(null);
        showToast("Đã xóa kỳ tier seller.", "success");
      },
      onError: () => showToast("Xóa kỳ tier thất bại.", "error"),
    });
  };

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
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Quản lý Seller</h1>
            {data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-orange-50 px-2.5 py-0.5 text-xs font-semibold text-brand border border-orange-200">
                <Users className="h-3 w-3" />
                {data.totalElements} kỳ tier
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Quản lý bậc (Tier) của seller theo từng kỳ hiệu lực dùng cho việc tính giá base khi đối
            soát.
          </p>
        </div>

        {/* Nhập liệu tier → chỉ quản trị viên. Nút tải file mẫu nằm trong dialog (sinh file ngay
            trong trình duyệt, không gọi API). */}
        {isAdmin ? (
          <Button
            variant="primary"
            className="shrink-0"
            leftIcon={<Upload className="h-4 w-4" />}
            onClick={() => setImportOpen(true)}
          >
            Nhập tier seller
          </Button>
        ) : null}
      </div>

      <ImportSellerTierDialog open={importOpen} onClose={() => setImportOpen(false)} />

      <ConfirmDialog
        open={deleteTarget != null}
        title="Xóa kỳ tier seller"
        message={
          deleteTarget
            ? `Bạn có chắc muốn xóa kỳ tier của seller ${deleteTarget.sellerId} (Tier ${deleteTarget.tier})?`
            : ""
        }
        confirmLabel="Xóa kỳ tier"
        danger
        loading={del.isPending}
        onConfirm={confirmDelete}
        onCancel={() => setDeleteTarget(null)}
      />

      <SellerFilterBar
        search={search}
        onSearchChange={setSearch}
        tier={tier}
        onTierChange={(val) => {
          setTier(val);
          setPage(0);
        }}
        month={month}
        onMonthChange={(val) => {
          setMonth(val);
          setPage(0);
        }}
      />

      {query.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải danh sách seller...
        </div>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách seller.</span>
          <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {appliedQ || tier !== null || month
              ? "Không tìm thấy seller nào khớp với bộ lọc hiện tại."
              : "Chưa có dữ liệu tier seller."}
          </p>
        </div>
      ) : (
        <SellerTable
          items={data.items}
          page={page}
          totalPages={totalPages}
          totalElements={data.totalElements}
          onPageChange={setPage}
          onDelete={setDeleteTarget}
          canDelete={isAdmin}
        />
      )}
    </div>
  );
}
