"use client";

import { RotateCcw } from "lucide-react";
import { InvoiceCard } from "@/components/cost/CostInvoiceSummaryTab";
import { Button } from "@/components/ui/Button";
import { useSupplierCostInvoiceSummaries } from "@/features/supplier-cost/hooks/use-supplier-cost";

/**
 * Tab "Tổng hợp invoice" của lần đối soát giá vốn TỰ TÍNH: mỗi số hoá đơn là 1 thẻ tổng tiền THEO
 * XƯỞNG — 4 dòng phí (base / ship / label / tax) cộng thành Order charges, trừ tiền hoàn ra Total
 * amount.
 *
 * <p>Dùng lại {@link InvoiceCard} của tab cùng tên bên Import report: cùng là số xưởng nên phải
 * nhìn giống hệt nhau, sửa cách trình bày một chỗ là cả hai đổi theo.
 *
 * <p>Số do BE gom theo package rồi theo hoá đơn; FE chỉ hiển thị, không tự cộng lại. Phần so với số
 * TỰ TÍNH vẫn nằm ở tab chi tiết đối soát.
 */
export function SupplierCostInvoiceSummaryTab({ jobId }: { jobId: string }) {
  const query = useSupplierCostInvoiceSummaries(jobId);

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
        <p>Lần đối soát này chưa có dữ liệu để tổng hợp.</p>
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
