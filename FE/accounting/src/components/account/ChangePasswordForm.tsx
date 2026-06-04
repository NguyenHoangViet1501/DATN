"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm, useWatch } from "react-hook-form";
import { Button } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/PasswordField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useChangePassword } from "@/features/auth/hooks/use-auth";
import {
  PASSWORD_RULES,
  changePasswordSchema,
  type ChangePasswordInput,
} from "@/features/auth/schemas/auth-schema";
import { useAuthStore } from "@/stores/auth-store";

/** Form đổi mật khẩu — gọi BE POST /api/v1/auth/change-password (email lấy từ user đang đăng nhập). */
export function ChangePasswordForm() {
  const email = useAuthStore((s) => s.user?.email);
  const {
    control,
    handleSubmit,
    reset,
    formState: { isValid },
  } = useForm<ChangePasswordInput>({
    resolver: zodResolver(changePasswordSchema),
    mode: "onTouched",
    defaultValues: { oldPassword: "", newPassword: "", confirmNewPassword: "" },
  });
  const mutation = useChangePassword();
  const newPassword = useWatch({ control, name: "newPassword" });

  if (!email) {
    return null;
  }

  function onSubmit(values: ChangePasswordInput) {
    mutation.mutate(
      { email: email as string, oldPassword: values.oldPassword, newPassword: values.newPassword },
      { onSuccess: () => reset() },
    );
  }

  return (
    <form className="flex max-w-sm flex-col gap-4" onSubmit={handleSubmit(onSubmit)} noValidate>
      <Controller
        control={control}
        name="oldPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            label="Mật khẩu hiện tại"
            id="oldPassword"
            autoComplete="current-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />

      <div className="flex flex-col gap-2">
        <Controller
          control={control}
          name="newPassword"
          render={({ field }) => (
            <PasswordField
              label="Mật khẩu mới"
              id="newPassword"
              autoComplete="new-password"
              {...field}
            />
          )}
        />
        <ul className="flex flex-col gap-1">
          {PASSWORD_RULES.map((rule) => {
            const ok = rule.test(newPassword);
            return (
              <li
                key={rule.label}
                className={"flex items-center gap-2 text-xs " + (ok ? "text-green-600" : "text-zinc-500")}
              >
                <span aria-hidden>{ok ? "✓" : "○"}</span>
                {rule.label}
              </li>
            );
          })}
        </ul>
      </div>

      <Controller
        control={control}
        name="confirmNewPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            label="Xác nhận mật khẩu mới"
            id="confirmNewPassword"
            autoComplete="new-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />

      {mutation.isError ? (
        <p className="text-sm text-red-600">{authErrorMessage(mutation.error)}</p>
      ) : null}
      {mutation.isSuccess ? <p className="text-sm text-green-600">Đổi mật khẩu thành công.</p> : null}

      <Button type="submit" loading={mutation.isPending} disabled={!isValid}>
        Đổi mật khẩu
      </Button>
    </form>
  );
}
