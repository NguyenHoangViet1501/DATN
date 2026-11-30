"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm } from "react-hook-form";
import { Mail } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/PasswordField";
import { TextField } from "@/components/ui/TextField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useLogin } from "@/features/auth/hooks/use-auth";
import { loginSchema, type LoginInput } from "@/features/auth/schemas/auth-schema";

export default function LoginPage() {
  const {
    control,
    handleSubmit,
    formState: { isValid },
  } = useForm<LoginInput>({
    resolver: zodResolver(loginSchema),
    mode: "onTouched",
    defaultValues: { email: "", password: "" },
  });
  const mutation = useLogin();

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-bold text-brand-navy">Đăng nhập</h1>
        <p className="mt-1 text-sm text-zinc-500">Đăng nhập để vào hệ thống đối soát.</p>
      </div>

      <form
        className="flex flex-col gap-4"
        onSubmit={handleSubmit((values) => mutation.mutate(values))}
        noValidate
      >
        <Controller
          control={control}
          name="email"
          render={({ field, fieldState }) => (
            <TextField
              label="Email"
              id="email"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              icon={<Mail />}
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />
        <Controller
          control={control}
          name="password"
          render={({ field, fieldState }) => (
            <PasswordField
              label="Mật khẩu"
              id="password"
              autoComplete="current-password"
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />

        {mutation.isError ? (
          <p className="text-sm text-red-600">{authErrorMessage(mutation.error)}</p>
        ) : null}

        <Button type="submit" loading={mutation.isPending} disabled={!isValid}>
          Đăng nhập
        </Button>
      </form>

      {/* Không mời tự đăng ký: tài khoản do quản trị viên tạo ở màn hình Danh sách tài khoản
          (POST /api/v1/users). BE không còn endpoint tự đăng ký nào. */}
      <p className="text-center text-sm text-zinc-600">
        Chưa có tài khoản? Liên hệ quản trị viên để được cấp.
      </p>
    </div>
  );
}
