"use client";

import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useCostInvoiceSummaries } from "@/features/cost/hooks/use-cost-import";
import type { CostInvoiceSummary } from "@/features/cost/schemas/cost-import-schema";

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

/**
 * Một thẻ "Invoice summary" của 1 số hoá đơn. Export để tab tổng hợp của luồng giá vốn TỰ
 * TÍNH dùng lại y hệt cách trình bày — hai tab phải nhìn giống nhau vì cùng là số xưởng.
 */
export function InvoiceCard({ summary }: { summary: CostInvoiceSummary }) {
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

/**
 * Tab "Tổng hợp invoice": mỗi số hoá đơn của kỳ là 1 thẻ tổng tiền THEO XƯỞNG — 4 dòng phí (base /
 * ship / label / tax) cộng thành Order charges, trừ tiền hoàn của các đơn refund ra Total amount.
 *
 * <p>Số do BE gom theo package rồi theo hoá đơn (đơn refund chỉ tính TỔNG tiền hoàn, không tách theo
 * base/ship/label/tax); FE chỉ hiển thị, không tự cộng lại.
 */
export function CostInvoiceSummaryTab({ jobId }: { jobId: string }) {
  const query = useCostInvoiceSummaries(jobId);

  if (query.isLoading) {
    return (
      <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
        Đang tải tổng hợp invoice...
      </div>
    );
  }
  if (query.isError) {
    return (
      <div className="flex flex-col items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        <span>Không tải được tổng hợp invoice.</span>
        <Button
          variant="outline"
          size="sm"
          leftIcon={<RotateCcw className="h-3.5 w-3.5" />}
          onClick={() => void query.refetch()}
        >
          Thử lại
        </Button>
      </div>
    );
  }

  const summaries = query.data ?? [];
  if (summaries.length === 0) {
    return (
      <div className="flex h-32 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 p-6 text-center text-sm text-zinc-500">
        <p>Kỳ này chưa có dữ liệu để tổng hợp.</p>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 xl:grid-cols-3">
      {summaries.map((summary) => (
        <InvoiceCard key={summary.invoiceNo} summary={summary} />
      ))}
    </div>
  );
}
