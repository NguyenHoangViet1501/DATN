import { AccountPanel } from "@/components/account/AccountPanel";

export default function AccountsPage() {
  return (
    <div className="flex flex-col gap-5">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Quản lý Tài khoản</h1>
        <p className="mt-1 text-sm text-zinc-500">
          Xem thông tin tài khoản cá nhân, thông tin bảo mật và đổi mật khẩu.
        </p>
      </div>
      <AccountPanel />
    </div>
  );
}
