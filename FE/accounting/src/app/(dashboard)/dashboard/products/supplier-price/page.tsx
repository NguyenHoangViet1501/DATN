import { SupplierPriceCatalogPanel } from "@/components/product/SupplierPriceCatalogPanel";
import { SupplierPriceImportButton } from "@/components/product/SupplierPriceImportButton";
import { ProductTabs } from "@/components/product/ProductTabs";

/** Trang BẢNG GIÁ TRẢ SUP: xem giá vốn xưởng theo đợt hiệu lực (chỉ layout + composition). */
export default function SupplierPricePage() {
  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Bảng giá trả sup</h1>
          <p className="mt-1 text-sm text-zinc-500">
            Giá vốn trả cho xưởng theo từng đợt hiệu lực. Chọn “Giá ngày” để xem đợt áp dụng, bấm
            một dòng để xem SKU chi tiết.
          </p>
        </div>
        <SupplierPriceImportButton />
      </div>

      <ProductTabs />

      <SupplierPriceCatalogPanel />
    </div>
  );
}
