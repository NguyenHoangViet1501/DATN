import { ChevronLeft, ChevronRight, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/Button";
import type { SellerTier } from "@/features/seller/schemas/seller-schema";
import { SellerTierBadge } from "./SellerTierBadge";

interface SellerTableProps {
  items: SellerTier[];
  page: number;
  totalPages: number;
  totalElements: number;
  onPageChange: (newPage: number) => void;
  onDelete: (seller: SellerTier) => void;
}

export function SellerTable({
  items,
  page,
  totalPages,
  totalElements,
  onPageChange,
  onDelete,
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
                <th className="px-4 py-3 text-right">Thao tác</th>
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
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between text-xs text-zinc-500">
        <span>
          Hiển thị trang <strong className="font-semibold text-zinc-800">{page + 1}</strong> /{" "}
          <strong className="font-semibold text-zinc-800">{Math.max(totalPages, 1)}</strong> · Tổng số{" "}
          <strong className="font-semibold text-zinc-800">{totalElements}</strong> kỳ tier
        </span>
        <div className="flex items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            leftIcon={<ChevronLeft className="h-4 w-4" />}
            onClick={() => onPageChange(page - 1)}
            disabled={page <= 0}
          >
            Trang trước
          </Button>
          <Button
            variant="outline"
            size="sm"
            rightIcon={<ChevronRight className="h-4 w-4" />}
            onClick={() => onPageChange(page + 1)}
            disabled={page + 1 >= totalPages}
          >
            Trang sau
          </Button>
        </div>
      </div>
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
