"use client";

import { RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useRevenueHistory } from "@/features/revenue/hooks/use-revenue-history";
import { RevenueHistoryBatchCard } from "./RevenueHistoryBatchCard";

/**
 * Tab "Lịch sử" của kỳ đối soát doanh thu: mỗi lần bổ sung payment_history, nhập file sửa, nhập
 * remake hoặc đối soát lại theo bảng giá là 1 đợt. Mở 1 đợt để xem từng đơn đổi từ đâu sang đâu; đợt
 * mới nhất thu hồi được.
 */
export function RevenueHistoryTab({ jobId }: { jobId: string }) {
  const query = useRevenueHistory(jobId);

  if (query.isPending) {
    return (
      <div className="flex h-36 items-center justify-center rounded-2xl border border-dashed border-zinc-200 bg-white text-sm text-zinc-500">
        Đang tải lịch sử thay đổi...
      </div>
    );
  }
  if (query.isError) {
    return (
      <div className="flex flex-col items-start gap-3 rounded-2xl border border-red-200 bg-red-50/70 p-4 text-sm text-red-700">
        <span>Không tải được lịch sử thay đổi của kỳ đối soát.</span>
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
  if (query.data.length === 0) {
    return (
      <div className="flex h-36 flex-col items-center justify-center gap-1.5 rounded-2xl border border-dashed border-zinc-200 bg-white p-6 text-center text-sm text-zinc-500">
        <p className="font-semibold text-zinc-700">
          Chưa có thay đổi nào sau lần đối soát đầu tiên
        </p>
        <p className="text-xs text-zinc-400">
          Bổ sung payment_history, nhập file sửa, nhập file remake hay đối soát lại theo bảng giá sẽ
          được ghi lại ở đây.
        </p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-2.5">
      <p className="text-xs text-zinc-500">
        Chỉ thu hồi được đợt mới nhất, khi kỳ chưa hoàn thành và các đơn chưa bị sửa tiếp sau đợt
        đó.
      </p>
      {query.data.map((batch) => (
        <RevenueHistoryBatchCard key={batch.batchId} jobId={jobId} batch={batch} />
      ))}
    </div>
  );
}
