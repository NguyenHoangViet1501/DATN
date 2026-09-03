import { SupplierPriceCatalogPanel } from "@/components/product/SupplierPriceCatalogPanel";
import { ProductTabs } from "@/components/product/ProductTabs";

/** Trang BẢNG GIÁ TRẢ SUP: xem giá vốn xưởng theo đợt hiệu lực (chỉ layout + composition). */
export default function SupplierPricePage() {
  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-bold tracking-tight text-brand-navy">Bảng giá trả sup</h1>
        <p className="text-sm text-zinc-500">
          Giá vốn trả cho xưởng (blank price, phí mặt in, dịch vụ thêm, ship) theo từng đợt hiệu
          lực. Chọn “Giá ngày” để xem đợt giá áp dụng vào ngày đó; bấm một dòng để xem SKU chi
          tiết. Lịch sử import và thu hồi nằm ở trang Lịch sử import bảng giá.
        </p>
      </div>

      <ProductTabs />

      <SupplierPriceCatalogPanel />
    </div>
  );
}
