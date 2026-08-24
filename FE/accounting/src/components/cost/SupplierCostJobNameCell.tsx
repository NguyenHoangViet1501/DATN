"use client";

import { Check, Pencil, X } from "lucide-react";
import { useState } from "react";
import { useRenameSupplierCostRecon } from "@/features/supplier-cost/hooks/use-supplier-cost";
import { useToastStore } from "@/stores/toast-store";

/**
 * Ô TÊN của 1 lần đối soát giá vốn tự tính: bấm tên = mở chi tiết, bấm bút chì = sửa tên tại chỗ
 * (Enter lưu, Escape huỷ). Tên rỗng hoặc không đổi → thoát chế độ sửa, không gọi API.
 *
 * <p>Mọi click bên trong đều {@code stopPropagation} vì cả dòng là vùng bấm "mở chi tiết".
 */
export function SupplierCostJobNameCell({
  jobId,
  sourceFile,
  canView,
  onOpenDetail,
}: {
  jobId: string | null;
  sourceFile: string | null;
  canView: boolean;
  onOpenDetail: () => void;
}) {
  const rename = useRenameSupplierCostRecon();
  const showToast = useToastStore((s) => s.show);
  const [editing, setEditing] = useState(false);
  const [nameDraft, setNameDraft] = useState(sourceFile ?? "");

  const startEdit = () => {
    setNameDraft(sourceFile ?? "");
    setEditing(true);
  };

  const saveName = () => {
    const name = nameDraft.trim();
    if (jobId == null || name === "" || name === sourceFile) {
      setEditing(false);
      return;
    }
    rename.mutate(
      { jobId, name },
      {
        onSuccess: () => {
          setEditing(false);
          showToast("Đã đổi tên.", "success");
        },
        onError: () => showToast("Đổi tên thất bại.", "error"),
      },
    );
  };

  if (editing) {
    return (
      <div
        className="flex items-center gap-1.5 flex-1 max-w-md"
        onClick={(e) => e.stopPropagation()}
      >
        <input
          autoFocus
          value={nameDraft}
          onChange={(e) => setNameDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") saveName();
            if (e.key === "Escape") setEditing(false);
          }}
          disabled={rename.isPending}
          aria-label="Tên lần đối soát"
          className="min-w-0 flex-1 rounded-md border border-slate-400 bg-white px-2.5 py-1 text-sm text-zinc-800 focus:outline-none"
        />
        <button
          type="button"
          onClick={saveName}
          disabled={rename.isPending}
          className="shrink-0 rounded-md border border-emerald-300 bg-emerald-50 p-1.5 text-emerald-700 hover:bg-emerald-100 disabled:opacity-40"
          title="Lưu"
        >
          <Check className="h-3.5 w-3.5" />
        </button>
        <button
          type="button"
          onClick={() => setEditing(false)}
          disabled={rename.isPending}
          className="shrink-0 rounded-md border border-zinc-300 bg-white p-1.5 text-zinc-600 hover:bg-zinc-100 disabled:opacity-40"
          title="Huỷ"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      </div>
    );
  }

  return (
    <>
      {/* Nút thật (không chỉ onClick trên thẻ div) để bàn phím + screen reader mở được chi tiết. */}
      <button
        type="button"
        disabled={!canView}
        onClick={(e) => {
          e.stopPropagation();
          onOpenDetail();
        }}
        title={canView ? "Xem chi tiết đối soát" : "Chỉ xem được lần đối soát đã tính xong"}
        className="min-w-0 truncate text-left font-semibold text-brand-navy text-sm hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand disabled:cursor-default disabled:no-underline"
      >
        {sourceFile ?? "(không tên)"}
      </button>
      <button
        type="button"
        onClick={(e) => {
          e.stopPropagation();
          startEdit();
        }}
        title="Đổi tên"
        aria-label="Đổi tên lần đối soát"
        className="shrink-0 rounded p-1 text-zinc-400 hover:bg-zinc-100 hover:text-zinc-700 transition-colors"
      >
        <Pencil className="h-3.5 w-3.5" />
      </button>
    </>
  );
}
