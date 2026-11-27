import { redirect } from "next/navigation";

/** "Đối soát giá vốn" giờ là nhóm — vào thẳng thẻ con "Tự tính theo bảng giá". */
export default function CostPage() {
  redirect("/dashboard/cost/self-recon");
}
