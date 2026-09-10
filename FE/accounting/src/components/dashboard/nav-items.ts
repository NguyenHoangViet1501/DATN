import type { ComponentType } from "react";
import type { LucideProps } from "lucide-react";
import {
  UserCog,
  Building2,
  Users,
  Package,
  Percent,
  TrendingUp,
  DollarSign,
  Calculator,
  Truck,
} from "lucide-react";

/** Mục điều hướng sidebar. Có thể là link đơn (href) hoặc nhóm có dropdown (children). */
export interface NavLeaf {
  readonly label: string;
  readonly href: string;
}

export interface NavItem {
  readonly label: string;
  readonly icon?: ComponentType<LucideProps>;
  readonly href?: string;
  readonly children?: readonly NavLeaf[];
}

export const NAV_ITEMS: readonly NavItem[] = [
  {
    label: "Quản lý tài khoản",
    icon: UserCog,
    children: [
      { label: "Tài khoản", href: "/dashboard/accounts" },
      { label: "Danh sách tài khoản", href: "/dashboard/accounts/users" },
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
      { label: "Lịch sử import", href: "/dashboard/products/import-history" },
      { label: "Lịch sử update sản phẩm", href: "/dashboard/products/update-history" },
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
    children: [{ label: "Import report", href: "/dashboard/revenue/import-report" }],
  },
  {
    label: "Đối soát giá vốn",
    icon: Calculator,
    children: [
      { label: "Import report", href: "/dashboard/cost/import-report" },
      { label: "Tự tính theo bảng giá", href: "/dashboard/cost/self-recon" },
    ],
  },
  {
    label: "Đối soát giá ship (Gori)",
    icon: Truck,
    href: "/dashboard/shipping",
  },
];
