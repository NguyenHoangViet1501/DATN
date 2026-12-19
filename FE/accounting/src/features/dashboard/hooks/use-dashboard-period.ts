import { useState } from "react";
import { type PeriodType } from "../schemas/dashboard-schema";

/**
 * Kỳ / khoảng ngày DÙNG CHUNG cho các tab Dashboard: lọc ngày ở tab Doanh thu rồi chuyển sang tab
 * Giá vốn (và ngược lại) vẫn giữ nguyên kỳ đang xem. State nằm ở `DashboardTabs` (cha của các tab)
 * nên không mất khi tab con unmount.
 */
export function useDashboardPeriod() {
  const [period, setPeriod] = useState<PeriodType>("month");
  // Ngày người dùng TỰ nhập (chỉ dùng ở kỳ "custom"). Kỳ nhanh thì lấy khoảng ngày BE đã áp dụng.
  const [customFrom, setCustomFrom] = useState("");
  const [customTo, setCustomTo] = useState("");
  const isCustom = period === "custom";

  const changePeriod = (next: PeriodType) => {
    setPeriod(next);
    if (next !== "custom") {
      setCustomFrom("");
      setCustomTo("");
    }
  };

  // Sửa tay 1 ô ngày → chuyển sang kỳ tuỳ chọn; ô còn lại giữ đúng giá trị đang hiển thị để khoảng
  // ngày không bị hụt một đầu.
  const pickFrom = (date: string, shownTo: string) => {
    setCustomFrom(date);
    setCustomTo((current) => current || shownTo);
    setPeriod("custom");
  };

  const pickTo = (date: string, shownFrom: string) => {
    setCustomTo(date);
    setCustomFrom((current) => current || shownFrom);
    setPeriod("custom");
  };

  return {
    period,
    isCustom,
    customFrom,
    customTo,
    // CHỈ gửi from/to khi người dùng tự chọn ngày. Kỳ nhanh để BE tự suy khoảng — gửi kèm ngày sẽ
    // làm BE hiểu là kỳ tuỳ chọn và đổi cách chia mốc biểu đồ.
    from: isCustom ? customFrom || undefined : undefined,
    to: isCustom ? customTo || undefined : undefined,
    changePeriod,
    pickFrom,
    pickTo,
    reset: () => changePeriod("month"),
  };
}

export type DashboardPeriodState = ReturnType<typeof useDashboardPeriod>;
