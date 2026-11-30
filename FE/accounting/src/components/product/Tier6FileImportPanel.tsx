"use client";

import { useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import { FileDropzone } from "@/components/import/FileDropzone";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportStatGrid,
} from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useSubmitTier6Import } from "@/features/product/hooks/use-price-import";
import { downloadTier6ImportTemplate } from "@/features/product/lib/tier6-import-template";

interface Props {
  onClose: () => void;
  /** Báo lên dialog cha khi đang nạp → cha khoá nút đóng và không cho đổi tab. */
  onRunningChange: (running: boolean) => void;
}

const REQUIRED_COLUMNS = ["S_SKU", "TIER_6_PRICE"] as const;

/**
 * Nạp giá Tier 6 từ file CSV (cột S_SKU + TIER_6_PRICE). ĐỒNG BỘ: trả thống kê ngay, không tạo job
 * nền. Chỉ upsert bậc Tier 6 theo SKU, không xoá gì.
 */
export function Tier6FileImportPanel({ onClose, onRunningChange }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const submit = useSubmitTier6Import();
  const result = submit.data;

  useEffect(() => {
    onRunningChange(submit.isPending);
  }, [submit.isPending, onRunningChange]);

  const reset = () => {
    setFile(null);
    submit.reset();
  };
  const start = () => {
    if (file) {
      submit.mutate(file);
    }
  };

  if (result) {
    return (
      <div className="flex flex-col gap-4">
        <ImportBanner tone="success">Đã nạp giá Tier 6 từ file xong.</ImportBanner>
        <ImportStatGrid
          stats={[
            { label: "Dòng đọc được", value: result.rowsTotal },
            { label: "Variant gán giá", value: result.variantsPriced, tone: "positive" },
            { label: "Dòng bỏ qua (thiếu SKU/giá)", value: result.rowsSkipped, tone: "warning" },
            { label: "SKU không khớp variant", value: result.skuNotFound, tone: "warning" },
          ]}
        />
        <ImportActions>
          <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={reset}>
            Nhập file khác
          </Button>
          <Button onClick={onClose}>Xong</Button>
        </ImportActions>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <ImportIntro
        description={
          <>
            Nạp giá <b>Tier 6</b> (nguồn giá xưởng) theo SKU. Chỉ ghi đè bậc Tier 6, không đụng các
            tier khác. SKU có ở nhiều location sẽ được gán cùng một giá.
          </>
        }
        columns={REQUIRED_COLUMNS}
        onDownloadTemplate={downloadTier6ImportTemplate}
      />
      <FileDropzone file={file} onChange={setFile} disabled={submit.isPending} />
      {submit.isError ? (
        <ImportBanner tone="error">{authErrorMessage(submit.error)}</ImportBanner>
      ) : null}
      <ImportActions>
        <Button variant="outline" onClick={onClose}>
          Huỷ
        </Button>
        <Button onClick={start} loading={submit.isPending} disabled={!file}>
          Tải lên &amp; nạp giá
        </Button>
      </ImportActions>
    </div>
  );
}
