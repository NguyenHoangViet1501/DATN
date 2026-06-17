"use client";

import { FormulaItem, TaxFormulaNote } from "@/components/tax/TaxFormulaNote";
import { TaxRateTable, type TaxRateRow } from "@/components/tax/TaxRateTable";
import { useEuTaxRates } from "@/features/tax/hooks/use-tax-rates";

export default function EuTaxPage() {
  const query = useEuTaxRates();
  const rows: TaxRateRow[] = (query.data ?? []).map((r) => ({
    code: r.code,
    name: r.countryName,
    rate: r.rate,
  }));

  return (
    <div className="flex flex-col gap-4">
      <div>
        <h1 className="text-xl font-bold text-brand-navy">Thuế EU (IOSS)</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Bảng thuế suất IOSS theo nước EU dùng để tính thuế khi đối soát doanh thu.
          {query.data ? <> · {query.data.length} nước</> : null}
        </p>
      </div>

      <TaxFormulaNote title="Công thức tính thuế EU">
        <FormulaItem label="IOSS Drop" expr="Tax rate × (Base cost × Quantity + Shipping fee)" />
        <FormulaItem label="IOSS PLF" expr="Tax rate × (Price × Quantity + Shipping fee)" />
      </TaxFormulaNote>

      {query.isLoading ? (
        <p className="text-sm text-zinc-500">Đang tải bảng thuế suất EU...</p>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-2 rounded-md bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng thuế suất EU.</span>
          <button
            type="button"
            onClick={() => void query.refetch()}
            className="rounded-md border border-zinc-300 px-3 py-1.5 font-medium text-zinc-700 hover:bg-zinc-100"
          >
            Thử lại
          </button>
        </div>
      ) : rows.length === 0 ? (
        <p className="text-sm text-zinc-500">Chưa có dữ liệu thuế suất EU.</p>
      ) : (
        <TaxRateTable rows={rows} nameHeader="Destination" />
      )}
    </div>
  );
}
