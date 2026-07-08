"use client";

import { useState } from "react";
import { AddVatExemptSellerDialog } from "@/components/tax/AddVatExemptSellerDialog";
import { VatExemptOracleSyncDialog } from "@/components/tax/VatExemptOracleSyncDialog";
import {
  useSoftDeleteVatExemptSeller,
  useVatExemptSellers,
} from "@/features/tax/hooks/use-tax-rates";

export default function VatExemptSellersPage() {
  const query = useVatExemptSellers();
  const softDelete = useSoftDeleteVatExemptSeller();
  const [addOpen, setAddOpen] = useState(false);
  const [syncOpen, setSyncOpen] = useState(false);
  const sellers = query.data ?? [];

  const handleDelete = (id: string, company: string | null) => {
    if (window.confirm(`Xoá seller "${company ?? id}" khỏi danh sách miễn VAT?`)) {
      softDelete.mutate(id);
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-brand-navy">Danh sách seller miễn VAT</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Seller được miễn thuế VAT (nguồn Oracle: psp.TB_USER_VAT_NUMBERS, chỉ hiển thị trạng
            thái approved).
            {query.data ? <> · {query.data.length} seller</> : null}
          </p>
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <button
            type="button"
            onClick={() => setAddOpen(true)}
            className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 transition-colors hover:bg-zinc-100"
          >
            + Thêm seller
          </button>
          <button
            type="button"
            onClick={() => setSyncOpen(true)}
            className="rounded-md border border-brand bg-brand px-3 py-1.5 text-sm font-medium text-white transition-colors hover:bg-brand/90"
          >
            Tự động cập nhật (Oracle)
          </button>
        </div>
      </div>

      {softDelete.isError ? (
        <p className="rounded-md bg-red-50 p-3 text-sm text-red-700">Xoá seller thất bại.</p>
      ) : null}

      {query.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải danh sách seller miễn VAT...</p>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được danh sách seller miễn VAT.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : sellers.length === 0 ? (
        <p className="text-sm text-zinc-500">Chưa có seller miễn VAT nào.</p>
      ) : (
        <div className="overflow-x-auto rounded-md border border-zinc-200">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="bg-zinc-50 text-left text-zinc-600">
                <Th>Công ty</Th>
                <Th>User ID</Th>
                <Th>Mã số VAT</Th>
                <Th>Quốc gia</Th>
                <Th>Trạng thái</Th>
                <Th>Ngày tạo</Th>
                <Th>Thao tác</Th>
              </tr>
            </thead>
            <tbody>
              {sellers.map((s) => (
                <tr key={s.id} className="border-t border-zinc-200 hover:bg-zinc-50">
                  <td className="border-r border-zinc-200 px-3 py-2 font-medium text-brand-navy">
                    {s.company ?? "—"}
                  </td>
                  <td className="border-r border-zinc-200 px-3 py-2 font-mono text-xs text-zinc-600">
                    {s.userId}
                  </td>
                  <td className="border-r border-zinc-200 px-3 py-2 font-mono text-xs text-zinc-600">
                    {s.vatNumber ?? "—"}
                  </td>
                  <td className="border-r border-zinc-200 px-3 py-2">{s.countryCode ?? "—"}</td>
                  <td className="border-r border-zinc-200 px-3 py-2">
                    <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700">
                      {s.state}
                    </span>
                  </td>
                  <td className="border-r border-zinc-200 px-3 py-2 text-zinc-600">
                    {s.sourceCreated ?? "—"}
                  </td>
                  <td className="px-3 py-2">
                    <button
                      type="button"
                      onClick={() => handleDelete(s.id, s.company)}
                      disabled={softDelete.isPending}
                      className="rounded-md border border-red-200 px-2 py-1 text-xs font-medium text-red-600 transition-colors hover:bg-red-50 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      Xoá mềm
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <AddVatExemptSellerDialog open={addOpen} onClose={() => setAddOpen(false)} />
      <VatExemptOracleSyncDialog open={syncOpen} onClose={() => setSyncOpen(false)} />
    </div>
  );
}

function Th({ children }: { children: React.ReactNode }) {
  return <th className="border-b border-zinc-200 px-3 py-2 font-semibold">{children}</th>;
}
