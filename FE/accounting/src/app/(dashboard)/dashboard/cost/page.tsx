import { redirect } from "next/navigation";

/** "Đối soát giá vốn" giờ là nhóm — vào thẳng thẻ con "Import report". */
export default function CostPage() {
  redirect("/dashboard/cost/import-report");
}
