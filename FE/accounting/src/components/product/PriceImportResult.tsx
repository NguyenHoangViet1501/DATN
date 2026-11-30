"use client";

import { useRouter } from "next/navigation";
import { History, RefreshCw } from "lucide-react";
import { ImportActions, ImportBanner, ImportStatGrid } from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";

/**
 * Phần chung của kết quả import (giá bán và giá trả sup có cùng bộ số liệu + cùng dạng chi tiết) →
 * khai báo cấu trúc tối thiểu thay vì buộc đúng 1 kiểu job.
 */
export interface ImportJobSummary {
  sourceFile: string | null;
  rowsTotal: number;
  variantsPriced: number;
  variantsCreated: number;
  rowsSkipped: number;
  details: readonly {
    type: string;
    shortcode: string | null | undefined;
    productName: string | null | undefined;
    sku: string | null | undefined;
    rowNumber: number | null | undefined;
    reason: string | null | undefined;
  }[];
}

interface Props {
  job: ImportJobSummary;
  historyHref: string;
  onAgain: () => void;
  onClose: () => void;
}

const MAX_LISTED = 100;

/** Kết quả import bảng giá: thẻ số liệu + danh sách product chưa tồn tại / dòng bỏ qua. */
export function PriceImportResult({ job, historyHref, onAgain, onClose }: Props) {
  const router = useRouter();
  const skipped = job.details.filter((d) => d.type === "SKIPPED");
  // Shortcode chưa có product/variant → KHÔNG tạo, chỉ ghi nhận để tạo thủ công sau.
  const pending = job.details.filter((d) => d.type === "PRODUCT_NOT_CREATED");
  const viewHistory = () => {
    onClose();
    router.push(historyHref);
  };

  return (
    <div className="flex flex-col gap-4">
      <ImportBanner tone="success">
        Nhập thành công file <b>{job.sourceFile}</b>.
      </ImportBanner>
      <ImportStatGrid
        stats={[
          { label: "Dòng xử lý", value: job.rowsTotal },
          { label: "Variant gán giá", value: job.variantsPriced, tone: "positive" },
          { label: "Variant tạo mới", value: job.variantsCreated, tone: "positive" },
          { label: "Product chưa tồn tại", value: pending.length, tone: "warning" },
          { label: "Dòng bỏ qua", value: job.rowsSkipped, tone: "warning" },
        ]}
      />
      {pending.length > 0 ? (
        <details className="rounded-xl border border-amber-200 bg-amber-50/40 text-xs">
          <summary className="cursor-pointer px-3.5 py-2.5 font-medium text-amber-700">
            {pending.length} product chưa tồn tại — cần tạo thủ công
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3.5 pb-2">
            {pending.slice(0, MAX_LISTED).map((d, i) => (
              <li
                key={`${d.shortcode ?? ""}-${i}`}
                className="border-t border-amber-100 py-1 text-zinc-600"
              >
                <code className="text-amber-700">{d.shortcode}</code> — {d.productName ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      {skipped.length > 0 ? (
        <details className="rounded-xl border border-zinc-200 text-xs">
          <summary className="cursor-pointer px-3.5 py-2.5 font-medium text-zinc-600">
            {skipped.length} dòng bỏ qua — xem lý do
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3.5 pb-2">
            {skipped.slice(0, MAX_LISTED).map((d, i) => (
              <li
                key={`${d.rowNumber ?? ""}-${i}`}
                className="border-t border-zinc-100 py-1 text-zinc-500"
              >
                dòng {d.rowNumber ?? "?"} · {d.shortcode ?? d.sku ?? ""} — {d.reason ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      <ImportActions>
        <Button variant="ghost" leftIcon={<History className="h-4 w-4" />} onClick={viewHistory}>
          Xem lịch sử
        </Button>
        <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={onAgain}>
          Nhập file khác
        </Button>
        <Button onClick={onClose}>Xong</Button>
      </ImportActions>
    </div>
  );
}
