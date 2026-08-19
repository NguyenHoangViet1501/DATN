"use client";

import { useEffect, useState } from "react";
import { OracleTagCombobox } from "@/components/product/OracleTagCombobox";
import { Tier6PreviewSummary } from "@/components/product/Tier6PreviewSummary";
import {
  SecondaryButton,
  Tier6UpdateJobResult,
} from "@/components/product/Tier6UpdateJobResult";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useOracleTags } from "@/features/product/hooks/use-oracle-product-update";
import { usePriceImportJob } from "@/features/product/hooks/use-price-import";
import {
  usePreviewTier6Oracle,
  useSubmitTier6Oracle,
} from "@/features/product/hooks/use-tier6-oracle";
import type { Tier6DiffPreview } from "@/features/product/schemas/tier6-oracle-schema";

interface Props {
  onClose: () => void;
  /** Báo lên dialog cha khi job đang chạy → cha khoá nút đóng và không cho đổi tab. */
  onRunningChange: (running: boolean) => void;
}

/**
 * Cập nhật giá Tier 6 từ Oracle: chọn phạm vi → BE query Oracle (read-only) và đối chiếu với giá
 * đang lưu → xem trước phần CHÊNH LỆCH → xác nhận thì chạy job nền upsert bậc TIER_6.
 */
export function Tier6OraclePanel({ onClose, onRunningChange }: Props) {
  const [shortcode, setShortcode] = useState("");
  const [tag, setTag] = useState("");
  const [preview, setPreview] = useState<Tier6DiffPreview | null>(null);
  const [jobId, setJobId] = useState<string | null>(null);

  const previewMutation = usePreviewTier6Oracle();
  const submitMutation = useSubmitTier6Oracle();
  const jobQuery = usePriceImportJob(jobId);
  const job = jobQuery.data;

  const tagsQuery = useOracleTags(true);
  const running = job?.status === "PENDING" || job?.status === "RUNNING" || submitMutation.isPending;

  useEffect(() => {
    onRunningChange(running);
  }, [running, onRunningChange]);

  const reset = () => {
    setShortcode("");
    setTag("");
    setPreview(null);
    setJobId(null);
    previewMutation.reset();
    submitMutation.reset();
  };
  const runPreview = () => {
    previewMutation.mutate({ shortcode: shortcode.trim(), tag }, { onSuccess: setPreview });
  };
  const confirm = () => {
    submitMutation.mutate(
      { shortcode: shortcode.trim(), tag },
      { onSuccess: (created) => setJobId(created.jobId) },
    );
  };

  const nothingToApply = preview !== null && preview.changed === 0 && preview.added === 0;

  if (jobId) {
    return <Tier6UpdateJobResult job={job} running={running} onReset={reset} onClose={onClose} />;
  }

  return (
    <div className="flex min-h-0 flex-col gap-4 overflow-y-auto">
      <div className="flex flex-wrap items-end gap-3">
        <label className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-zinc-700">Tag (xưởng)</span>
          <OracleTagCombobox
            tags={tagsQuery.data ?? []}
            value={tag}
            onChange={setTag}
            loading={tagsQuery.isLoading}
            error={tagsQuery.isError ? authErrorMessage(tagsQuery.error) : null}
            allLabel="— Tất cả xưởng —"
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
          disabled={previewMutation.isPending}
          className="rounded-md border border-brand px-3 py-2 text-sm font-medium text-brand hover:bg-brand/10 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {previewMutation.isPending ? "Đang query Oracle..." : "Xem trước"}
        </button>
      </div>

      {previewMutation.isPending ? (
        <p className="text-sm text-zinc-500">
          Bảng giá tier 6 khá lớn (hơn 20.000 dòng) nên bước này có thể mất vài phút.
        </p>
      ) : null}
      {previewMutation.isError ? (
        <p className="text-sm text-red-600">{authErrorMessage(previewMutation.error)}</p>
      ) : null}
      {submitMutation.isError ? (
        <p className="text-sm text-red-600">{authErrorMessage(submitMutation.error)}</p>
      ) : null}

      {preview ? <Tier6PreviewSummary preview={preview} /> : null}

      <div className="flex justify-end gap-2">
        <SecondaryButton onClick={onClose}>Huỷ</SecondaryButton>
        <Button
          onClick={confirm}
          loading={submitMutation.isPending}
          disabled={preview === null || nothingToApply}
        >
          Xác nhận cập nhật
        </Button>
      </div>
    </div>
  );
}
