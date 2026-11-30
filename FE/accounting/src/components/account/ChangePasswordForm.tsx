"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm, useWatch } from "react-hook-form";
import { CircleAlert, CircleCheck } from "lucide-react";
import { PasswordRuleList } from "@/components/account/PasswordRuleList";
import { Button } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/PasswordField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useChangePassword } from "@/features/auth/hooks/use-auth";
import {
  changePasswordSchema,
  type ChangePasswordInput,
} from "@/features/auth/schemas/auth-schema";

/**
 * Form đổi mật khẩu — POST /api/v1/auth/change-password.
 *
 * KHÔNG gửi email lên: server lấy người đổi từ access token. Client tự khai mình là ai thì
 * endpoint này trở thành đường đổi mật khẩu của người khác.
 *
 * mode "onChange": chỉ báo lỗi khi người dùng đã gõ vào ô — chạm rồi rời ô trống không bị đỏ ngay
 * (nút gửi vẫn khoá tới khi form hợp lệ).
 */
export function ChangePasswordForm() {
  const {
    control,
    handleSubmit,
    reset,
    formState: { isValid },
  } = useForm<ChangePasswordInput>({
    resolver: zodResolver(changePasswordSchema),
    mode: "onChange",
    defaultValues: { oldPassword: "", newPassword: "", confirmNewPassword: "" },
  });
  const mutation = useChangePassword();
  const newPassword = useWatch({ control, name: "newPassword" });

  function onSubmit(values: ChangePasswordInput) {
    mutation.mutate(
      { oldPassword: values.oldPassword, newPassword: values.newPassword },
      { onSuccess: () => reset() },
    );
  }

  return (
    <form className="flex flex-col gap-4" onSubmit={handleSubmit(onSubmit)} noValidate>
      <Controller
        control={control}
        name="oldPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            label="Mật khẩu hiện tại"
            id="oldPassword"
            autoComplete="current-password"
            placeholder="Nhập mật khẩu đang dùng"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />

      <div className="border-t border-zinc-100" />

      <Controller
        control={control}
        name="newPassword"
        render={({ field }) => (
          <PasswordField
            label="Mật khẩu mới"
            id="newPassword"
            autoComplete="new-password"
            placeholder="Nhập mật khẩu mới"
            {...field}
          />
        )}
      />
      <PasswordRuleList password={newPassword} />

      <Controller
        control={control}
        name="confirmNewPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            label="Xác nhận mật khẩu mới"
            id="confirmNewPassword"
            autoComplete="new-password"
            placeholder="Nhập lại mật khẩu mới"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />

      {mutation.isError ? (
        <p
          role="alert"
          className="flex items-center gap-2 rounded-lg bg-red-50 px-3 py-2.5 text-sm text-red-700"
        >
          <CircleAlert className="h-4 w-4 shrink-0" />
          {authErrorMessage(mutation.error)}
        </p>
      ) : null}
      {mutation.isSuccess ? (
        <p
          role="status"
          className="flex items-center gap-2 rounded-lg bg-emerald-50 px-3 py-2.5 text-sm text-emerald-700"
        >
          <CircleCheck className="h-4 w-4 shrink-0" />
          Đổi mật khẩu thành công.
        </p>
      ) : null}

      <div className="flex justify-end pt-1">
        <Button type="submit" loading={mutation.isPending} disabled={!isValid}>
          Đổi mật khẩu
        </Button>
      </div>
    </form>
  );
}
