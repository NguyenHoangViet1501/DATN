"use client";

import { usePathname } from "next/navigation";
import { useCostReportImportJob } from "@/features/cost/hooks/use-cost-import";
import { useSaleReportImportJob } from "@/features/revenue/hooks/use-sale-report-import";
import { useSupplierCostJob } from "@/features/supplier-cost/hooks/use-supplier-cost";
import { NAV_ITEMS } from "./nav-items";

const COST_IMPORT_ROOT = "/dashboard/cost/import-report";
const SALE_IMPORT_ROOT = "/dashboard/revenue/import-report";
const SELF_RECON_ROOT = "/dashboard/cost/self-recon";

/**
 * Đường dẫn nhỏ trên nội dung trang, vd: "Quản lý tài khoản › Tài khoản". Suy từ NAV_ITEMS.
 *
 * <p>Riêng trang chi tiết 1 kỳ đối soát (giá vốn: Import report + Tự tính theo bảng giá; doanh
 * thu: Import report) nối thêm TÊN FILE đang xem, vì NAV_ITEMS chỉ biết tới route tĩnh nên
 * breadcrumb dừng ở tên thẻ — mở nhiều kỳ cùng lúc thì không biết đang xem kỳ nào.
 */
export function Breadcrumb() {
  const pathname = usePathname();
  // Dùng ĐÚNG hook mà trang chi tiết đang dùng → chung cache TanStack Query: không thêm request, và
  // đổi tên kỳ xong breadcrumb tự cập nhật (mutation đổi tên đã invalidate query này).
  const costJob = useCostReportImportJob(jobIdFrom(pathname, COST_IMPORT_ROOT));
  const saleJob = useSaleReportImportJob(jobIdFrom(pathname, SALE_IMPORT_ROOT));
  const selfReconJob = useSupplierCostJob(jobIdFrom(pathname, SELF_RECON_ROOT));
  const sourceFile =
    costJob.data?.sourceFile ?? saleJob.data?.sourceFile ?? selfReconJob.data?.sourceFile ?? null;

  const trail = buildTrail(pathname);
  if (trail.length === 0) {
    return null;
  }
  const full = sourceFile ? [...trail, sourceFile] : trail;
  const lastIndex = full.length - 1;
  return (
    <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-sm text-zinc-500">
      {full.map((label, i) => (
        <span key={`${i}-${label}`} className="flex min-w-0 items-center gap-2">
          {i > 0 ? <span aria-hidden>›</span> : null}
          <span
            className={
              i === lastIndex ? "max-w-[28rem] truncate font-medium text-zinc-700" : "shrink-0"
            }
            title={i === lastIndex ? label : undefined}
          >
            {label}
          </span>
        </span>
      ))}
    </nav>
  );
}

/**
 * {@code "/dashboard/cost/import-report/{jobId}"} → jobId. Trả null khi không phải trang chi tiết
 * (danh sách, hoặc route con sâu hơn) để hook không chạy query.
 */
function jobIdFrom(pathname: string, root: string): string | null {
  if (!pathname.startsWith(root + "/")) {
    return null;
  }
  const rest = pathname.slice(root.length + 1);
  return rest.length > 0 && !rest.includes("/") ? rest : null;
}

function buildTrail(pathname: string): string[] {
  if (pathname === "/dashboard") {
    return ["Dashboard"];
  }
  for (const item of NAV_ITEMS) {
    for (const child of item.children ?? []) {
      // Khớp chính xác hoặc route con sâu hơn (vd .../import-report/{jobId}).
      if (child.href === pathname || pathname.startsWith(child.href + "/")) {
        return [item.label, child.label];
      }
    }
    if (item.href === pathname) {
      return [item.label];
    }
  }
  return [];
}
