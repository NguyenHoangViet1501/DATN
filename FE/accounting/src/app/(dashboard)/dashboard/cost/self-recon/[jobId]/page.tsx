import { SupplierCostReconDetail } from "@/components/cost/SupplierCostReconDetail";

/** Kết quả 1 lần đối soát giá vốn tự tính (chỉ layout + composition — §2.7). */
export default async function SupplierCostReconDetailPage({
  params,
}: {
  params: Promise<{ jobId: string }>;
}) {
  const { jobId } = await params;
  return <SupplierCostReconDetail jobId={jobId} />;
}
