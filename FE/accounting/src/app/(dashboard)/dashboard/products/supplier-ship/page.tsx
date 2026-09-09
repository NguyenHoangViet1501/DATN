import { ProductTabs } from "@/components/product/ProductTabs";
import { SupplierShipImportButton } from "@/components/product/SupplierShipImportButton";
import { SupplierShipTablePanel } from "@/components/product/SupplierShipTablePanel";

/** Trang GIÁ SHIP TRẢ SUP (tính theo cân): chỉ layout + composition. */
export default function SupplierShipPage() {
  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Giá ship trả sup</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Giá ship xưởng tính theo CÂN của cả kiện: mỗi dòng một nước, mỗi cột một bậc trần cân
            (gram). Chọn xưởng để xem bảng giá của đợt đang áp dụng.
          </p>
        </div>
        <SupplierShipImportButton />
      </div>

      <ProductTabs />

      <SupplierShipTablePanel />
    </div>
  );
}
