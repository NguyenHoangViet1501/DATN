"use client";

import { useMemo, useState } from "react";
import type { FactorySummary } from "@/features/revenue/schemas/reconciliation-schema";

export function getFactoryGroup(
  partnerName: string | null | undefined,
): "3D_OTHER" | "2D_EU" | "2D_US" {
  if (!partnerName) return "3D_OTHER";
  let name = partnerName.trim().toLowerCase();
  if (name.endsWith(" tts")) {
    name = name.slice(0, -4).trim();
  } else if (name.endsWith("tts")) {
    name = name.slice(0, -3).trim();
  } else if (name.endsWith(" ky")) {
    name = name.slice(0, -3).trim();
  } else if (name.endsWith("ky")) {
    name = name.slice(0, -2).trim();
  }

  const list3D = [
    "champy",
    "canvas champ",
    "leecow leather",
    "leecov leather",
    "xufa",
    "tianlong",
    "printway",
    "tayna",
    "other",
    "orther",
    "forud",
    "hosocorp",
    "tanya",
    "luxurypro",
    "beeful vn",
    "effiprint",
    "effilprint",
  ];

  const listEU = [
    "xprint",
    "print logistics",
    "tshirt and sons",
    "digital on demand eu",
    "beeful uk",
    "textildruck",
    "one print",
    "oneprint",
  ];

  const cleanName = name.replace(/[^a-z0-9]/g, "");

  if (list3D.some((s) => s.replace(/[^a-z0-9]/g, "") === cleanName)) {
    return "3D_OTHER";
  }
  if (listEU.some((s) => s.replace(/[^a-z0-9]/g, "") === cleanName)) {
    return "2D_EU";
  }

  const listAll = [
    "gearment",
    "rvprint",
    "tsc",
    "swift pod",
    "madengine",
    "gearlaunch",
    "beeful",
    "merchfarm",
    "customcat",
    "print logistics us",
    "us print factory",
    "dimona",
    "digital on demand",
    "snapfox",
    "240express",
    "anprints",
    "kataprint",
  ];

  if (listAll.some((s) => s.replace(/[^a-z0-9]/g, "") === cleanName)) {
    return "2D_US";
  }

  return "3D_OTHER";
}

const GROUP_STYLES = {
  "3D_OTHER": {
    label: "3D + Other",
    dotCls: "bg-amber-500",
    textCls: "text-amber-700",
    bgCls: "bg-amber-50/50",
    badgeCls: "bg-amber-50 border-amber-200 text-amber-800",
    barCls: "bg-amber-500",
  },
  "2D_US": {
    label: "2D US",
    dotCls: "bg-blue-500",
    textCls: "text-blue-700",
    bgCls: "bg-blue-50/30",
    badgeCls: "bg-blue-50 border-blue-200 text-blue-800",
    barCls: "bg-blue-500",
  },
  "2D_EU": {
    label: "2D EU",
    dotCls: "bg-indigo-500",
    textCls: "text-indigo-700",
    bgCls: "bg-indigo-50/30",
    badgeCls: "bg-indigo-50 border-indigo-200 text-indigo-800",
    barCls: "bg-indigo-500",
  },
};

