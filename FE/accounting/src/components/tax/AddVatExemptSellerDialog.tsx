"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { forwardRef } from "react";
import { useForm } from "react-hook-form";
import { Button } from "@/components/ui/Button";
import { authErrorMessage } from "@/features/auth/api/auth-api";
import { useCreateVatExemptSeller } from "@/features/tax/hooks/use-tax-rates";
import {
  createVatExemptSellerSchema,
  type CreateVatExemptSellerInput,
} from "@/features/tax/schemas/tax-schema";

interface Props {
  open: boolean;
  onClose: () => void;
}

/**
 * Dialog thêm seller miễn VAT thủ công (§2.13 RHF + Zod). Chỉ User ID bắt buộc; BE chặn trùng
 * user_id đang approved (trả 409 → hiện message).
 */
export function AddVatExemptSellerDialog({ open, onClose }: Props) {
  const mutation = useCreateVatExemptSeller();
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isValid },
  } = useForm<CreateVatExemptSellerInput>({
    resolver: zodResolver(createVatExemptSellerSchema),
    mode: "onTouched",
    defaultValues: { userId: "", vatNumber: "", countryCode: "", company: "" },
  });

  if (!open) {
    return null;
  }

  const close = () => {
    if (mutation.isPending) {
      return;
    }
    reset();
    mutation.reset();
    onClose();
  };
  const onSubmit = (values: CreateVatExemptSellerInput) => {
    mutation.mutate(values, {
      onSuccess: () => {
        reset();
        onClose();
      },
    });
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="w-full max-w-md rounded-lg bg-white p-6 shadow-xl">
        <div className="mb-4 flex items-center justify-between">
          <h2 className="text-lg font-bold text-brand-navy">Thêm seller miễn VAT</h2>
          <button
            type="button"
            aria-label="Đóng"
            onClick={close}
            disabled={mutation.isPending}
            className="rounded p-1 text-zinc-500 hover:bg-zinc-100 disabled:opacity-40"
          >
            ✕
          </button>
        </div>

        <form className="flex flex-col gap-3" onSubmit={handleSubmit(onSubmit)} noValidate>
          <Field
            label="User ID"
            required
            error={errors.userId?.message}
            {...register("userId")}
          />
          <Field label="Mã số VAT" {...register("vatNumber")} />
          <Field label="Quốc gia (ISO-2)" {...register("countryCode")} />
          <Field label="Công ty" {...register("company")} />

          {mutation.isError ? (
            <p className="text-sm text-red-600">{authErrorMessage(mutation.error)}</p>
          ) : null}

          <div className="mt-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={close}
              className="rounded-md border border-zinc-300 px-3 py-1.5 text-sm font-medium text-zinc-700 hover:bg-zinc-100"
            >
              Huỷ
            </button>
            <Button type="submit" className="w-auto" loading={mutation.isPending} disabled={!isValid}>
              Thêm
            </Button>
          </div>
        </form>
      </div>
    </div>
  );
}

interface FieldProps extends React.InputHTMLAttributes<HTMLInputElement> {
  label: string;
  required?: boolean;
  error?: string | undefined;
}

/** Ô nhập có label + thông báo lỗi (§2.13 error dưới field). forwardRef cho RHF register. */
const Field = forwardRef<HTMLInputElement, FieldProps>(function Field(
  { label, required = false, error, ...rest },
  ref,
) {
  return (
    <label className="flex flex-col gap-1 text-sm">
      <span className="font-medium text-zinc-700">
        {label}
        {required ? <span className="text-red-500"> *</span> : null}
      </span>
      <input
        ref={ref}
        className="rounded-md border border-zinc-300 px-3 py-2 focus:border-brand focus:outline-none focus:ring-1 focus:ring-brand"
        {...rest}
      />
      {error ? <span className="text-xs text-red-600">{error}</span> : null}
    </label>
  );
});
