"use client";

import { Calendar, Filter, RotateCw, Sparkles, X } from "lucide-react";
import { type ReactNode, useMemo } from "react";
import { Button } from "@/components/ui/Button";
import { SearchableSelect, type SearchableSelectOption } from "@/components/ui/SearchableSelect";
import {
  type DashboardFilterOptions,
  type PeriodType,
} from "@/features/dashboard/schemas/dashboard-schema";

interface DashboardPeriodFilterProps {
  period: PeriodType;
  from: string;
  to: string;
  sellerId: string;
  factoryPartner: string;
  /** Seller / Xưởng có dữ liệu thật trong kỳ (BE trả); chưa tải xong → danh sách rỗng. */
  options: DashboardFilterOptions | undefined;
  isLoadingOptions?: boolean | undefined;
  onPeriodChange: (period: PeriodType) => void;
  onFromChange: (date: string) => void;
  onToChange: (date: string) => void;
  onSellerChange: (sellerId: string) => void;
  onFactoryChange: (factory: string) => void;
  onResetFilters: () => void;
  onRefresh: () => void;
  isFetching?: boolean | undefined;
  /** Tiêu đề khu lọc — tab Giá vốn đặt tiêu đề riêng; bỏ trống = tiêu đề tab Doanh thu. */
  title?: string | undefined;
  subtitle?: string | undefined;
  /** Khối điều khiển thêm đặt cuối hàng lọc (vd ô "Chỉ kỳ đã hoàn thành" của tab Giá vốn). */
  extraControls?: ReactNode;
}

