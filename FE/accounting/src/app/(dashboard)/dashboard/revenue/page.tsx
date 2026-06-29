import { redirect } from "next/navigation";

/** "Đối soát doanh thu" giờ là nhóm — vào thẳng thẻ con "Import report". */
export default function RevenuePage() {
  redirect("/dashboard/revenue/import-report");
}
