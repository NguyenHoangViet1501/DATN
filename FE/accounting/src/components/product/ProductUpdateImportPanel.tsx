"use client";

import { useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import { FileDropzone } from "@/components/import/FileDropzone";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportRunning,
  ImportStatGrid,
} from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useProductUpdateJob,
  useSubmitProductUpdate,
} from "@/features/product/hooks/use-product-update";
import { downloadProductUpdateTemplate } from "@/features/product/lib/product-update-template";

interface Props {
  onClose: () => void;
  /** Báo lên dialog cha khi đang upload / job đang chạy → cha khoá nút đóng và đổi tab. */
  onRunningChange: (running: boolean) => void;
}

const REQUIRED_COLUMNS = ["PRODUCT_VARIANT_ID", "S_SKU", "S_SHORT_CODE", "LOCATION_ID"] as const;

/**
 * Nhập file master sản phẩm (CSV). Async: upload → BE đối chiếu nền (tạo bản ghi còn thiếu, đổi
 * SKU variant đã có, KHÔNG đụng bảng giá) → poll trạng thái.
 */
export function ProductUpdateImportPanel({ onClose, onRunningChange }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);
  const submit = useSubmitProductUpdate();
  const job = useProductUpdateJob(jobId).data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  useEffect(() => {
    onRunningChange(running);
  }, [running, onRunningChange]);

  const reset = () => {
    setFile(null);
    setJobId(null);
    submit.reset();
  };
  const start = () => {
    if (file) {
      submit.mutate(file, { onSuccess: (j) => setJobId(j.jobId) });
    }
  };

  if (jobId && (running || !job)) {
    return <ImportRunning message="Đang đối chiếu & cập nhật sản phẩm..." />;
  }
  if (jobId && job?.status === "FAILED") {
    return (
      <div className="flex flex-col gap-4">
        <ImportBanner tone="error">
          Cập nhật thất bại: {job.errorMessage ?? "Lỗi không rõ"}
        </ImportBanner>
        <ImportActions>
          <Button variant="outline" onClick={reset}>
            Thử file khác
          </Button>
          <Button onClick={onClose}>Đóng</Button>
        </ImportActions>
      </div>
    );
  }
  if (jobId && job) {
    return (
      <div className="flex flex-col gap-4">
        <ImportBanner tone="success">
          Đã cập nhật xong file <b>{job.sourceFile}</b>.
        </ImportBanner>
        <ImportStatGrid
          stats={[
            { label: "Dòng đọc được", value: job.rowsTotal },
            { label: "Variant đổi SKU", value: job.variantsUpdated, tone: "positive" },
            { label: "Variant tạo mới", value: job.variantsCreated, tone: "positive" },
            { label: "Variant giữ nguyên", value: job.variantsUnchanged },
            { label: "Product tạo mới", value: job.productsCreated, tone: "positive" },
            { label: "Category tạo mới", value: job.categoriesCreated, tone: "positive" },
            { label: "Location tạo mới", value: job.locationsCreated, tone: "positive" },
            { label: "Location cập nhật", value: job.locationsUpdated, tone: "positive" },
            { label: "Dòng bỏ qua", value: job.rowsSkipped, tone: "warning" },
          ]}
        />
        <ImportActions>
          <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={reset}>
            Cập nhật file khác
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
            Nhập file master sản phẩm để đồng bộ danh mục: variant chưa có sẽ được tạo mới, variant
            đã có sẽ đổi sang SKU mới. <b>Không đụng bảng giá.</b>
          </>
        }
        columns={REQUIRED_COLUMNS}
        onDownloadTemplate={downloadProductUpdateTemplate}
      />
      <p className="rounded-lg bg-amber-50 px-3 py-2 text-xs text-amber-800 ring-1 ring-amber-100">
        Nên nhập <b>đủ toàn bộ dòng của cả tag (xưởng)</b>: variant cùng shortcode ở location khác
        cùng tag nhưng không có trong file sẽ bị xoá kèm giá.
      </p>
      <FileDropzone file={file} onChange={setFile} disabled={submit.isPending} />
      {submit.isError ? (
        <ImportBanner tone="error">{authErrorMessage(submit.error)}</ImportBanner>
      ) : null}
      <ImportActions>
        <Button variant="outline" onClick={onClose}>
          Huỷ
        </Button>
        <Button onClick={start} loading={submit.isPending} disabled={!file}>
          Tải lên &amp; cập nhật
        </Button>
      </ImportActions>
    </div>
  );
}
