"use client";

import { Landmark } from "lucide-react";
import { FormulaItem, TaxFormulaNote } from "@/components/tax/TaxFormulaNote";
import { TaxRateTable, type TaxRateRow } from "@/components/tax/TaxRateTable";
import { Button } from "@/components/ui/Button";
import { useUsTaxRates } from "@/features/tax/hooks/use-tax-rates";

export default function UsTaxPage() {
  const query = useUsTaxRates();
  const rows: TaxRateRow[] = (query.data ?? []).map((r) => ({
    code: r.code,
    name: r.stateName,
    rate: r.rate,
  }));

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1">
        <div className="flex items-center gap-2">
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Thuế US</h1>
          {query.data ? (
            <span className="inline-flex items-center gap-1 rounded-full bg-sky-50 px-2.5 py-0.5 text-xs font-semibold text-sky-700 border border-sky-200">
              <Landmark className="h-3 w-3" />
              {query.data.length} bang
            </span>
          ) : null}
        </div>
        <p className="text-sm text-zinc-500">
          Bảng thuế suất bán hàng theo từng bang US. Dùng cho mục đích tham chiếu khi tính toán và đối soát.
        </p>
      </div>

      <TaxFormulaNote title="Công thức tính thuế US theo từng nhóm bang">
        <FormulaItem label="Tax US PLF" expr="Tax rate × Total Net Price" />
        <FormulaItem label="MA, UT, VA, WY, CA, NV" expr="((Price × Qlt) − Discount) × Tax rate" />
        <FormulaItem
          label="Các bang còn lại"
          expr="((Price × Qlt) + Shipping fee − Discount) × Tax rate"
        />
      </TaxFormulaNote>

      {query.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải bảng thuế suất US...
        </div>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng thuế suất US.</span>
          <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : rows.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>Chưa có dữ liệu thuế suất US.</p>
        </div>
      ) : (
        <TaxRateTable rows={rows} nameHeader="Bang" type="us" />
      )}
    </div>
  );
}