export function DashboardPeriodFilter({
  period,
  from,
  to,
  sellerId,
  factoryPartner,
  options,
  isLoadingOptions = false,
  onPeriodChange,
  onFromChange,
  onToChange,
  onSellerChange,
  onFactoryChange,
  onResetFilters,
  onRefresh,
  isFetching = false,
  title = "Tổng quan Đối soát & Doanh thu",
  subtitle = "Biểu đồ thống kê theo Tuần, Tháng, Năm cho Seller, Xưởng sản xuất & Trạng thái đối soát",
  extraControls,
}: DashboardPeriodFilterProps) {
  // 2 ô ngày LUÔN có giá trị (kỳ nhanh cũng hiển thị khoảng của nó), nên "đang lọc" xét theo việc
  // người dùng đã tự chọn ngày (period = custom) hay đã chọn seller/xưởng.
  const hasActiveFilters = period === "custom" || sellerId !== "" || factoryPartner !== "";
  const factoryOptions = options?.factoryPartners ?? [];

  // Gửi lên BE là MÃ seller, nhưng hiển thị kèm email cho dễ nhận ra; gõ tìm được cả 2.
  const sellerSelectOptions = useMemo<SearchableSelectOption[]>(
    () =>
      (options?.sellers ?? []).map((seller) => ({
        value: seller.sellerId,
        label: seller.sellerEmail ? `${seller.sellerId} (${seller.sellerEmail})` : seller.sellerId,
        keywords: seller.sellerEmail,
      })),
    [options],
  );

  // relative z-30 ở thẻ bọc: `backdrop-blur-md` tạo stacking context riêng, nên panel dropdown bên
  // trong dù để z-50 vẫn bị các thẻ KPI (sibling đứng sau) đè lên. Nâng cả thanh lọc lên là đủ.
  return (
    <div className="relative z-30 flex flex-col gap-4 rounded-2xl border border-slate-200/80 bg-white/90 p-4 shadow-sm backdrop-blur-md transition-all sm:p-5">
      {/* Top row: Title + Quick Period Switcher (Tuần / Tháng / Năm) */}
      <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white shadow-md shadow-blue-500/20">
            <Sparkles className="h-5 w-5" />
          </div>
          <div>
            <h1 className="text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">{title}</h1>
            <p className="text-xs text-slate-500 sm:text-sm">{subtitle}</p>
          </div>
        </div>

        {/* Quick Period Switcher Buttons: Tuần | Tháng | Năm */}
        <div className="flex flex-wrap items-center gap-1.5 rounded-xl border border-slate-200 bg-slate-100/70 p-1">
          <button
            type="button"
            onClick={() => onPeriodChange("week")}
            className={
              "rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-all duration-200 " +
              (period === "week"
                ? "bg-white text-blue-700 shadow-sm shadow-blue-500/10 ring-1 ring-slate-200"
                : "text-slate-600 hover:text-slate-900 hover:bg-slate-200/50")
            }
          >
            Theo Tuần
          </button>

          <button
            type="button"
            onClick={() => onPeriodChange("month")}
            className={
              "rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-all duration-200 " +
              (period === "month"
                ? "bg-white text-blue-700 shadow-sm shadow-blue-500/10 ring-1 ring-slate-200"
                : "text-slate-600 hover:text-slate-900 hover:bg-slate-200/50")
            }
          >
            Theo Tháng
          </button>

          <button
            type="button"
            onClick={() => onPeriodChange("year")}
            className={
              "rounded-lg px-3.5 py-1.5 text-xs font-semibold transition-all duration-200 " +
              (period === "year"
                ? "bg-white text-blue-700 shadow-sm shadow-blue-500/10 ring-1 ring-slate-200"
                : "text-slate-600 hover:text-slate-900 hover:bg-slate-200/50")
            }
          >
            Theo Năm
          </button>
        </div>
      </div>

      {/* Bottom row: Filter Controls Bar */}
      <div className="flex flex-wrap items-center gap-3 border-t border-slate-100 pt-3 text-xs">
        <div className="flex items-center gap-1.5 text-slate-500 font-medium">
          <Filter className="h-3.5 w-3.5 text-slate-400" />
          <span>Bộ lọc:</span>
        </div>

        {/* Dynamic Date Pickers */}
        <div className="flex items-center gap-2">
          <div className="relative flex items-center">
            <Calendar className="absolute left-2.5 h-3.5 w-3.5 text-slate-400 pointer-events-none" />
            <input
              type="date"
              value={from}
              onChange={(e) => onFromChange(e.target.value)}
              aria-label="Từ ngày"
              className="rounded-lg border border-slate-200 bg-white py-1.5 pl-8 pr-2.5 text-xs text-slate-800 shadow-2xs hover:border-slate-300 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
          </div>
          <span className="text-slate-400">đến</span>
          <div className="relative flex items-center">
            <Calendar className="absolute left-2.5 h-3.5 w-3.5 text-slate-400 pointer-events-none" />
            <input
              type="date"
              value={to}
              min={from || undefined}
              onChange={(e) => onToChange(e.target.value)}
              aria-label="Đến ngày"
              className="rounded-lg border border-slate-200 bg-white py-1.5 pl-8 pr-2.5 text-xs text-slate-800 shadow-2xs hover:border-slate-300 focus:border-blue-500 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
          </div>
        </div>

        {/* Seller Filter Selector — combobox có ô tìm theo mã seller hoặc email */}
        <SearchableSelect
          value={sellerId}
          onChange={onSellerChange}
          options={sellerSelectOptions}
          allLabel="Tất cả Seller"
          searchPlaceholder="Tìm theo mã seller hoặc email..."
          ariaLabel="Lọc theo Seller"
          loading={isLoadingOptions}
          widthClass="w-64"
        />

        {/* Factory/Workshop Filter Selector */}
        <SearchableSelect
          value={factoryPartner}
          onChange={onFactoryChange}
          options={factoryOptions}
          allLabel="Tất cả Xưởng / Partner"
          searchPlaceholder="Tìm xưởng..."
          ariaLabel="Lọc theo Xưởng"
          loading={isLoadingOptions}
          widthClass="w-52"
        />

        {hasActiveFilters ? (
          <button
            type="button"
            onClick={onResetFilters}
            className="inline-flex items-center gap-1 text-slate-500 hover:text-red-600 font-medium px-2 py-1 rounded-md hover:bg-slate-100 transition-colors"
          >
            <X className="h-3.5 w-3.5" />
            <span>Xóa lọc</span>
          </button>
        ) : null}

        <div className="ml-auto flex items-center gap-2">
          {extraControls}
          <Button
            variant="outline"
            size="sm"
            onClick={onRefresh}
            disabled={isFetching}
            leftIcon={<RotateCw className={`h-3.5 w-3.5 ${isFetching ? "animate-spin" : ""}`} />}
            className="text-xs"
          >
            Làm mới
          </Button>
        </div>
      </div>
    </div>
  );
}
