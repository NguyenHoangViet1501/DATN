"use client";

import { useMemo, useState } from "react";
import { Plus, ShieldCheck, Sparkles, Trash2, Users } from "lucide-react";
import { AddVatExemptSellerDialog } from "@/components/tax/AddVatExemptSellerDialog";
import { VatExemptOracleSyncDialog } from "@/components/tax/VatExemptOracleSyncDialog";
import { Badge } from "@/components/ui/Badge";
import { Button } from "@/components/ui/Button";
import { SearchBar } from "@/components/ui/SearchBar";
import {
  useSoftDeleteVatExemptSeller,
  useVatExemptSellers,
} from "@/features/tax/hooks/use-tax-rates";
import { useIsAdmin } from "@/stores/auth-store";

export default function VatExemptSellersPage() {
  const query = useVatExemptSellers();
  const softDelete = useSoftDeleteVatExemptSeller();
  const [addOpen, setAddOpen] = useState(false);
  const [syncOpen, setSyncOpen] = useState(false);
  // Thêm / đồng bộ Oracle / xoá seller miễn VAT chỉ dành cho quản trị viên — BE chặn bằng
  // @PreAuthorize. Xem danh sách và tìm kiếm thì cả hai vai trò dùng chung.
  const isAdmin = useIsAdmin();
  const [search, setSearch] = useState("");

  const sellers = query.data ?? [];

  const filteredSellers = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) {
      return sellers;
    }
    return sellers.filter(
      (s) =>
        (s.company ?? "").toLowerCase().includes(q) ||
        s.userId.toLowerCase().includes(q) ||
        (s.vatNumber ?? "").toLowerCase().includes(q) ||
        (s.countryCode ?? "").toLowerCase().includes(q),
    );
  }, [sellers, search]);

  const handleDelete = (id: string, company: string | null) => {
    if (window.confirm(`Xoá seller "${company ?? id}" khỏi danh sách miễn VAT?`)) {
      softDelete.mutate(id);
    }
  };

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Seller miễn VAT</h1>
            {query.data ? (
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 border border-emerald-200">
                <Users className="h-3 w-3" />
                {query.data.length} seller
              </span>
            ) : null}
          </div>
          <p className="mt-1 text-sm text-zinc-500">
            Danh sách các seller được miễn thuế VAT (Đồng bộ nguồn Oracle từ bảng psp.TB_USER_VAT_NUMBERS).
          </p>
        </div>

        {isAdmin ? (
          <div className="flex flex-wrap shrink-0 items-center gap-2">
            <Button
              variant="outline"
              leftIcon={<Sparkles className="h-4 w-4 text-brand" />}
              onClick={() => setSyncOpen(true)}
            >
              Tự động cập nhật (Oracle)
            </Button>
            <Button
              variant="primary"
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => setAddOpen(true)}
            >
              Thêm seller
            </Button>
          </div>
        ) : null}
      </div>

      <AddVatExemptSellerDialog open={addOpen} onClose={() => setAddOpen(false)} />
      <VatExemptOracleSyncDialog open={syncOpen} onClose={() => setSyncOpen(false)} />

      {softDelete.isError ? (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          Xoá seller khỏi danh sách miễn VAT thất bại. Vui lòng thử lại.
        </div>
      ) : null}

      <div className="flex items-center justify-between gap-3 rounded-xl border border-zinc-200/80 bg-white p-3.5 shadow-2xs">
        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm theo Tên công ty, User ID, VAT number hoặc Mã quốc gia..."
          ariaLabel="Tìm seller miễn VAT"
          className="w-full sm:max-w-md"
        />
      </div>

      {query.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải danh sách seller miễn VAT...
        </div>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách seller miễn VAT.</span>
          <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : filteredSellers.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>
            {search.trim()
              ? `Không tìm thấy seller nào khớp với từ khóa "${search}".`
              : "Chưa có seller miễn VAT nào."}
          </p>
        </div>
      ) : (
        <div className="overflow-hidden rounded-xl border border-zinc-200/80 bg-white shadow-xs">
          <div className="overflow-x-auto">
            <table className="w-full border-collapse text-sm">
              <thead>
                <tr className="border-b border-zinc-200 bg-zinc-50/80 text-left text-xs font-semibold uppercase tracking-wider text-zinc-600">
                  <th className="px-4 py-3">Tên Công ty</th>
                  <th className="px-4 py-3">User ID</th>
                  <th className="px-4 py-3">Mã số VAT</th>
                  <th className="px-4 py-3">Quốc gia</th>
                  <th className="px-4 py-3">Trạng thái</th>
                  <th className="px-4 py-3">Ngày tạo</th>
                  {/* Ẩn cả cột thay vì để trống — một cột rỗng trông như lỗi giao diện. */}
                  {isAdmin ? <th className="px-4 py-3 text-right">Thao tác</th> : null}
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100">
                {filteredSellers.map((s) => (
                  <tr key={s.id} className="transition-colors hover:bg-zinc-50/80">
                    <td className="whitespace-nowrap px-4 py-3 font-semibold text-brand-navy">
                      {s.company ?? "—"}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-mono text-xs text-zinc-600">
                      {s.userId}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-mono text-xs text-zinc-600">
                      {s.vatNumber ?? "—"}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 font-medium text-zinc-700">
                      {s.countryCode ?? "—"}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3">
                      <Badge variant="success" icon={<ShieldCheck className="h-3 w-3" />}>
                        {s.state}
                      </Badge>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3 text-xs text-zinc-500">
                      {s.sourceCreated ?? "—"}
                    </td>
                    {isAdmin ? (
                      <td className="whitespace-nowrap px-4 py-3 text-right">
                        <Button
                          variant="ghost"
                          size="sm"
                          leftIcon={<Trash2 className="h-3.5 w-3.5 text-red-500" />}
                          onClick={() => handleDelete(s.id, s.company)}
                          disabled={softDelete.isPending}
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
      )}
    </div>
  );
}
