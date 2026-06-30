"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { type ReactNode, useEffect, useState } from "react";
import { Button } from "@/components/ui/Button";
import type { PriceSource } from "@/features/product/api/price-import-api";
import { usePriceImportJob, useSubmitPriceImport } from "@/features/product/hooks/use-price-import";
import { authErrorMessage } from "@/features/auth/api/auth-api";

interface Props {
  open: boolean;
  onClose: () => void;
  /** Loại giá chọn sẵn khi mở dialog (tab KM mở sẵn PROMOTION). Mặc định FACTORY. */
  defaultSource?: PriceSource;
}

export function ImportPriceSheetDialog({ open, onClose, defaultSource = "FACTORY" }: Props) {
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [source, setSource] = useState<PriceSource>(defaultSource);
  // Cửa sổ hiệu lực giá xưởng (ISO yyyy-MM-ddTHH:mm, giờ 24h): start bắt buộc, end tùy chọn. KM
  // không dùng.
  const [applyFrom, setApplyFrom] = useState<string>("");
  const [applyTo, setApplyTo] = useState<string>("");
  const [jobId, setJobId] = useState<string | null>(null);

  const isFactory = source === "FACTORY";
  const missingStart = isFactory && !applyFrom;
  // End để 00:00 = BE coi như cuối ngày → so sánh hợp lệ cũng phải dùng cuối ngày, tránh báo lỗi oan.
  const endForCompare = applyTo.endsWith("T00:00") ? `${applyTo.slice(0, 10)}T23:59` : applyTo;
  const invalidRange = isFactory && !!applyTo && !!applyFrom && endForCompare < applyFrom;

  const submit = useSubmitPriceImport();
  const jobQuery = usePriceImportJob(jobId);
  const job = jobQuery.data;
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submit.isPending;

  // Import xong → refresh bảng catalog VÀ chi tiết SKU đang mở (cả 2 key) để hiện giá mới.
  useEffect(() => {
    if (job?.status === "SUCCEEDED") {
      void queryClient.invalidateQueries({ queryKey: ["product-catalog"] });
      void queryClient.invalidateQueries({ queryKey: ["product-variants"] });
    }
  }, [job?.status, queryClient]);

  if (!open) {
    return null;
  }

  const reset = () => {
    setFile(null);
    setSource(defaultSource);
    setApplyFrom("");
    setApplyTo("");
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
    if (!file || missingStart || invalidRange) {
      return;
    }
    // Giá xưởng mới gửi window; KM bỏ qua (đọc cửa sổ từ note trong file như cũ). Bỏ hẳn key khi
    // không có (exactOptionalPropertyTypes không nhận undefined tường minh).
    const vars: { file: File; source: PriceSource; applyFrom?: string; applyTo?: string } = {
      file,
      source,
    };
    if (isFactory) {
      vars.applyFrom = applyFrom;
      if (applyTo) {
        vars.applyTo = applyTo;
      }
    }
    submit.mutate(vars, { onSuccess: (j) => setJobId(j.jobId) });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-lg rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Import bảng giá</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={running}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        {!jobId ? (
          <div className="flex flex-col gap-4">
            <p className="text-sm text-zinc-500">
              Chọn file CSV “Giá bán …” hoặc file khuyến mãi (CTKM). Hệ thống tự nhận tag (location)
              từ file và import nền.
            </p>
            <label className="flex flex-col gap-1 text-sm">
              <span className="font-medium text-zinc-700">Loại giá</span>
              <select
                value={source}
                onChange={(e) => setSource(e.target.value as PriceSource)}
                className="rounded-md border border-zinc-300 px-3 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
              >
                <option value="FACTORY">Giá xưởng</option>
                <option value="PROMOTION">Giá khuyến mãi (CTKM)</option>
              </select>
            </label>
            {isFactory ? (
              <div className="flex flex-col gap-3 rounded-md border border-zinc-200 bg-zinc-50/60 p-3">
                <DateTime24Field
                  label="Ngày bắt đầu áp dụng"
                  required
                  value={applyFrom}
                  onChange={setApplyFrom}
                />
                <DateTime24Field
                  label="Ngày kết thúc (tùy chọn)"
                  value={applyTo}
                  onChange={setApplyTo}
                />
                <p className="text-xs text-zinc-500">
                  Giờ nhập theo định dạng 24h (00–23). Để trống ngày kết thúc = áp dụng vô thời hạn.
                  Ngày kết thúc để giờ 00:00 = hết hiệu lực cuối ngày đó. Đối soát lấy giá theo
                  payment date của đơn.
                </p>
                {invalidRange ? (
                  <p className="text-xs text-red-600">Ngày kết thúc phải sau ngày bắt đầu.</p>
                ) : null}
              </div>
            ) : null}
            <input
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-sm file:mr-3 file:rounded-md file:border-0 file:bg-brand/10 file:px-3 file:py-2 file:text-brand"
            />
            {submit.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(submit.error)}</p>
            ) : null}
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button
                onClick={start}
                loading={submit.isPending}
                disabled={!file || missingStart || invalidRange}
              >
                Tải lên &amp; import
              </Button>
            </div>
          </div>
        ) : running || !job ? (
          <p className="text-sm text-zinc-600">Đang xử lý import... (tự cập nhật)</p>
        ) : job.status === "FAILED" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
              Import thất bại: {job.errorMessage ?? "Lỗi không rõ"}
            </div>
            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={reset}>Thử file khác</SecondaryButton>
              <Button onClick={close}>Đóng</Button>
            </div>
          </div>
        ) : (
          <ResultSummary job={job} onAgain={reset} onClose={close} />
        )}
      </div>
    </div>
  );
}

