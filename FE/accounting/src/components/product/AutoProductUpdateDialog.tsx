"use client";

import { type ReactNode, useEffect, useMemo, useRef, useState } from "react";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useProductUpdateJob } from "@/features/product/hooks/use-product-update";
import {
  useOracleTags,
  usePreviewOracleProductUpdate,
  useSubmitOracleProductUpdate,
} from "@/features/product/hooks/use-oracle-product-update";
import type { OracleProductPreview } from "@/features/product/schemas/product-oracle-schema";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog "Tự động cập nhật": nhập shortcode + chọn tag (xưởng) → BE query thẳng Oracle (read-only)
 * và hiện kết quả xem trước → bấm xác nhận thì tạo job đối chiếu nền giống nút "Update sản phẩm"
 * (BE query lại Oracle). Thay cho thao tác export CSV từ Oracle rồi upload thủ công.
 */
export function AutoProductUpdateDialog({ open, onClose }: Props) {
  const [shortcode, setShortcode] = useState("");
  const [tag, setTag] = useState("");
  const [preview, setPreview] = useState<OracleProductPreview | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const previewMutation = usePreviewOracleProductUpdate();
  const submitMutation = useSubmitOracleProductUpdate();
  const jobQuery = useProductUpdateJob(jobId);
  const job = jobQuery.data;

  // Tag lấy TỪ ORACLE (tb_partner.s_tag) thay vì DB nội bộ → có cả tag mới chưa lưu ở DB mình.
  const tagsQuery = useOracleTags(open);
  const tags = tagsQuery.data ?? [];

  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submitMutation.isPending;
  // Tag BẮT BUỘC, shortcode TÙY CHỌN: có tag là đủ để xem trước / cập nhật.
  const canPreview = tag !== "";

  if (!open) {
    return null;
  }

  const reset = () => {
    setShortcode("");
    setTag("");
    setPreview(null);
    setJobId(null);
    previewMutation.reset();
    submitMutation.reset();
  };
  const close = () => {
    if (running) {
      return;
    }
    reset();
    onClose();
  };
  const runPreview = () => {
    if (canPreview) {
      previewMutation.mutate(
        { shortcode: shortcode.trim(), tag },
        { onSuccess: setPreview },
      );
    }
  };
  const confirm = () => {
    submitMutation.mutate(
      { shortcode: shortcode.trim(), tag },
      { onSuccess: (j) => setJobId(j.jobId) },
    );
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="flex max-h-[90vh] w-full max-w-6xl flex-col rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Tự động cập nhật sản phẩm</h2>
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

        {jobId ? (
          <JobResult job={job} running={running} onReset={reset} onClose={close} />
        ) : (
          <div className="flex min-h-0 flex-col gap-4">
            <div className="flex flex-wrap items-end gap-3">
              <label className="flex flex-col gap-1 text-sm">
                <span className="font-medium text-zinc-700">
                  Tag (xưởng) <span className="text-red-500">*</span>
                </span>
                <TagCombobox
                  tags={tags}
                  value={tag}
                  onChange={setTag}
                  loading={tagsQuery.isLoading}
                  error={tagsQuery.isError ? authErrorMessage(tagsQuery.error) : null}
                />
              </label>
              <label className="flex flex-col gap-1 text-sm">
                <span className="font-medium text-zinc-700">Shortcode (tùy chọn)</span>
                <input
                  type="text"
                  value={shortcode}
                  onChange={(e) => setShortcode(e.target.value.toUpperCase())}
                  placeholder="Để trống = cả tag"
                  className="rounded-md border border-zinc-300 px-3 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
                />
              </label>
              <button
                type="button"
                onClick={runPreview}
                disabled={!canPreview || previewMutation.isPending}
                className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {previewMutation.isPending ? "Đang query..." : "Xem trước"}
              </button>
            </div>

            {previewMutation.isError ? (
              <p className="text-sm text-red-600">{authErrorMessage(previewMutation.error)}</p>
            ) : null}

            {preview ? <PreviewBlock preview={preview} /> : null}

            <div className="flex justify-end gap-2">
              <SecondaryButton onClick={close}>Huỷ</SecondaryButton>
              <Button
                onClick={confirm}
                loading={submitMutation.isPending}
                disabled={!preview || preview.total === 0}
              >
                Xác nhận cập nhật
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

/** Bảng xem trước kết quả query Oracle (cuộn dọc nếu nhiều dòng). */
function PreviewBlock({ preview }: { preview: OracleProductPreview }) {
  return (
    <div className="flex min-h-0 flex-col gap-2">
      <p className="text-sm text-zinc-600">
        Query được <b>{preview.total}</b> dòng hợp lệ
        {preview.skipped > 0 ? ` (bỏ qua ${preview.skipped} dòng thiếu khoá)` : ""}.
        {preview.truncated ? ` Chỉ hiển thị ${preview.rows.length} dòng đầu.` : ""}
      </p>
      {preview.total === 0 ? (
        <p className="rounded-md bg-amber-50 p-3 text-sm text-amber-700">
          Không có dòng nào khớp tag{" "}
          {"(kèm shortcode nếu có)"}. Kiểm tra lại giá trị nhập.
        </p>
      ) : (
        <div className="max-h-64 overflow-auto rounded-md border border-zinc-200">
          <table className="w-full text-left text-xs">
            <thead className="sticky top-0 bg-zinc-50 text-zinc-500">
              <tr className="whitespace-nowrap">
                <th className="px-2 py-1.5">Danh mục</th>
                <th className="px-2 py-1.5">Sản phẩm</th>
                <th className="px-2 py-1.5">Shortcode</th>
                <th className="px-2 py-1.5">Size</th>
                <th className="px-2 py-1.5">Màu</th>
                <th className="px-2 py-1.5">SKU</th>
                <th className="px-2 py-1.5">Location</th>
              </tr>
            </thead>
            <tbody>
              {preview.rows.map((r) => (
                <tr key={r.variantId} className="border-t border-zinc-100">
                  <td className="px-2 py-1.5">{r.categoryName ?? "—"}</td>
                  <td className="px-2 py-1.5">{r.productName}</td>
                  <td className="px-2 py-1.5">{r.shortcode ?? "—"}</td>
                  <td className="px-2 py-1.5">{r.size}</td>
                  <td className="px-2 py-1.5">{r.color}</td>
                  <td className="px-2 py-1.5 font-medium text-brand-navy">{r.sku}</td>
                  <td className="px-2 py-1.5">{r.locationName ?? r.locationId}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

/** Trạng thái job sau khi xác nhận (poll): đang chạy / lỗi / xong + thống kê. */
function JobResult({
  job,
  running,
  onReset,
  onClose,
}: {
  job: ReturnType<typeof useProductUpdateJob>["data"];
  running: boolean;
  onReset: () => void;
  onClose: () => void;
}) {
  if (running || !job) {
    return <p className="text-sm text-zinc-600">Đang query Oracle &amp; cập nhật...</p>;
  }
  if (job.status === "FAILED") {
    return (
      <div className="flex flex-col gap-3">
        <div className="rounded-md bg-red-50 p-3 text-sm text-red-700">
          Cập nhật thất bại: {job.errorMessage ?? "Lỗi không rõ"}
        </div>
        <div className="flex justify-end gap-2">
          <SecondaryButton onClick={onReset}>Thử lại</SecondaryButton>
          <Button onClick={onClose}>Đóng</Button>
        </div>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-3">
      <div className="rounded-md bg-green-50 p-3 text-sm text-green-700">
        Đã cập nhật xong từ Oracle (<b>{job.sourceFile}</b>).
      </div>
      <dl className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
        <Stat label="Dòng đọc được" value={job.rowsTotal} />
        <Stat label="Variant đổi SKU" value={job.variantsUpdated} />
        <Stat label="Variant tạo mới" value={job.variantsCreated} />
        <Stat label="Variant giữ nguyên" value={job.variantsUnchanged} />
        <Stat label="Product tạo mới" value={job.productsCreated} />
        <Stat label="Category tạo mới" value={job.categoriesCreated} />
        <Stat label="Location tạo mới" value={job.locationsCreated} />
        <Stat label="Location cập nhật" value={job.locationsUpdated} />
        <Stat label="Dòng bỏ qua" value={job.rowsSkipped} />
      </dl>
      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onReset}>Cập nhật tiếp</SecondaryButton>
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

/**
 * Dropdown chọn tag có ô tìm kiếm (combobox): bấm mở panel, gõ để lọc, chọn 1 tag. Đóng khi bấm ra
 * ngoài. Danh sách tag lấy từ Oracle nên có thể có tag mới chưa lưu ở DB nội bộ.
 */
function TagCombobox({
  tags,
  value,
  onChange,
  loading,
  error,
}: {
  tags: readonly string[];
  value: string;
  onChange: (v: string) => void;
  loading: boolean;
  error: string | null;
}) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState("");
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    const onDoc = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener("mousedown", onDoc);
    return () => document.removeEventListener("mousedown", onDoc);
  }, [open]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return q === "" ? tags : tags.filter((t) => t.toLowerCase().includes(q));
  }, [tags, search]);

  const select = (t: string) => {
    onChange(t);
    setOpen(false);
    setSearch("");
  };

  return (
    <div ref={ref} className="relative w-64">
      <button
        type="button"
        onClick={() => setOpen((o) => !o)}
        className="flex w-full items-center justify-between rounded-md border border-zinc-300 px-3 py-2 text-left focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
      >
        <span className={value ? "text-zinc-800" : "text-zinc-400"}>{value || "— Chọn tag —"}</span>
        <span className="text-zinc-400">▾</span>
      </button>
      {open ? (
        <div className="absolute z-10 mt-1 w-full rounded-md border border-zinc-200 bg-white shadow-lg">
          <div className="p-2">
            <input
              type="text"
              autoFocus
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm tag..."
              className="w-full rounded border border-zinc-300 px-2 py-1.5 text-sm focus:border-brand focus:outline-none"
            />
          </div>
          <div className="max-h-56 overflow-auto">
            {loading ? (
              <p className="px-3 py-2 text-sm text-zinc-500">Đang tải tag từ Oracle...</p>
            ) : error ? (
              <p className="px-3 py-2 text-sm text-red-600">{error}</p>
            ) : filtered.length === 0 ? (
              <p className="px-3 py-2 text-sm text-zinc-500">Không có tag khớp.</p>
            ) : (
              filtered.map((t) => (
                <button
                  key={t}
                  type="button"
                  onClick={() => select(t)}
                  className={`block w-full px-3 py-1.5 text-left text-sm hover:bg-brand/10 ${
                    t === value ? "bg-brand/5 font-medium text-brand" : "text-zinc-700"
                  }`}
                >
                  {t}
                </button>
              ))
            )}
          </div>
        </div>
      ) : null}
    </div>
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
