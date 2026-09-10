"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm } from "react-hook-form";
import { PasswordField } from "@/components/ui/PasswordField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import type { AuthUser } from "@/features/auth/schemas/auth-schema";
import { useResetUserPassword } from "@/features/users/hooks/use-users";
import { resetPasswordSchema, type ResetPasswordInput } from "@/features/users/schemas/user-schema";
import { UserFormDialog } from "./UserFormDialog";

/**
 * Quản trị viên đặt lại mật khẩu cho người khác: chỉ nhập 2 lần khớp nhau, KHÔNG cần mật khẩu cũ —
 * đây chính là luồng dùng khi người kia quên mật khẩu.
 *
 * Khác với màn "Đổi mật khẩu" của chính mình (bắt buộc có mật khẩu hiện tại để chứng minh danh
 * tính); ở đây danh tính đã được chứng minh bằng quyền ADMIN.
 */
export function ResetPasswordDialog({
  user,
  onClose,
}: {
  user: AuthUser | null;
  onClose: () => void;
}) {
  const mutation = useResetUserPassword();
  const {
    control,
    handleSubmit,
    reset,
    formState: { isValid },
  } = useForm<ResetPasswordInput>({
    resolver: zodResolver(resetPasswordSchema),
    mode: "onTouched",
    defaultValues: { newPassword: "", confirmNewPassword: "" },
  });

  const close = () => {
    reset();
    mutation.reset();
    onClose();
  };

  const submit = handleSubmit((values) => {
    if (!user) {
      return;
    }
    mutation.mutate({ userId: user.id, newPassword: values.newPassword }, { onSuccess: close });
  });

  return (
    <UserFormDialog
      open={user !== null}
      title="Đổi mật khẩu"
      description={
        user
          ? `Đặt mật khẩu mới cho ${user.displayName ?? user.email}. Người này sẽ bị đăng xuất khỏi mọi thiết bị.`
          : undefined
      }
      submitLabel="Đổi mật khẩu"
      loading={mutation.isPending}
      canSubmit={isValid}
      errorMessage={mutation.isError ? authErrorMessage(mutation.error) : null}
      onSubmit={submit}
      onClose={close}
    >
      <Controller
        control={control}
        name="newPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            id="reset-password-new"
            label="Mật khẩu mới"
            autoComplete="new-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
      <Controller
        control={control}
        name="confirmNewPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            id="reset-password-confirm"
            label="Nhập lại mật khẩu mới"
            autoComplete="new-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
    </UserFormDialog>
  );
}
