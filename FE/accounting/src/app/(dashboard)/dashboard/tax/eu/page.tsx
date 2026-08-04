"use client";

import { Globe2 } from "lucide-react";
import { FormulaItem, TaxFormulaNote } from "@/components/tax/TaxFormulaNote";
import { TaxRateTable, type TaxRateRow } from "@/components/tax/TaxRateTable";
import { Button } from "@/components/ui/Button";
import { useEuTaxRates } from "@/features/tax/hooks/use-tax-rates";

export default function EuTaxPage() {
  const query = useEuTaxRates();
  const rows: TaxRateRow[] = (query.data ?? []).map((r) => ({
    code: r.code,
    name: r.countryName,
    rate: r.rate,
  }));

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1">
        <div className="flex items-center gap-2">
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Thuế EU / UK</h1>
          {query.data ? (
            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 border border-emerald-200">
              <Globe2 className="h-3 w-3" />
              {query.data.length} quốc gia
            </span>
          ) : null}
        </div>
        <p className="text-sm text-zinc-500">
          Bảng thuế suất chuẩn theo quốc gia (EU + UK) dùng cho việc tính thuế IOSS / OSS khi đối soát doanh thu.
        </p>
      </div>

      <TaxFormulaNote title="Công thức tính thuế EU / UK (IOSS + OSS)">
        <FormulaItem
          label="EU + UK"
          expr="Tax rate × (Price × Quantity + Shipping fee − Discount)"
        />
      </TaxFormulaNote>

      {query.isLoading ? (
        <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải bảng thuế suất EU...
        </div>
      ) : query.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng thuế suất EU.</span>
          <Button variant="outline" size="sm" onClick={() => void query.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : rows.length === 0 ? (
        <div className="flex h-32 flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
          <p>Chưa có dữ liệu thuế suất EU.</p>
        </div>
      ) : (
        <TaxRateTable rows={rows} nameHeader="Quốc gia" type="eu" />
      )}
    </div>
  );
}
