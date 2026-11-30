"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Calculator } from "lucide-react";
import { SupplierCostReconResult } from "@/components/cost/SupplierCostReconResult";
import { FileField } from "@/components/import/FileField";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportRunning,
} from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import {
  useSubmitSupplierCostRecon,
  useSupplierCostJob,
} from "@/features/supplier-cost/hooks/use-supplier-cost";

/** Cả Sale report lẫn file invoice xưởng đều nhận CSV hoặc Excel (giữ như bản cũ). */
const FILE_ACCEPT = ".csv,.xlsx";

/**
 * Tạo 1 lần đối soát giá vốn TỰ TÍNH: Sale report (bắt buộc) + file invoice xưởng (tuỳ chọn, áp
 * luôn sau khi tính). Upload → job nền → kết quả, mở chi tiết để xem chênh lệch.
 */
export function SupplierCostReconDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [workshopFile, setWorkshopFile] = useState<File | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const submit = useSubmitSupplierCostRecon();
  const job = useSupplierCostJob(jobId).data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Tính xong → làm mới danh sách lịch sử đối soát.
  useEffect(() => {
    if (job?.status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["supplier-cost-jobs"] });
    }
  }, [job?.status, queryClient]);

  /** Dọn state (component không unmount) — mở lại là form trắng. */
  const reset = () => {
    setFile(null);
    setWorkshopFile(null);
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
    if (!file) {
      return;
    }
    const vars: { file: File; workshopFile?: File } = { file };
    if (workshopFile) {
      vars.workshopFile = workshopFile;
    }
    submit.mutate(vars, { onSuccess: (j) => setJobId(j.jobId) });
  };
  const openDetail = () => {
    if (job?.jobId) {
      const target = `/dashboard/cost/self-recon/${job.jobId}`;
      close();
      router.push(target);
    }
  };

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={running}
      title="Đối soát giá vốn"
      description="Tự tính tiền phải trả xưởng từ Sale report và so với invoice xưởng."
      icon={<Calculator className="h-4 w-4" />}
    >
      {!jobId ? (
        <div className="flex flex-col gap-4">
          <ImportIntro
            description={
              <>
                Giá vốn tính theo <b>bảng giá trả sup</b> hiệu lực ở payment date của từng đơn, rồi
                so tổng theo package với file invoice xưởng (khớp theo <b>PackageID</b>). Chưa có
                file xưởng thì có thể áp sau trong trang chi tiết.
              </>
            }
          />
          <FileField
            label="Tệp Sale report"
            required
            accept={FILE_ACCEPT}
            file={file}
            onChange={setFile}
            disabled={submit.isPending}
          />
          <FileField
            label="Tệp invoice xưởng (theo mẫu)"
            hint="Tùy chọn"
            accept={FILE_ACCEPT}
            file={workshopFile}
            onChange={setWorkshopFile}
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
              Tải lên &amp; đối soát
            </Button>
          </ImportActions>
        </div>
      ) : running || !job ? (
        <ImportRunning message="Đang tính giá vốn..." />
      ) : job.status === "FAILED" ? (
        <div className="flex flex-col gap-4">
          <ImportBanner tone="error">
            Đối soát thất bại: {job.errorMessage ?? "Lỗi không rõ"}
          </ImportBanner>
          <ImportActions>
            <Button variant="outline" onClick={reset}>
              Thử file khác
            </Button>
            <Button onClick={close}>Đóng</Button>
          </ImportActions>
        </div>
      ) : (
        <SupplierCostReconResult job={job} onAgain={reset} onOpenDetail={openDetail} />
      )}
    </Modal>
  );
}
