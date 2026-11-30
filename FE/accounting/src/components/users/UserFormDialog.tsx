"use client";

import { type ReactNode } from "react";
import { CircleAlert } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";

/**
 * Khung popup dùng chung cho các thao tác quản lý tài khoản (tạo tài khoản / đặt lại mật khẩu),
 * dựng trên Modal chung để giống các popup khác trong app.
 *
 * Không cho đóng khi đang gửi request: đóng giữa chừng sẽ khiến người dùng không biết thao tác đã
 * thành công hay chưa.
 */
export function UserFormDialog({
  open,
  title,
  description,
  icon,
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
  icon?: ReactNode;
  submitLabel: string;
  loading?: boolean | undefined;
  canSubmit: boolean;
  errorMessage?: string | null | undefined;
  onSubmit: () => void;
  onClose: () => void;
  children: ReactNode;
}) {
  const close = () => {
    if (!loading) {
      onClose();
    }
  };

  return (
    <Modal
      open={open}
      onClose={close}
      closeDisabled={loading}
      title={title}
      {...(description ? { description } : {})}
      {...(icon ? { icon } : {})}
    >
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
          <p
            role="alert"
            className="flex items-center gap-2 rounded-lg bg-red-50 px-3 py-2.5 text-sm text-red-700"
          >
            <CircleAlert className="h-4 w-4 shrink-0" />
            {errorMessage}
          </p>
        ) : null}

        <div className="flex justify-end gap-2 pt-1">
          <Button type="button" variant="outline" onClick={close} disabled={loading}>
            Huỷ
          </Button>
          <Button type="submit" loading={loading} disabled={!canSubmit}>
            {submitLabel}
          </Button>
        </div>
      </form>
    </Modal>
  );
}
