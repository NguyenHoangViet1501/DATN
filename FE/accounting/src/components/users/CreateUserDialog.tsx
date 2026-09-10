"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm } from "react-hook-form";
import { PasswordField } from "@/components/ui/PasswordField";
import { TextField } from "@/components/ui/TextField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useCreateUser } from "@/features/users/hooks/use-users";
import {
  ASSIGNABLE_ROLES,
  createUserSchema,
  type CreateUserInput,
} from "@/features/users/schemas/user-schema";
import { UserFormDialog } from "./UserFormDialog";

/**
 * Tạo tài khoản (thay cho trang tự đăng ký đã bỏ — theo use_case_spec đây là use case của Admin).
 *
 * Bắt buộc chọn vai trò: tài khoản chỉ có USER thì đăng nhập được nhưng không dùng được chức năng
 * nào, nên để mặc định im lặng sẽ tạo ra tài khoản vô dụng mà người tạo không biết.
 */
export function CreateUserDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const mutation = useCreateUser();
  const {
    control,
    handleSubmit,
    reset,
    formState: { isValid },
  } = useForm<CreateUserInput>({
    resolver: zodResolver(createUserSchema),
    mode: "onTouched",
    defaultValues: {
      displayName: "",
      email: "",
      role: "USER",
      password: "",
      confirmPassword: "",
    },
  });

  const close = () => {
    reset();
    mutation.reset();
    onClose();
  };

  const submit = handleSubmit((values) => {
    mutation.mutate(
      {
        email: values.email,
        password: values.password,
        displayName: values.displayName,
        role: values.role,
      },
      { onSuccess: close },
    );
  });

  return (
    <UserFormDialog
      open={open}
      title="Tạo tài khoản"
      description="Tài khoản mới đăng nhập được ngay bằng mật khẩu bạn đặt ở đây."
      submitLabel="Tạo tài khoản"
      loading={mutation.isPending}
      canSubmit={isValid}
      errorMessage={mutation.isError ? authErrorMessage(mutation.error) : null}
      onSubmit={submit}
      onClose={close}
    >
      <Controller
        control={control}
        name="displayName"
        render={({ field, fieldState }) => (
          <TextField
            id="create-user-name"
            label="Tên hiển thị"
            autoComplete="off"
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
            id="create-user-email"
            label="Email"
            type="email"
            autoComplete="off"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
      <Controller
        control={control}
        name="role"
        render={({ field }) => (
          <div className="flex flex-col gap-1.5">
            <label htmlFor="create-user-role" className="text-sm font-medium text-brand-navy">
              Vai trò
            </label>
            <select
              id="create-user-role"
              className="rounded-lg border border-zinc-300 px-3 py-2 text-sm text-brand-navy focus:border-brand focus:outline-none focus-visible:ring-2 focus-visible:ring-brand/30"
              {...field}
            >
              {ASSIGNABLE_ROLES.map((r) => (
                <option key={r.value} value={r.value}>
                  {r.label}
                </option>
              ))}
            </select>
            <p className="text-xs text-zinc-500">
              {ASSIGNABLE_ROLES.find((r) => r.value === field.value)?.hint}
            </p>
          </div>
        )}
      />
      <Controller
        control={control}
        name="password"
        render={({ field, fieldState }) => (
          <PasswordField
            id="create-user-password"
            label="Mật khẩu"
            autoComplete="new-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
      <Controller
        control={control}
        name="confirmPassword"
        render={({ field, fieldState }) => (
          <PasswordField
            id="create-user-confirm"
            label="Nhập lại mật khẩu"
            autoComplete="new-password"
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
    </UserFormDialog>
  );
}
