"use client";

import { useState } from "react";
import { RefreshCw, Upload } from "lucide-react";
import { FileDropzone } from "@/components/import/FileDropzone";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportStatGrid,
} from "@/components/import/ImportFeedback";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useSubmitSellerTierImport } from "@/features/seller/hooks/use-sellers";
import {
  SELLER_TIER_REQUIRED_COLUMNS,
  downloadSellerTierTemplate,
} from "@/features/seller/lib/seller-tier-template";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog nạp file CSV tier seller (có nút tải file mẫu). Đồng bộ: upload → BE cập nhật / thêm mới
 * → trả thống kê ngay; hook tự làm mới danh sách seller.
 */
export function ImportSellerTierDialog({ open, onClose }: Props) {
  const [file, setFile] = useState<File | null>(null);
  const submit = useSubmitSellerTierImport();
  const result = submit.data;

  const reset = () => {
    setFile(null);
    submit.reset();
  };
  const close = () => {
    if (submit.isPending) {
      return;
    }
    reset();
    onClose();
  };
  const start = () => {
    if (file) {
      submit.mutate(file);
    }
  };

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={submit.isPending}
      title="Nhập tier seller"
      description="Cập nhật hoặc thêm mới kỳ tier của seller từ file CSV."
      icon={<Upload className="h-4 w-4" />}
    >
      {result ? (
        <div className="flex flex-col gap-4">
          <ImportBanner tone="success">Đã nạp file tier seller xong.</ImportBanner>
          <ImportStatGrid
            stats={[
              { label: "Dòng đọc được", value: result.rowsTotal },
              { label: "Dòng thêm mới", value: result.rowsInserted, tone: "positive" },
              { label: "Dòng cập nhật", value: result.rowsUpdated, tone: "positive" },
              {
                label: "Dòng bỏ qua (thiếu ID/Tier/lỗi)",
                value: result.rowsSkipped,
                tone: "warning",
              },
            ]}
          />
          <ImportActions>
            <Button variant="outline" leftIcon={<RefreshCw className="h-4 w-4" />} onClick={reset}>
              Nhập file khác
            </Button>
            <Button onClick={close}>Xong</Button>
          </ImportActions>
        </div>
      ) : (
        <div className="flex flex-col gap-4">
          <ImportIntro
            description={
              <>
                Mỗi dòng là 1 kỳ tier của seller. Cột mã seller nhận <b>S_USER_ID</b> hoặc{" "}
                <b>S_ID</b>; cột hết hạn nhận <b>D_EXPIRE</b> hoặc <b>D_UPDATE</b> (để trống = không
                hết hạn). Có thêm <b>S_NAME</b>, <b>S_EMAIL</b> thì cập nhật luôn thông tin seller.
              </>
            }
            columns={SELLER_TIER_REQUIRED_COLUMNS}
            onDownloadTemplate={downloadSellerTierTemplate}
          />
          <FileDropzone file={file} onChange={setFile} disabled={submit.isPending} />
          {submit.isError ? (
            <ImportBanner tone="error">{authErrorMessage(submit.error)}</ImportBanner>
          ) : null}
          <ImportActions>
            <Button variant="outline" onClick={close}>
              Huỷ
            </Button>
            <Button onClick={start} loading={submit.isPending} disabled={!file}>
              Tải lên &amp; cập nhật
            </Button>
          </ImportActions>
        </div>
      )}
    </Modal>
  );
}
