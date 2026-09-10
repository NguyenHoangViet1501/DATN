import { Trash2 } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { Pagination } from "@/components/ui/Pagination";
import type { SellerTier } from "@/features/seller/schemas/seller-schema";
import { SellerTierBadge } from "./SellerTierBadge";

interface SellerTableProps {
  items: SellerTier[];
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (newPage: number) => void;
  onDelete: (seller: SellerTier) => void;
  /**
   * Có hiện cột thao tác (nút Xoá) hay không — chỉ quản trị viên. Nhận qua prop thay vì tự đọc
   * auth store để bảng vẫn là component thuần trình bày, render đúng thứ được truyền vào.
   */
  canDelete: boolean;
}

export function SellerTable({
  items,
  page,
  totalPages,
  totalElements,
  onPageChange,
  onDelete,
  canDelete,
}: SellerTableProps) {
  return (
    <div className="flex flex-col gap-4">
      <div className="overflow-hidden rounded-xl border border-zinc-200/80 bg-white shadow-xs">
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="border-b border-zinc-200 bg-zinc-50/80 text-left text-xs font-semibold uppercase tracking-wider text-zinc-600">
                <th className="px-4 py-3">Seller ID</th>
                <th className="px-4 py-3">Tên Seller</th>
                <th className="px-4 py-3">Email</th>
                <th className="px-4 py-3">Bậc Tier</th>
                <th className="px-4 py-3">Hiệu lực từ</th>
                <th className="px-4 py-3">Đến ngày</th>
                {/* Ẩn luôn cả cột thay vì để trống — một cột rỗng trông như lỗi giao diện. */}
                {canDelete ? <th className="px-4 py-3 text-right">Thao tác</th> : null}
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-100">
              {items.map((s) => (
                <tr key={s.id} className="transition-colors hover:bg-zinc-50/80">
                  <td className="whitespace-nowrap px-4 py-3 font-mono text-xs font-semibold text-brand-navy">
                    {s.sellerId}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 font-medium text-zinc-800">
                    {s.sellerName ?? "—"}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-zinc-600">
                    {s.sellerEmail ?? "—"}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3">
                    <SellerTierBadge tier={s.tier} />
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-xs text-zinc-600">
                    {fmtDate(s.effectiveFrom)}
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-xs text-zinc-600">
                    {fmtDate(s.effectiveTo)}
                  </td>
                  {canDelete ? (
                    <td className="whitespace-nowrap px-4 py-3 text-right">
                      <Button
                        variant="ghost"
                        size="sm"
                        leftIcon={<Trash2 className="h-3.5 w-3.5 text-red-500" />}
                        onClick={() => onDelete(s)}
                        title="Xóa kỳ tier seller này"
                        className="hover:bg-red-50 hover:text-red-700"
                      >
                        Xóa
                      </Button>
                    </td>
                  ) : null}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <Pagination
        page={page}
        totalPages={totalPages}
        totalElements={totalElements}
        onPageChange={onPageChange}
        itemLabel="kỳ tier"
      />
    </div>
  );
}

function fmtDate(s: string | null): string {
  if (!s) {
    return "—";
  }
  return s
    .replace("T", " ")
    .replace(/\.\d+$/, "")
    .slice(0, 19);
}
