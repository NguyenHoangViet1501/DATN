"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { FileDropzone } from "@/components/import/FileDropzone";
import {
  ImportActions,
  ImportBanner,
  ImportIntro,
  ImportRunning,
} from "@/components/import/ImportFeedback";
import { PriceImportResult } from "@/components/product/PriceImportResult";
import { PriceKindPicker, type ImportKind } from "@/components/product/PriceKindPicker";
import { Button } from "@/components/ui/Button";
import { DateTime24Field } from "@/components/ui/DateTime24Field";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import type { PriceSource } from "@/features/product/api/price-import-api";
import { usePriceImportJob, useSubmitPriceImport } from "@/features/product/hooks/use-price-import";
import {
  useSubmitSupplierPriceImport,
  useSupplierImportJob,
} from "@/features/supplier-price/hooks/use-supplier-price-import";

interface Props {
  /** Loại giá chọn sẵn (tab KM mở sẵn PROMOTION, trang giá trả sup mở sẵn SUPPLIER). */
  defaultSource?: ImportKind;
  onClose: () => void;
  /** Báo lên dialog cha khi đang upload / job đang chạy → cha khoá nút đóng và đổi tab. */
  onRunningChange: (running: boolean) => void;
}

/** Form import bảng giá (giá xưởng / khuyến mãi / giá trả sup): upload → job nền → kết quả. */
export function PriceSheetImportPanel({
  defaultSource = "FACTORY",
  onClose,
  onRunningChange,
}: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [source, setSource] = useState<ImportKind>(defaultSource);
  // Cửa sổ hiệu lực (ISO yyyy-MM-ddTHH:mm, giờ 24h): start bắt buộc, end tùy chọn — dùng cho giá
  // xưởng và giá trả sup. KM không dùng (đọc cửa sổ từ note trong file).
  const [applyFrom, setApplyFrom] = useState("");
  const [applyTo, setApplyTo] = useState("");
  const [jobId, setJobId] = useState<string | null>(null);

  const isSupplier = source === "SUPPLIER";
  const needsWindow = source === "FACTORY" || isSupplier;
  const missingStart = needsWindow && !applyFrom;
  // End để 00:00 = BE coi như cuối ngày → so sánh hợp lệ cũng phải dùng cuối ngày, tránh báo lỗi oan.
  const endForCompare = applyTo.endsWith("T00:00") ? `${applyTo.slice(0, 10)}T23:59` : applyTo;
  const invalidRange = needsWindow && !!applyTo && !!applyFrom && endForCompare < applyFrom;

  const submit = useSubmitPriceImport();
  const submitSupplier = useSubmitSupplierPriceImport();
  // Hook phải gọi vô điều kiện (§2.7) → bật/tắt bằng jobId: chỉ 1 trong 2 poll chạy.
  const priceJob = usePriceImportJob(isSupplier ? null : jobId).data;
  const supplierJob = useSupplierImportJob(isSupplier ? jobId : null).data;
  const job = isSupplier ? supplierJob : priceJob;
  const activeSubmit = isSupplier ? submitSupplier : submit;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || activeSubmit.isPending;

  useEffect(() => {
    onRunningChange(running);
  }, [running, onRunningChange]);

  // Import xong → refresh dữ liệu liên quan (giá bán: catalog + SKU đang mở; giá trả sup: lịch sử).
  useEffect(() => {
    if (job?.status !== "SUCCEEDED") {
      return;
    }
    const keys = isSupplier
      ? ["supplier-import-history", "supplier-catalog", "supplier-catalog-variants"]
      : ["product-catalog", "product-variants"];
    keys.forEach((k) => void queryClient.invalidateQueries({ queryKey: [k] }));
  }, [job?.status, isSupplier, queryClient]);

  const reset = () => {
    setFile(null);
    setApplyFrom("");
    setApplyTo("");
    setJobId(null);
    submit.reset();
    submitSupplier.reset();
  };
  const start = () => {
    if (!file || missingStart || invalidRange) {
      return;
    }
    const onSuccess = (j: { jobId: string | null }) => setJobId(j.jobId);
    // Bỏ hẳn key applyTo khi không có (exactOptionalPropertyTypes không nhận undefined tường minh).
    const period = applyTo ? { applyFrom, applyTo } : { applyFrom };
    if (isSupplier) {
      submitSupplier.mutate({ file, ...period }, { onSuccess });
      return;
    }
    const kind: PriceSource = source;
    // Giá xưởng mới gửi cửa sổ hiệu lực; KM bỏ qua (đọc cửa sổ từ note trong file).
    submit.mutate(kind === "FACTORY" ? { file, source: kind, ...period } : { file, source: kind }, {
      onSuccess,
    });
  };

  if (jobId && (running || !job)) {
    return <ImportRunning message="Đang nhập bảng giá..." />;
  }
  if (jobId && job?.status === "FAILED") {
    return (
      <div className="flex flex-col gap-4">
        <ImportBanner tone="error">
          Nhập thất bại: {job.errorMessage ?? "Lỗi không rõ"}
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
    const historyHref = isSupplier
      ? "/dashboard/products/supplier-price"
      : "/dashboard/products/import-history";
    return (
      <PriceImportResult job={job} historyHref={historyHref} onAgain={reset} onClose={onClose} />
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <PriceKindPicker value={source} onChange={setSource} />
      <ImportIntro
        description={
          <>
            {isSupplier
              ? "Chọn file CSV “Bảng giá Dev Vận hành …” của xưởng (giá trả sup)."
              : "Chọn file CSV “Giá bán …” hoặc file khuyến mãi (CTKM)."}{" "}
            Hệ thống tự nhận tag (location) từ file và import nền.
          </>
        }
      />
      {needsWindow ? (
        <div className="flex flex-col gap-3">
          <DateTime24Field
            label="Ngày bắt đầu áp dụng"
            required
            value={applyFrom}
            onChange={setApplyFrom}
          />
          <DateTime24Field label="Ngày kết thúc (tùy chọn)" value={applyTo} onChange={setApplyTo} />
          <p className="text-xs text-zinc-500">
            Giờ 24h. Để trống ngày kết thúc = áp dụng vô thời hạn; giờ 00:00 = hết hiệu lực cuối
            ngày đó.{" "}
            {isSupplier
              ? "Nhập lại cùng ngày bắt đầu sẽ ghi đè đúng đợt giá đó (bản cũ giữ làm lịch sử)."
              : "Đối soát lấy giá theo payment date của đơn."}
          </p>
          {invalidRange ? (
            <p className="text-xs text-red-600">Ngày kết thúc phải sau ngày bắt đầu.</p>
          ) : null}
        </div>
      ) : null}
      <FileDropzone file={file} onChange={setFile} disabled={activeSubmit.isPending} />
      {activeSubmit.isError ? (
        <ImportBanner tone="error">{authErrorMessage(activeSubmit.error)}</ImportBanner>
      ) : null}
      <ImportActions>
        <Button variant="outline" onClick={onClose}>
          Huỷ
        </Button>
        <Button
          onClick={start}
          loading={activeSubmit.isPending}
          disabled={!file || missingStart || invalidRange}
        >
          Tải lên &amp; nhập
        </Button>
      </ImportActions>
    </div>
  );
}
