import { redirect } from "next/navigation";

/** "Đối soát doanh thu" giờ là nhóm — vào thẳng thẻ con "Tự tính theo bảng giá". */
export default function RevenuePage() {
  redirect("/dashboard/revenue/import-report");
}
