import { ChangePasswordForm } from "@/components/account/ChangePasswordForm";

export default function ChangePasswordPage() {
  return (
    <section className="flex flex-col gap-4">
      <h2 className="text-xl font-semibold text-brand-navy">Đổi mật khẩu</h2>
      <div className="max-w-xl rounded-xl border border-zinc-200 bg-white p-6 shadow-sm">
        <ChangePasswordForm />
      </div>
    </section>
  );
}