export function FactorySummaryTable({ items }: { items: readonly FactorySummary[] }) {
  const [selectedGroup, setSelectedGroup] = useState<"3D_OTHER" | "2D_US" | "2D_EU" | null>(
    "3D_OTHER",
  );

  const data = useMemo(() => {
    let totalQty = 0;
    let totalRev = 0;

    const groups: Record<
      "3D_OTHER" | "2D_US" | "2D_EU",
      {
        id: "3D_OTHER" | "2D_US" | "2D_EU";
        label: string;
        factories: FactorySummary[];
        qty: number;
        rev: number;
      }
    > = {
      "3D_OTHER": { id: "3D_OTHER", label: "3D + Other", factories: [], qty: 0, rev: 0 },
      "2D_US": { id: "2D_US", label: "2D US", factories: [], qty: 0, rev: 0 },
      "2D_EU": { id: "2D_EU", label: "2D EU", factories: [], qty: 0, rev: 0 },
    };

    // Tên sup đã được BE gộp theo tag (TSC+TSC TTS→TSC, mọi MadEngine*→MadEngine) → FE dùng thẳng,
    // KHÔNG gộp lại để 2 báo cáo nhất quán (một nguồn duy nhất ở BE — FactorySupResolver).
    const getStandardizedPartnerName = (pName: string | null | undefined): string =>
      pName ? pName.trim() : "";

    const aggregated: Record<
      string,
      { partnerName: string | null; totalQuantity: number; totalRevenue: number }
    > = {};

    for (const item of items) {
      const stdName = getStandardizedPartnerName(item.partnerName);
      const key = stdName.toLowerCase().replace(/[^a-z0-9]/g, "") || "__null__";

      if (!aggregated[key]) {
        const finalName = stdName || item.partnerName;
        aggregated[key] = {
          partnerName: finalName,
          totalQuantity: 0,
          totalRevenue: 0,
        };
      } else {
        const currentName = aggregated[key].partnerName;
        if (currentName && !currentName.includes(" ") && stdName && stdName.includes(" ")) {
          aggregated[key].partnerName = stdName;
        }
      }

      aggregated[key].totalQuantity += item.totalQuantity ?? 0;
      aggregated[key].totalRevenue += item.totalRevenue ?? 0;

      totalQty += item.totalQuantity ?? 0;
      totalRev += item.totalRevenue ?? 0;
    }

    for (const item of Object.values(aggregated)) {
      const grp = getFactoryGroup(item.partnerName);
      groups[grp].factories.push(item);
      groups[grp].qty += item.totalQuantity;
      groups[grp].rev += item.totalRevenue;
    }

    // Sort factories by revenue desc
    Object.values(groups).forEach((g) => {
      g.factories.sort((a, b) => (b.totalRevenue ?? 0) - (a.totalRevenue ?? 0));
    });

    return { groups, totalQty, totalRev };
  }, [items]);

  const groupList = [data.groups["3D_OTHER"], data.groups["2D_US"], data.groups["2D_EU"]];

  return (
    <div className="flex flex-col gap-6">
      {/* Cards KPI Tổng Hợp */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm transition-all duration-200 hover:shadow-md">
          <span className="text-xs font-semibold uppercase tracking-wider text-zinc-500">
            Tổng Số Lượng (Quantity)
          </span>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold text-brand-navy">
              {data.totalQty.toLocaleString("en-US")}
            </span>
            <span className="text-sm text-zinc-500">pcs</span>
          </div>
        </div>
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm transition-all duration-200 hover:shadow-md">
          <span className="text-xs font-semibold uppercase tracking-wider text-zinc-500">
            Tổng Doanh Thu (Revenue)
          </span>
          <div className="mt-2 flex items-baseline gap-1">
            <span className="text-sm font-semibold text-brand-navy">$</span>
            <span className="text-2xl font-bold text-brand-navy">{fmtNum(data.totalRev)}</span>
          </div>
        </div>
        <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm transition-all duration-200 hover:shadow-md">
          <span className="text-xs font-semibold uppercase tracking-wider text-zinc-500">
            Số Lượng Xưởng
          </span>
          <div className="mt-2 flex items-baseline gap-2">
            <span className="text-2xl font-bold text-brand-navy">{items.length}</span>
            <span className="text-sm text-zinc-500">đang hoạt động</span>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Bảng Tổng Hợp Các Nhóm */}
        <div className="lg:col-span-7">
          <div className="rounded-xl border border-zinc-200 bg-white shadow-sm overflow-hidden">
            <div className="border-b border-zinc-100 bg-zinc-50/50 px-4 py-3.5 flex justify-between items-center">
              <h3 className="font-semibold text-brand-navy">Tóm tắt theo Nhóm xưởng</h3>
              <span className="text-xs text-zinc-500">(Bấm chọn hàng để xem chi tiết xưởng)</span>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="bg-zinc-50 text-zinc-500 font-semibold border-b border-zinc-200">
                    <th className="px-4 py-3">Nhóm xưởng</th>
                    <th className="px-4 py-3 text-right">Số lượng (Qty)</th>
                    <th className="px-4 py-3 text-right">Doanh thu (Revenue)</th>
                    <th className="px-4 py-3 text-center">Tỷ lệ Qty</th>
                    <th className="px-4 py-3 text-center">Tỷ lệ Revenue</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-zinc-100">
                  {groupList.map((g) => {
                    const style = GROUP_STYLES[g.id];
                    const isSelected = selectedGroup === g.id;
                    const qtyPct = data.totalQty > 0 ? (g.qty / data.totalQty) * 100 : 0;
                    const revPct = data.totalRev > 0 ? (g.rev / data.totalRev) * 100 : 0;

                    return (
                      <tr
                        key={g.id}
                        onClick={() => setSelectedGroup(isSelected ? null : g.id)}
                        className={`cursor-pointer transition-all hover:bg-zinc-50/70 ${
                          isSelected ? "bg-zinc-50 font-medium" : ""
                        }`}
                      >
                        <td className="px-4 py-3.5">
                          <div className="flex items-center gap-2">
                            <span className={`h-2.5 w-2.5 rounded-full ${style.dotCls}`} />
                            <span className="font-semibold text-zinc-800">{style.label}</span>
                          </div>
                        </td>
                        <td className="px-4 py-3.5 text-right font-mono text-zinc-700">
                          {g.qty.toLocaleString("en-US")}
                        </td>
                        <td className="px-4 py-3.5 text-right font-mono text-brand-navy">
                          ${fmtNum(g.rev)}
                        </td>
                        {/* Progress bars to look very premium */}
                        <td className="px-4 py-3.5">
                          <div className="flex flex-col items-center gap-1 min-w-[70px]">
                            <span className="text-[10px] text-zinc-500 font-mono">
                              {qtyPct.toFixed(1)}%
                            </span>
                            <div className="h-1.5 w-full rounded-full bg-zinc-100 overflow-hidden">
                              <div
                                className={`h-full rounded-full ${style.barCls}`}
                                style={{ width: `${qtyPct}%` }}
                              />
                            </div>
                          </div>
                        </td>
                        <td className="px-4 py-3.5">
                          <div className="flex flex-col items-center gap-1 min-w-[70px]">
                            <span className="text-[10px] text-zinc-500 font-mono">
                              {revPct.toFixed(1)}%
                            </span>
                            <div className="h-1.5 w-full rounded-full bg-zinc-100 overflow-hidden">
                              <div
                                className={`h-full rounded-full ${style.barCls}`}
                                style={{ width: `${revPct}%` }}
                              />
                            </div>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                  {/* Hàng TỔNG CỘNG */}
                  <tr className="bg-yellow-50/50 font-bold border-t border-zinc-200 text-zinc-900">
                    <td className="px-4 py-4">TỔNG CỘNG</td>
                    <td className="px-4 py-4 text-right font-mono">
                      {data.totalQty.toLocaleString("en-US")}
                    </td>
                    <td className="px-4 py-4 text-right font-mono text-brand-navy">
                      ${fmtNum(data.totalRev)}
                    </td>
                    <td className="px-4 py-4 text-center font-mono text-zinc-500">100.0%</td>
                    <td className="px-4 py-4 text-center font-mono text-zinc-500">100.0%</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Chi Tiết Xưởng trong Nhóm */}
        <div className="lg:col-span-5">
          {selectedGroup ? (
            (() => {
              const activeGroup = data.groups[selectedGroup];
              const style = GROUP_STYLES[selectedGroup];

              return (
                <div className="rounded-xl border border-zinc-200 bg-white shadow-sm overflow-hidden transition-all duration-300">
                  <div className="border-b border-zinc-100 bg-zinc-50/50 px-4 py-3.5 flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <span className={`h-2.5 w-2.5 rounded-full ${style.dotCls}`} />
                      <h3 className="font-semibold text-brand-navy">
                        Chi tiết xưởng: {style.label}
                      </h3>
                    </div>
                    <span className="rounded-full border px-2 py-0.5 text-[10px] font-semibold tracking-wide uppercase shadow-sm bg-white">
                      {activeGroup.factories.length} xưởng
                    </span>
                  </div>
                  <div className="max-h-[50vh] overflow-y-auto">
                    {activeGroup.factories.length === 0 ? (
                      <div className="p-8 text-center text-zinc-400">
                        Không có dữ liệu xưởng nào trong nhóm này.
                      </div>
                    ) : (
                      <table className="w-full border-separate border-spacing-0 text-left text-xs">
                        <thead>
                          <tr>
                            <th
                              style={{ position: "sticky", top: 0, zIndex: 10 }}
                              className="bg-zinc-50 border-b border-zinc-200 px-4 py-2.5 text-zinc-500 font-semibold"
                            >
                              Tên xưởng
                            </th>
                            <th
                              style={{ position: "sticky", top: 0, zIndex: 10 }}
                              className="bg-zinc-50 border-b border-zinc-200 px-4 py-2.5 text-right text-zinc-500 font-semibold"
                            >
                              Số lượng (Qty)
                            </th>
                            <th
                              style={{ position: "sticky", top: 0, zIndex: 10 }}
                              className="bg-zinc-50 border-b border-zinc-200 px-4 py-2.5 text-right text-zinc-500 font-semibold"
                            >
                              Doanh thu (Revenue)
                            </th>
                            <th
                              style={{ position: "sticky", top: 0, zIndex: 10 }}
                              className="bg-zinc-50 border-b border-zinc-200 px-4 py-2.5 text-right text-zinc-500 font-semibold"
                            >
                              % Nhóm
                            </th>
                          </tr>
                        </thead>
                        <tbody>
                          {activeGroup.factories.map((f, idx) => {
                            const bg = idx % 2 === 0 ? "bg-white" : "bg-zinc-50/10";
                            const revPct =
                              activeGroup.rev > 0
                                ? ((f.totalRevenue ?? 0) / activeGroup.rev) * 100
                                : 0;
                            return (
                              <tr
                                key={f.partnerName ?? `null-${idx}`}
                                className={`${bg} hover:bg-zinc-50/50 transition-colors group`}
                              >
                                <td className="px-4 py-2.5 border-b border-zinc-100 font-medium text-zinc-800 group-hover:text-brand-navy">
                                  {f.partnerName ?? (
                                    <span className="italic text-zinc-400">
                                      Chưa phân loại (Null)
                                    </span>
                                  )}
                                </td>
                                <td className="px-4 py-2.5 border-b border-zinc-100 text-right font-mono text-zinc-600">
                                  {f.totalQuantity.toLocaleString("en-US")}
                                </td>
                                <td className="px-4 py-2.5 border-b border-zinc-100 text-right font-mono text-zinc-700">
                                  ${fmtNum(f.totalRevenue)}
                                </td>
                                <td className="px-4 py-2.5 border-b border-zinc-100 text-right font-mono text-zinc-400 text-[10px]">
                                  {revPct.toFixed(1)}%
                                </td>
                              </tr>
                            );
                          })}
                        </tbody>
                        <tfoot>
                          <tr className="font-bold text-zinc-800">
                            <td
                              style={{ position: "sticky", bottom: 0, zIndex: 10 }}
                              className="bg-zinc-100 border-t border-zinc-200 px-4 py-3 text-zinc-700"
                            >
                              Tổng nhóm
                            </td>
                            <td
                              style={{ position: "sticky", bottom: 0, zIndex: 10 }}
                              className="bg-zinc-100 border-t border-zinc-200 px-4 py-3 text-right font-mono text-zinc-800"
                            >
                              {activeGroup.qty.toLocaleString("en-US")}
                            </td>
                            <td
                              style={{ position: "sticky", bottom: 0, zIndex: 10 }}
                              className="bg-zinc-100 border-t border-zinc-200 px-4 py-3 text-right font-mono text-brand-navy"
                            >
                              ${fmtNum(activeGroup.rev)}
                            </td>
                            <td
                              style={{ position: "sticky", bottom: 0, zIndex: 10 }}
                              className="bg-zinc-100 border-t border-zinc-200 px-4 py-3 text-right font-mono text-zinc-400"
                            >
                              100.0%
                            </td>
                          </tr>
                        </tfoot>
                      </table>
                    )}
                  </div>
                </div>
              );
            })()
          ) : (
            <div className="flex h-full min-h-[250px] flex-col items-center justify-center rounded-xl border border-dashed border-zinc-300 p-8 text-center text-zinc-400">
              <svg
                className="mb-2 h-10 w-10 text-zinc-300"
                fill="none"
                viewBox="0 0 24 24"
                stroke="currentColor"
                strokeWidth="1.5"
              >
                <path
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  d="M15 19.128a9.38 9.38 0 002.625.372 9.337 9.337 0 004.121-.952 4.125 4.125 0 00-7.533-2.493M15 19.128v-.003c0-1.113-.285-2.16-.786-3.07M15 19.128v.109A11.386 11.386 0 0110.089 18M15 19.128a9.38 9.38 0 01-2.625.372 9.337 9.337 0 01-4.121-.952 4.125 4.125 0 017.533-2.493MM15 19.128v-.003c0-1.113-.285-2.16-.786-3.07M15 19.128v.109A11.386 11.386 0 0110.089 18M15 19.128a9.38 9.38 0 01-2.625.372 9.337 9.337 0 01-4.121-.952 4.125 4.125 0 017.533-2.493M9 11.25a3 3 0 11-6 0 3 3 0 016 0zM6.9 16.5c0-1.35 1.1-2.25 2.1-2.25h.1c1 0 2.1.9 2.1 2.25H6.9z"
                />
              </svg>
              <span>
                Vui lòng chọn một nhóm xưởng ở bảng bên trái để xem chi tiết danh sách xưởng.
              </span>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

function fmtNum(n: number | null | undefined): string {
  if (n == null) return "—";
  return n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
