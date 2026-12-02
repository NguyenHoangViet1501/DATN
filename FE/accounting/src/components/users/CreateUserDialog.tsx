"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm, useWatch } from "react-hook-form";
import { Mail, UserPlus, UserRound } from "lucide-react";
import { PasswordRuleList } from "@/components/account/PasswordRuleList";
import { PasswordField } from "@/components/ui/PasswordField";
import { Select } from "@/components/ui/Select";
import { TextField } from "@/components/ui/TextField";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useEmailAvailability } from "@/features/users/hooks/use-email-availability";
import { useCreateUser } from "@/features/users/hooks/use-users";
import {
  ASSIGNABLE_ROLES,
  createUserSchema,
  type CreateUserInput,
} from "@/features/users/schemas/user-schema";
import { EmailAvailabilityHint } from "./EmailAvailabilityHint";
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
    // Chỉ báo lỗi khi đã gõ vào ô (chạm rồi rời ô trống không bị đỏ ngay).
    mode: "onChange",
    defaultValues: {
      displayName: "",
      email: "",
      role: "USER",
      password: "",
      confirmPassword: "",
    },
  });

  const password = useWatch({ control, name: "password" });
  const email = useWatch({ control, name: "email" });
  // Báo trùng ngay khi gõ, không đợi bấm "Tạo tài khoản". "error" (không hỏi được BE) vẫn cho
  // tạo — BE kiểm tra trùng lại lúc tạo.
  const emailStatus = useEmailAvailability(email);
  const isEmailBlocked = emailStatus === "taken" || emailStatus === "checking";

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
      description="Tài khoản đăng nhập được ngay; email và mật khẩu sẽ được gửi tới hộp thư của người dùng."
      icon={<UserPlus className="h-4 w-4" />}
      submitLabel="Tạo tài khoản"
      loading={mutation.isPending}
      canSubmit={isValid && !isEmailBlocked}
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
            placeholder="Vd: Nguyễn Văn A"
            icon={<UserRound />}
            error={fieldState.error?.message}
            {...field}
          />
        )}
      />
      <Controller
        control={control}
        name="email"
        render={({ field, fieldState }) => (
          <div className="flex flex-col gap-1.5">
            <TextField
              id="create-user-email"
              label="Email"
              type="email"
              autoComplete="off"
              placeholder="ten@congty.com"
              icon={<Mail />}
              error={
                fieldState.error?.message ??
                (emailStatus === "taken" ? "Email này đã có tài khoản" : undefined)
              }
              {...field}
            />
            <EmailAvailabilityHint status={emailStatus} />
          </div>
        )}
      />
      <Controller
        control={control}
        name="role"
        render={({ field }) => (
          <div className="flex flex-col gap-1.5">
            <label htmlFor="create-user-role" className="text-sm font-medium text-zinc-700">
              Vai trò
            </label>
            <Select
              id="create-user-role"
              variant="form"
              value={field.value}
              onChange={field.onChange}
              options={ASSIGNABLE_ROLES}
            />
            <p className="text-xs text-zinc-500">
              {ASSIGNABLE_ROLES.find((r) => r.value === field.value)?.hint}
            </p>
          </div>
        )}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <Controller
          control={control}
          name="password"
          render={({ field }) => (
            <PasswordField
              id="create-user-password"
              label="Mật khẩu"
              autoComplete="new-password"
              placeholder="Mật khẩu mới"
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
              placeholder="Nhập lại"
              error={fieldState.error?.message}
              {...field}
            />
          )}
        />
      </div>
      <PasswordRuleList password={password} />
    </UserFormDialog>
  );
}
