"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { Controller, useForm, useWatch } from "react-hook-form";
import { Button } from "@/components/ui/Button";
import { PasswordField } from "@/components/ui/PasswordField";
import { TextField } from "@/components/ui/TextField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useRegister } from "@/features/auth/hooks/use-auth";
import { PASSWORD_RULES, registerSchema, type RegisterInput } from "@/features/auth/schemas/auth-schema";

export default function RegisterPage() {
  const {
    control,
    handleSubmit,
    formState: { isValid },
  } = useForm<RegisterInput>({
    resolver: zodResolver(registerSchema),
    mode: "onTouched",
    defaultValues: { displayName: "", email: "", password: "", confirmPassword: "" },
  });
  const mutation = useRegister();

  // useWatch để cập nhật checklist live theo từng ký tự.
  const password = useWatch({ control, name: "password" });

  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-bold text-brand-navy">Đăng ký</h1>
        <p className="mt-1 text-sm text-zinc-500">Tạo tài khoản mới.</p>
      </div>

      <form
        className="flex flex-col gap-4"
        onSubmit={handleSubmit((values) => mutation.mutate(values))}
        noValidate
      >
        <Controller
          control={control}
          name="displayName"
          render={({ field, fieldState }) => (
            <TextField
              label="Tên hiển thị"
              id="displayName"
              autoComplete="name"
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />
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
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />

        <div className="flex flex-col gap-2">
          <Controller
            control={control}
            name="password"
            render={({ field }) => (
              <PasswordField
                label="Mật khẩu"
                id="password"
                autoComplete="new-password"
                {...field}
              />
            )}
          />
          {/* Checklist live theo từng ký tự — khớp validation BE */}
          <ul className="flex flex-col gap-1">
            {PASSWORD_RULES.map((rule) => {
              const ok = rule.test(password);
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
          name="confirmPassword"
          render={({ field, fieldState }) => (
            <PasswordField
              label="Xác nhận mật khẩu"
              id="confirmPassword"
              autoComplete="new-password"
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />

        {mutation.isError ? (
          <p className="text-sm text-red-600">{authErrorMessage(mutation.error)}</p>
        ) : null}

        <Button type="submit" loading={mutation.isPending} disabled={!isValid}>
          Đăng ký
        </Button>
      </form>

      <p className="text-center text-sm text-zinc-600">
        Đã có tài khoản?{" "}
        <Link href="/login" className="font-medium text-brand hover:underline">
          Đăng nhập
        </Link>
      </p>
    </div>
  );
}
