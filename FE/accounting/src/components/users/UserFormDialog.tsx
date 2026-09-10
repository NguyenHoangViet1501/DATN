"use client";

import { type ReactNode } from "react";
import { X } from "lucide-react";
import { Button } from "@/components/ui/Button";

/**
 * Khung popup dùng chung cho các thao tác quản lý tài khoản.
 *
 * Tách riêng vì hai dialog (tạo tài khoản / đổi mật khẩu) chỉ khác phần thân form — gộp khung ở
 * đây để nút, khoảng cách và hành vi đóng giống hệt nhau.
 *
 * Không cho đóng khi đang gửi request: đóng giữa chừng sẽ khiến người dùng không biết thao tác đã
 * thành công hay chưa.
 */
export function UserFormDialog({
  open,
  title,
  description,
  submitLabel,
  loading = false,
  canSubmit,
  errorMessage,
  onSubmit,
  onClose,
  children,
}: {
  open: boolean;
  title: string;
  description?: string | undefined;
  submitLabel: string;
  loading?: boolean | undefined;
  canSubmit: boolean;
  errorMessage?: string | null | undefined;
  onSubmit: () => void;
  onClose: () => void;
  children: ReactNode;
}) {
  if (!open) {
    return null;
  }

  const close = () => {
    if (!loading) {
      onClose();
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4"
      role="dialog"
      aria-modal="true"
      aria-label={title}
      onMouseDown={(e) => {
        // Chỉ đóng khi bấm đúng vào nền, không đóng khi con trỏ bắt đầu từ trong hộp rồi kéo ra.
        if (e.target === e.currentTarget) {
          close();
        }
      }}
    >
      <div className="w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-start justify-between gap-4">
          <div>
            <h2 className="text-lg font-semibold text-brand-navy">{title}</h2>
            {description ? <p className="mt-1 text-sm text-zinc-500">{description}</p> : null}
          </div>
          <button
            type="button"
            aria-label="Đóng"
            className="rounded-md p-1 text-zinc-400 transition-colors hover:bg-zinc-100 hover:text-zinc-600 disabled:opacity-50"
            disabled={loading}
            onClick={close}
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <form
          className="flex flex-col gap-4"
          noValidate
          onSubmit={(e) => {
            e.preventDefault();
            onSubmit();
          }}
        >
          {children}

          {errorMessage ? (
            <p role="alert" className="text-sm text-red-600">
              {errorMessage}
            </p>
          ) : null}

          <div className="mt-2 flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={close} disabled={loading}>
              Huỷ
            </Button>
            <Button type="submit" loading={loading} disabled={!canSubmit}>
              {submitLabel}
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}
