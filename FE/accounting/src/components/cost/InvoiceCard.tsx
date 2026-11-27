import type { SupplierCostInvoiceSummary } from "@/features/supplier-cost/schemas/supplier-cost-schema";

/** Tiền USD như ảnh mẫu: `$1,595.13`, số âm ra `-$38.04`. */
function fmtUsd(value: number): string {
  const abs = Math.abs(value).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return `${value < 0 ? "-" : ""}$${abs}`;
}

function fmtCount(value: number): string {
  return value.toLocaleString("en-US", { maximumFractionDigits: 0 });
}

/** 1 dòng "nhãn — số tiền" trong thẻ; `strong` cho các dòng tổng dưới đường gạch. */
function SummaryRow({
  label,
  value,
  strong = false,
}: {
  label: string;
  value: number;
  strong?: boolean;
}) {
  return (
    <div className="flex items-baseline justify-between gap-4 py-1.5">
      <span className={strong ? "text-sm font-semibold text-slate-900" : "text-sm text-zinc-500"}>
        {label}
      </span>
      <span
        className={
          "tabular-nums " +
          (strong ? "text-sm font-semibold text-slate-900" : "text-sm text-slate-700")
        }
      >
        {fmtUsd(value)}
      </span>
    </div>
  );
}

/** Một thẻ "Invoice summary" của 1 số hoá đơn: tiền THEO XƯỞNG, không phải số tự tính. */
export function InvoiceCard({ summary }: { summary: SupplierCostInvoiceSummary }) {
  const noInvoice = summary.invoiceNo === "";
  return (
    <section className="flex flex-col rounded-xl border border-zinc-200/80 bg-white p-5 shadow-2xs">
      <header className="flex flex-wrap items-center gap-2 pb-3">
        <h3 className="text-base font-bold text-brand-navy">
          {noInvoice ? "Chưa có số hoá đơn" : summary.invoiceNo}
        </h3>
        <span className="rounded-md border border-zinc-200 bg-zinc-50 px-2 py-0.5 text-xs font-medium text-zinc-600">
          {fmtCount(summary.packageCount)} package
        </span>
        {summary.refundPackageCount > 0 ? (
          <span className="rounded-md border border-amber-200 bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-700">
            {fmtCount(summary.refundPackageCount)} đơn có hoàn
          </span>
        ) : null}
      </header>

      <div className="flex flex-col">
        <SummaryRow
          label={`Item charges (${fmtCount(summary.itemCount)} items)`}
          value={summary.itemCharges}
        />
        <SummaryRow label="Shipping fee" value={summary.shippingFee} />
        <SummaryRow label="Label fee" value={summary.labelFee} />
        <SummaryRow label="Tax fee" value={summary.taxFee} />

        <div className="mt-1 border-t border-zinc-200 pt-1.5">
          <SummaryRow label="Order charges" value={summary.orderCharges} strong />
          <SummaryRow label="Refunds & adjustments" value={summary.refunds} strong />
        </div>

        <div className="mt-1 border-t border-zinc-200 pt-1.5">
          <div className="flex items-baseline justify-between gap-4 py-1.5">
            <span className="text-sm font-bold text-slate-900">Total amount</span>
            <span className="text-lg font-bold tabular-nums text-slate-900">
              {fmtUsd(summary.amountDue)}
            </span>
          </div>
        </div>

        <p className="mt-1 text-xs italic text-zinc-400">(Order charges - Refunds & adjustments)</p>
      </div>
    </section>
  );
}
