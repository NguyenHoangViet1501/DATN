"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { FileUp, RefreshCw } from "lucide-react";
import { FileField } from "@/components/import/FileField";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportRunning,
  ImportStatGrid,
} from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useSaleReportImportJob,
  useSubmitSaleReportImport,
} from "@/features/revenue/hooks/use-sale-report-import";

interface Props {
  open: boolean;
  onClose: () => void;
}

type SaleReportJob = NonNullable<ReturnType<typeof useSaleReportImportJob>["data"]>;

/** Nhập file Sale report (+ payment_history tuỳ chọn) cho đối soát doanh thu: upload → job nền → kết quả. */
export function ImportSaleReportDialog({ open, onClose }: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [paymentFile, setPaymentFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitSaleReportImport();
  const job = useSaleReportImportJob(jobId).data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Nhập xong → làm mới danh sách lịch sử nhập.
  useEffect(() => {
    if (job?.status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["sale-report-import-history"] });
    }
  }, [job?.status, queryClient]);

  const reset = () => {
    setFile(null);
    setPaymentFile(null);
    setJobId(null);
    submit.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (file) {
      submit.mutate({ file, paymentFile }, { onSuccess: (j) => setJobId(j.jobId) });
    }
  };

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={running}
      title="Nhập Sale report"
      description="Nạp dữ liệu bán hàng để đối soát doanh thu."
      icon={<FileUp className="h-4 w-4" />}
    >
      {!jobId ? (
        <div className="flex flex-col gap-4">
          <ImportIntro
            description={
              <>
                Hệ thống nạp nền theo từng line-item, doanh thu tính theo <b>payment_date</b>. Kèm
                file <b>payment_history</b> (cột Order ID, Amount, State) thì đối chiếu thêm số tiền
                buyer đã thanh toán thực tế của từng đơn.
              </>
            }
          />
          <FileField
            label="Tệp Sale report"
            required
            file={file}
            onChange={setFile}
            disabled={submit.isPending}
          />
          <FileField
            label="Tệp payment_history"
            hint="Tùy chọn"
            file={paymentFile}
            onChange={setPaymentFile}
            disabled={submit.isPending}
          />
          {submit.isError ? (
            <ImportBanner tone="error">{authErrorMessage(submit.error)}</ImportBanner>
          ) : null}
          <ImportActions>
            <Button variant="outline" onClick={close}>
              Huỷ
            </Button>
            <Button onClick={start} loading={submit.isPending} disabled={!file}>
              Tải lên &amp; nhập
            </Button>
          </ImportActions>
        </div>
      ) : running || !job ? (
        <ImportRunning message="Đang nạp Sale report..." />
      ) : job.status === "FAILED" ? (
        <div className="flex flex-col gap-4">
          <ImportBanner tone="error">
            Nhập thất bại: {job.errorMessage ?? "Lỗi không rõ"}
          </ImportBanner>
          <ImportActions>
            <Button variant="outline" onClick={reset}>
              Thử file khác
            </Button>
            <Button onClick={close}>Đóng</Button>
          </ImportActions>
        </div>
      ) : (
        <ResultSummary job={job} onAgain={reset} onClose={close} />
      )}
    </Modal>
  );
}

function ResultSummary({
  job,
  onAgain,
  onClose,
}: {
  job: SaleReportJob;
  onAgain: () => void;
  onClose: () => void;
}) {
  return (
    <div className="flex flex-col gap-4">
      <ImportBanner tone="success">
        Nhập thành công file <b>{job.sourceFile}</b>.
      </ImportBanner>
      <ImportStatGrid
        stats={[
          { label: "Dòng xử lý", value: job.rowsTotal },
          { label: "Dòng đã lưu", value: job.rowsImported, tone: "positive" },
          { label: "Dòng bỏ qua", value: job.rowsSkipped, tone: "warning" },
        ]}
      />
      {job.skippedReasons ? (
        <details className="rounded-lg border border-zinc-200 text-xs">
          <summary className="cursor-pointer px-3 py-2 font-medium text-zinc-600">
            Lý do các dòng bị bỏ qua
          </summary>
          <pre className="max-h-40 overflow-y-auto whitespace-pre-wrap px-3 pb-2 text-zinc-500">
            {job.skippedReasons}
          </pre>
        </details>
      ) : null}
      <ImportActions>
        <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={onAgain}>
          Nhập file khác
        </Button>
        <Button onClick={onClose}>Xong</Button>
      </ImportActions>
    </div>
  );
}