function ResultSummary({
  job,
  onAgain,
  onClose,
}: {
  job: NonNullable<ReturnType<typeof usePriceImportJob>["data"]>;
  onAgain: () => void;
  onClose: () => void;
}) {
  const router = useRouter();
  const skipped = job.details.filter((d) => d.type === "SKIPPED");
  // Nhánh 3: shortcode chưa có product/variant → KHÔNG tạo, chỉ ghi nhận để tạo thủ công sau.
  const pending = job.details.filter((d) => d.type === "PRODUCT_NOT_CREATED");
  const viewHistory = () => {
    onClose();
    router.push("/dashboard/products/import-history");
  };
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Import thành công file <b>{job.sourceFile}</b>.
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng xử lý" value={job.rowsTotal} />
        <Stat label="Variant gán giá" value={job.variantsPriced} />
        <Stat label="Variant tạo mới" value={job.variantsCreated} />
        <Stat label="Product chưa tồn tại (chưa có variant)" value={pending.length} />
        <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
      </dl>
      {pending.length > 0 ? (
        <details className="rounded-md border border-amber-200 bg-amber-50/40 text-xs">
          <summary className="cursor-pointer px-3 py-2 text-amber-700">
            {pending.length} product chưa tồn tại — cần tạo thủ công (xem chi tiết)
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3 pb-2">
            {pending.slice(0, 100).map((d, i) => (
              <li key={i} className="border-t border-amber-100 py-1 text-zinc-600">
                <code className="text-amber-700">{d.shortcode}</code> — {d.productName ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      {skipped.length > 0 ? (
        <details className="rounded-md border border-zinc-200 text-xs">
          <summary className="cursor-pointer px-3 py-2 text-zinc-600">
            {skipped.length} dòng bỏ qua (xem chi tiết)
          </summary>
          <ul className="max-h-40 overflow-y-auto px-3 pb-2">
            {skipped.slice(0, 100).map((d, i) => (
              <li key={i} className="border-t border-zinc-100 py-1 text-zinc-500">
                dòng {d.rowNumber ?? "?"} · {d.shortcode ?? d.sku ?? ""} — {d.reason ?? ""}
              </li>
            ))}
          </ul>
        </details>
      ) : null}
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={viewHistory}>Xem lịch sử</SecondaryButton>
        <SecondaryButton onClick={onAgain}>Import file khác</SecondaryButton>
        <Button onClick={onClose}>Xong</Button>
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <>
      <dt className="text-zinc-500">{label}</dt>
      <dd className="text-right font-medium text-brand-navy">{value}</dd>
    </>
  );
}

function SecondaryButton({ children, onClick }: { children: ReactNode; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
    >
      {children}
    </button>
  );
}

const HOURS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, "0")); // 00..23
const MINUTES = Array.from({ length: 60 }, (_, i) => String(i).padStart(2, "0")); // 00..59

const TIME_INPUT_CLASS =
  "rounded-md border border-zinc-300 px-2 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand";

/**
 * Ô nhập ngày-giờ ÉP định dạng 24h (không phụ thuộc locale, không AM/PM): lịch (`type=date`) +
 * select Giờ 00–23 + select Phút 00–59. value = ISO `YYYY-MM-DDTHH:mm` ("" nếu chưa chọn ngày). Khi
 * chọn ngày mà chưa đụng giờ → mặc định 00:00.
 */
function DateTime24Field({
  label,
  required = false,
  value,
  onChange,
}: {
  label: string;
  required?: boolean;
  value: string;
  onChange: (v: string) => void;
}) {
  const [datePart = "", timePart = ""] = value ? value.split("T") : [];
  const hh = timePart.slice(0, 2) || "00";
  const mm = timePart.slice(3, 5) || "00";
  const emit = (date: string, hour: string, minute: string) =>
    onChange(date ? `${date}T${hour}:${minute}` : "");

  return (
    <div className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700">
        {label}
        {required ? <span className="text-red-600"> *</span> : null}
      </span>
      <div className="flex items-center gap-2">
        <input
          type="date"
          aria-label={`${label} - ngày`}
          value={datePart}
          onChange={(e) => emit(e.target.value, hh, mm)}
          className={`${TIME_INPUT_CLASS} flex-1`}
        />
        <select
          aria-label={`${label} - giờ`}
          value={hh}
          onChange={(e) => emit(datePart, e.target.value, mm)}
          className={TIME_INPUT_CLASS}
        >
          {HOURS.map((h) => (
            <option key={h} value={h}>
              {h}
            </option>
          ))}
        </select>
        <span className="text-zinc-500">:</span>
        <select
          aria-label={`${label} - phút`}
          value={mm}
          onChange={(e) => emit(datePart, hh, e.target.value)}
          className={TIME_INPUT_CLASS}
        >
          {MINUTES.map((m) => (
            <option key={m} value={m}>
              {m}
            </option>
          ))}
        </select>
        <span className="text-xs text-zinc-400">24h</span>
      </div>
    </div>
  );
}
