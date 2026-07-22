/** Mục điều hướng sidebar. Có thể là link đơn (href) hoặc nhóm có dropdown (children). */
export interface NavLeaf {
  readonly label: string;
  readonly href: string;
}

export interface NavItem {
  readonly label: string;
  readonly href?: string;
  readonly children?: readonly NavLeaf[];
}

export const NAV_ITEMS: readonly NavItem[] = [
  {
    label: "Quản lý tài khoản",
    children: [
      { label: "Tài khoản", href: "/dashboard/accounts" },
      { label: "Đổi mật khẩu", href: "/dashboard/accounts/change-password" },
    ],
  },
  {
    label: "Quản lý xưởng",
    children: [{ label: "Danh sách xưởng", href: "/dashboard/workshops" }],
  },
  {
    label: "Quản lý seller",
    children: [{ label: "Danh sách seller", href: "/dashboard/sellers" }],
  },
  {
    label: "Quản lý sản phẩm",
    children: [
      { label: "Danh sách sản phẩm", href: "/dashboard/products" },
      { label: "Lịch sử import", href: "/dashboard/products/import-history" },
      { label: "Lịch sử update sản phẩm", href: "/dashboard/products/update-history" },
    ],
  },
  {
    label: "Quản lý tax",
    children: [
      { label: "Thuế EU (IOSS)", href: "/dashboard/tax/eu" },
      { label: "Thuế US", href: "/dashboard/tax/us" },
      { label: "Danh sách seller miễn VAT", href: "/dashboard/tax/vat-exempt" },
      { label: "Quản lý thuế nhập khẩu", href: "/dashboard/tax/import-tax" },
    ],
  },
  {
    label: "Sale report",
    children: [{ label: "Xem theo ngày", href: "/dashboard/sale-report" }],
  },
  {
    label: "Đối soát doanh thu",
    children: [{ label: "Import report", href: "/dashboard/revenue/import-report" }],
  },
  {
    label: "Đối soát giá vốn",
    children: [{ label: "Import report", href: "/dashboard/cost/import-report" }],
  },
  { label: "Đối soát giá ship (Gori)", href: "/dashboard/shipping" },
];
