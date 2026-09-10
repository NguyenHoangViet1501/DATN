import type { ComponentType } from "react";
import type { LucideProps } from "lucide-react";
import { hasRole, type Role } from "@/features/auth/schemas/auth-schema";
import {
  UserCog,
  Building2,
  Users,
  Package,
  Percent,
  TrendingUp,
  DollarSign,
  Calculator,
} from "lucide-react";

/**
 * Mục điều hướng sidebar. Có thể là link đơn (href) hoặc nhóm có dropdown (children).
 *
 * {@link NavLeaf.requiresRole} chỉ ẩn mục khỏi menu cho gọn mắt — KHÔNG phải lớp bảo mật. Người
 * dùng vẫn gõ thẳng URL được, nên trang đích phải tự kiểm tra quyền, và BE mới là nơi quyết định
 * (SecurityConfig chặn /api/v1/users cho ADMIN).
 */
export interface NavLeaf {
  readonly label: string;
  readonly href: string;
  readonly requiresRole?: Role;
}

export interface NavItem {
  readonly label: string;
  readonly icon?: ComponentType<LucideProps>;
  readonly href?: string;
  readonly requiresRole?: Role;
  readonly children?: readonly NavLeaf[];
}

export const NAV_ITEMS: readonly NavItem[] = [
  {
    label: "Quản lý tài khoản",
    icon: UserCog,
    children: [
      { label: "Tài khoản", href: "/dashboard/accounts" },
      { label: "Danh sách tài khoản", href: "/dashboard/accounts/users", requiresRole: "ADMIN" },
      { label: "Đổi mật khẩu", href: "/dashboard/accounts/change-password" },
    ],
  },
  {
    label: "Quản lý xưởng",
    icon: Building2,
    children: [{ label: "Danh sách xưởng", href: "/dashboard/workshops" }],
  },
  {
    label: "Quản lý seller",
    icon: Users,
    children: [{ label: "Danh sách seller", href: "/dashboard/sellers" }],
  },
  {
    label: "Quản lý sản phẩm",
    icon: Package,
    children: [
      { label: "Danh sách sản phẩm", href: "/dashboard/products" },
      {
        label: "Lịch sử import",
        href: "/dashboard/products/import-history",
        requiresRole: "ADMIN",
      },
      {
        label: "Lịch sử update sản phẩm",
        href: "/dashboard/products/update-history",
        requiresRole: "ADMIN",
      },
    ],
  },
  {
    label: "Quản lý tax",
    icon: Percent,
    children: [
      { label: "Thuế EU (IOSS)", href: "/dashboard/tax/eu" },
      { label: "Danh sách seller miễn VAT", href: "/dashboard/tax/vat-exempt" },
      { label: "Quản lý thuế nhập khẩu", href: "/dashboard/tax/import-tax" },
    ],
  },
  {
    label: "Sale report",
    icon: TrendingUp,
    children: [{ label: "Xem theo ngày", href: "/dashboard/sale-report" }],
  },
  {
    label: "Đối soát doanh thu",
    icon: DollarSign,
    children: [{ label: "Tự tính theo bảng giá", href: "/dashboard/revenue/import-report" }],
  },
  {
    label: "Đối soát giá vốn",
    icon: Calculator,
    children: [
      // "Import report" (/dashboard/cost/import-report) ĐÃ ẨN khỏi menu cho MỌI vai trò theo yêu
      // cầu 2026-09-10 — nằm ngoài phạm vi đồ án. Trang và API phía BE vẫn còn nguyên, chỉ không
      // còn đường vào từ giao diện.
      { label: "Tự tính theo bảng giá", href: "/dashboard/cost/self-recon" },
    ],
  },
];

/**
 * Lọc menu theo vai trò của người đang đăng nhập.
 *
 * Nhóm mà mọi mục con đều bị ẩn thì ẩn luôn cả nhóm — để lại một nhóm bấm vào không có gì bên trong
 * còn khó hiểu hơn là không hiện.
 */
export function visibleNavItems(user: { roles: string[] } | null): NavItem[] {
  const canSee = (item: { requiresRole?: Role }) =>
    item.requiresRole === undefined || hasRole(user, item.requiresRole);

  return NAV_ITEMS.flatMap((item) => {
    if (!item.children) {
      return canSee(item) ? [item] : [];
    }
    const children = item.children.filter(canSee);
    if (children.length === 0) {
      return [];
    }
    return [{ ...item, children }];
  });
}
