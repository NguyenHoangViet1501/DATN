import { AccountPanel } from "@/components/account/AccountPanel";

export default function AccountsPage() {
  return (
    <section className="flex flex-col gap-4">
      <h2 className="text-xl font-semibold text-brand-navy">Tài khoản</h2>
      <AccountPanel />
    </section>
  );
}
