"use client";

import { FormulaItem, TaxFormulaNote } from "@/components/tax/TaxFormulaNote";
import { TaxRateTable, type TaxRateRow } from "@/components/tax/TaxRateTable";
import { useUsTaxRates } from "@/features/tax/hooks/use-tax-rates";

export default function UsTaxPage() {
  const query = useUsTaxRates();
  const rows: TaxRateRow[] = (query.data ?? []).map((r) => ({
    code: r.code,
    name: r.stateName,
    rate: r.rate,
  }));

  return (
    <div className="flex flex-col gap-4">
      <div>
        <h1 className="text-xl font-bold text-brand-navy">Thuế US</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Bảng thuế suất bán hàng theo bang US. Report hiện chưa phát sinh thuế US — bảng này để
          tham chiếu, phần tính thuế làm sau.
          {query.data ? <> · {query.data.length} bang</> : null}
        </p>
      </div>

      <TaxFormulaNote title="Công thức tính thuế US">
        <FormulaItem label="Tax US PLF" expr="Tax rate × Total Net Price" />
        <FormulaItem label="MA, UT, VA, WY, CA, NV" expr="((Price × Qlt) − Discount) × Tax rate" />
        <FormulaItem
          label="Các bang còn lại"
          expr="((Price × Qlt) + Shipping fee − Discount) × Tax rate"
        />
      </TaxFormulaNote>

      {query.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải bảng thuế suất US...</p>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng thuế suất US.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : rows.length === 0 ? (
        <p className="text-sm text-zinc-500">Chưa có dữ liệu thuế suất US.</p>
      ) : (
        <TaxRateTable rows={rows} nameHeader="Bang" />
      )}
    </div>
  );
}
