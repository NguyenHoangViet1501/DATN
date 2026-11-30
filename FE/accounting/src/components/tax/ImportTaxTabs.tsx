import { History, Package, Percent } from "lucide-react";

interface ImportTaxTabsProps {
  calcType: "quantity" | "package";
  view: "config" | "history";
  onSelectConfig: (calcType: "quantity" | "package") => void;
  onSelectHistory: () => void;
  /** Có hiện tab "Lịch sử nhập file" hay không — chỉ quản trị viên (BE chặn cả GET /imports). */
  canViewHistory: boolean;
}

/** Segmented Control Tabs với icons cho trang Quản lý Thuế nhập khẩu. */
export function ImportTaxTabs({
  calcType,
  view,
  onSelectConfig,
  onSelectHistory,
  canViewHistory,
}: ImportTaxTabsProps) {
  return (
    <div className="inline-flex flex-wrap items-center gap-1 rounded-xl border border-zinc-200/80 bg-zinc-100/80 p-1 shadow-2xs">
      <button
        type="button"
        onClick={() => onSelectConfig("quantity")}
        className={
          "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
          (view === "config" && calcType === "quantity"
            ? "bg-white text-brand shadow-xs"
            : "text-zinc-600 hover:text-zinc-900")
        }
      >
        <Percent className="h-3.5 w-3.5" />
        <span>Tính theo Quantity (US, WW)</span>
      </button>

      <button
        type="button"
        onClick={() => onSelectConfig("package")}
        className={
          "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
          (view === "config" && calcType === "package"
            ? "bg-white text-brand shadow-xs"
            : "text-zinc-600 hover:text-zinc-900")
        }
      >
        <Package className="h-3.5 w-3.5" />
        <span>Tính theo Package (EU, WW)</span>
      </button>

      {canViewHistory ? (
        <button
          type="button"
          onClick={() => onSelectHistory()}
          className={
            "flex items-center gap-2 rounded-lg px-3.5 py-2 text-xs font-semibold transition-all " +
            (view === "history"
              ? "bg-white text-brand shadow-xs"
              : "text-zinc-600 hover:text-zinc-900")
          }
        >
          <History className="h-3.5 w-3.5" />
          <span>Lịch sử nhập file</span>
        </button>
      ) : null}
    </div>
  );
}
