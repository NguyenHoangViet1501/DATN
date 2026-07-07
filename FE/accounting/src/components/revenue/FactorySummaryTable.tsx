"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import type { FactorySummary } from "@/features/revenue/schemas/reconciliation-schema";
import { useToastStore } from "@/stores/toast-store";

type GroupId = "3D_OTHER" | "2D_EU" | "2D_US";

export function getFactoryGroup(partnerName: string | null | undefined): GroupId {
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
    "printway us",
  ];

  if (listAll.some((s) => s.replace(/[^a-z0-9]/g, "") === cleanName)) {
    return "2D_US";
  }

  return "3D_OTHER";
}

const GROUP_STYLES: Record<GroupId, { label: string; dotCls: string; rowCls: string }> = {
  // rowCls = nền tô sáng dòng SUP thuộc nhóm (light của màu chấm) khi bấm chọn nhóm bên trái.
  "3D_OTHER": { label: "3D + Other", dotCls: "bg-amber-500", rowCls: "bg-amber-100" },
  "2D_US": { label: "2D US", dotCls: "bg-blue-500", rowCls: "bg-blue-100" },
  "2D_EU": { label: "2D EU", dotCls: "bg-indigo-500", rowCls: "bg-indigo-100" },
};

interface GroupAgg {
  id: GroupId;
  label: string;
  qty: number;
  rev: number;
  refundQty: number;
  refundAmt: number;
}

/** Tiền: 2 chữ số thập phân; 0 → "-" cho gọn. */
function money(n: number): string {
  return n === 0
    ? "-"
    : n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** Số lượng (cho phép lẻ do refund phí ship 0.5); giữ tối đa 2 số lẻ. */
function qtyFmt(n: number): string {
  return n.toLocaleString("en-US", { maximumFractionDigits: 2 });
}

/** Bọc 1 ô CSV: luôn quote + escape dấu nháy (giá trị tiền có dấu phẩy ngăn nghìn). */
function csvCell(value: string): string {
  return `"${value.replace(/"/g, '""')}"`;
}

/** Tải file Blob trên trình duyệt (object URL tạm + click thẻ a ẩn). */
function triggerCsvDownload(csv: string, filename: string): void {
  // BOM UTF-8 để Excel mở đúng tiếng Việt ("Nhóm xưởng", "TỔNG CỘNG").
  const blob = new Blob([`﻿${csv}`], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

/** Hậu tố ngày cho tên file CSV: có from/to → "_from_den_to" (from==to → "_from"); trống → "". */
function csvDateSuffix(from?: string, to?: string): string {
  if (from && to) {
    return from === to ? `_${from}` : `_${from}_den_${to}`;
  }
  if (from) {
    return `_tu_${from}`;
  }
  if (to) {
    return `_den_${to}`;
  }
  return "";
}

export function FactorySummaryTable({
  items,
  from,
  to,
}: {
  items: readonly FactorySummary[];
  /** Khoảng payment_date đang lọc (YYYY-MM-DD) — để nhúng vào tên file CSV xuất. */
  from?: string;
  to?: string;
}) {
  const data = useMemo(() => {
    let totalQty = 0;
    let totalRev = 0;
    let totalRefundQty = 0;
    let totalRefundAmt = 0;

    const groups: Record<GroupId, GroupAgg> = {
      "3D_OTHER": {
        id: "3D_OTHER",
        label: "3D + Other",
        qty: 0,
        rev: 0,
        refundQty: 0,
        refundAmt: 0,
      },
      "2D_US": { id: "2D_US", label: "2D US", qty: 0, rev: 0, refundQty: 0, refundAmt: 0 },
      "2D_EU": { id: "2D_EU", label: "2D EU", qty: 0, rev: 0, refundQty: 0, refundAmt: 0 },
    };

    // Tên sup đã gộp ở BE (theo tag) → gom theo tên (idempotent), cộng cả refund.
    const aggregated: Record<string, FactorySummary> = {};
    for (const item of items) {
      const name = (item.partnerName ?? "").trim();
      const key = name.toLowerCase().replace(/[^a-z0-9]/g, "") || "__null__";
      const cur = aggregated[key] ?? {
        partnerName: name || item.partnerName,
        totalQuantity: 0,
        totalRevenue: 0,
        refundQuantity: 0,
        amountRefund: 0,
      };
      cur.totalQuantity += item.totalQuantity ?? 0;
      cur.totalRevenue += item.totalRevenue ?? 0;
      cur.refundQuantity += item.refundQuantity ?? 0;
      cur.amountRefund += item.amountRefund ?? 0;
      aggregated[key] = cur;

      totalQty += item.totalQuantity ?? 0;
      totalRev += item.totalRevenue ?? 0;
      totalRefundQty += item.refundQuantity ?? 0;
      totalRefundAmt += item.amountRefund ?? 0;
    }

    const allFactories = Object.values(aggregated).sort(
      (a, b) => (b.totalRevenue ?? 0) - (a.totalRevenue ?? 0),
    );

    for (const item of allFactories) {
      const g = groups[getFactoryGroup(item.partnerName)];
      g.qty += item.totalQuantity ?? 0;
      g.rev += item.totalRevenue ?? 0;
      g.refundQty += item.refundQuantity ?? 0;
      g.refundAmt += item.amountRefund ?? 0;
    }

    return { groups, allFactories, totalQty, totalRev, totalRefundQty, totalRefundAmt };
  }, [items]);

  const groupList: GroupAgg[] = [
    data.groups["3D_OTHER"],
    data.groups["2D_US"],
    data.groups["2D_EU"],
  ];

  // Nhóm đang chọn (bấm dòng bên trái) → tô sáng các SUP thuộc nhóm ở bảng phải. Bấm lại = bỏ chọn.
  const [selectedGroup, setSelectedGroup] = useState<GroupId | null>(null);
  // Bấm RA NGOÀI vùng các dòng nhóm (tbody bảng trái) → tự bỏ chọn (tắt màu). Listener chỉ bật khi
  // đang chọn để tránh gắn document listener thừa.
  const groupTbodyRef = useRef<HTMLTableSectionElement>(null);
  useEffect(() => {
    if (selectedGroup === null) {
      return;
    }
    const onDown = (e: MouseEvent): void => {
      if (groupTbodyRef.current && !groupTbodyRef.current.contains(e.target as Node)) {
        setSelectedGroup(null);
      }
    };
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, [selectedGroup]);

  // Xuất CSV ĐÚNG như bảng "Tóm tắt theo Nhóm xưởng" (3 nhóm + TỔNG CỘNG), dùng đúng định dạng
  // hiển thị (money/qtyFmt) để khớp từng ô trên FE.
  const handleExportCsv = (): void => {
    // Không có xưởng nào (vd lọc ngày không có đơn) → báo + KHÔNG tải file chỉ có header/TỔNG rỗng.
    if (data.allFactories.length === 0) {
      useToastStore
        .getState()
        .show("Khoảng ngày đã chọn không có dữ liệu — không xuất được file.", "info");
      return;
    }
    // Phần 1 — Tóm tắt theo Nhóm xưởng (3 nhóm + TỔNG CỘNG).
    const groupHeader = [
      "Nhóm xưởng",
      "Total quantity",
      "Total revenue",
      "Refund quantity",
      "Amount refund",
    ];
    const groupRows: string[][] = groupList.map((g) => [
      g.label,
      qtyFmt(g.qty),
      money(g.rev),
      g.refundQty === 0 ? "0" : qtyFmt(g.refundQty),
      money(g.refundAmt),
    ]);
    groupRows.push([
      "TỔNG CỘNG",
      qtyFmt(data.totalQty),
      money(data.totalRev),
      qtyFmt(data.totalRefundQty),
      money(data.totalRefundAmt),
    ]);

    // Phần 2 — Chi tiết theo SUP (đúng cột bảng bên phải).
    const supHeader = [
      "SUP",
      "Quantity",
      "Refund quantity",
      "Total quantity",
      "Total revenue",
      "Amount refund",
      "Net revenue",
      "Note",
    ];
    const supRows: string[][] = data.allFactories.map((f) => {
      const qty = f.totalQuantity ?? 0;
      const refundQty = f.refundQuantity ?? 0;
      const rev = f.totalRevenue ?? 0;
      const refundAmt = f.amountRefund ?? 0;
      return [
        f.partnerName ?? "Chưa phân loại",
        qtyFmt(qty),
        refundQty === 0 ? "0" : qtyFmt(refundQty),
        qtyFmt(qty - refundQty),
        money(rev),
        money(refundAmt),
        money(rev - refundAmt),
        "",
      ];
    });
    supRows.push([
      "Total",
      qtyFmt(data.totalQty),
      qtyFmt(data.totalRefundQty),
      qtyFmt(data.totalQty - data.totalRefundQty),
      money(data.totalRev),
      money(data.totalRefundAmt),
      money(data.totalRev - data.totalRefundAmt),
      "",
    ]);

    // Ghép 2 bảng trong 1 file, cách nhau 1 dòng trống + tiêu đề mỗi bảng.
    const allRows: string[][] = [
      ["Tóm tắt theo Nhóm xưởng"],
      groupHeader,
      ...groupRows,
      [],
      ["Chi tiết theo SUP"],
      supHeader,
      ...supRows,
    ];
    const csv = allRows.map((r) => r.map(csvCell).join(",")).join("\r\n");
    triggerCsvDownload(csv, `bao-cao-nhom-xuong${csvDateSuffix(from, to)}.csv`);
  };

  return (
    <div className="flex flex-col gap-6">
      {/* KPI tổng hợp */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-4">
        <KpiCard label="Tổng Số Lượng" value={qtyFmt(data.totalQty)} suffix="pcs" />
        <KpiCard label="Tổng Doanh Thu" value={`$${money(data.totalRev)}`} />
        <KpiCard label="Tổng Refund" value={qtyFmt(data.totalRefundQty)} suffix="pcs" />
        <KpiCard label="Net Revenue" value={`$${money(data.totalRev - data.totalRefundAmt)}`} />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Bảng trái: tóm tắt theo nhóm (kèm refund) */}
        <div className="lg:col-span-5">
          <div className="overflow-hidden rounded-xl border border-zinc-200 bg-white shadow-sm">
            <div className="border-b border-zinc-100 bg-zinc-50/50 px-4 py-3.5 flex items-center justify-between">
              <h3 className="font-semibold text-brand-navy">Tóm tắt theo Nhóm xưởng</h3>
              <button
                type="button"
                onClick={handleExportCsv}
                className="rounded-md border border-zinc-300 px-2.5 py-1.5 text-xs font-medium text-zinc-700 hover:bg-zinc-100"
              >
                Xuất CSV
              </button>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b border-zinc-200 bg-zinc-50 font-semibold text-zinc-500">
                    <th className="px-3 py-3">Nhóm xưởng</th>
                    <th className="px-3 py-3 text-right">Total quantity</th>
                    <th className="px-3 py-3 text-right">Total revenue</th>
                    <th className="px-3 py-3 text-right">Refund quantity</th>
                    <th className="px-3 py-3 text-right">Amount refund</th>
                  </tr>
                </thead>
                <tbody ref={groupTbodyRef} className="divide-y divide-zinc-100">
                  {groupList.map((g) => {
                    const active = selectedGroup === g.id;
                    return (
                    <tr
                      key={g.id}
                      onClick={() => setSelectedGroup(active ? null : g.id)}
                      aria-pressed={active}
                      title="Bấm để tô sáng các SUP thuộc nhóm này ở bảng bên phải"
                      className={`cursor-pointer ${
                        active ? GROUP_STYLES[g.id].rowCls : "hover:bg-zinc-50/70"
                      }`}
                    >
                      <td className="px-3 py-3.5">
                        <div className="flex items-center gap-2">
                          <span
                            className={`h-2.5 w-2.5 rounded-full ${GROUP_STYLES[g.id].dotCls}`}
                          />
                          <span className="font-semibold text-zinc-800">{g.label}</span>
                        </div>
                      </td>
                      <td className="px-3 py-3.5 text-right font-mono text-zinc-700">
                        {qtyFmt(g.qty)}
                      </td>
                      <td className="px-3 py-3.5 text-right font-mono text-brand-navy">
                        {money(g.rev)}
                      </td>
                      <td className="px-3 py-3.5 text-right font-mono text-zinc-700">
                        {g.refundQty === 0 ? 0 : qtyFmt(g.refundQty)}
                      </td>
                      <td className="px-3 py-3.5 text-right font-mono text-red-600">
                        {money(g.refundAmt)}
                      </td>
                    </tr>
                    );
                  })}
                  <tr className="border-t border-zinc-200 bg-yellow-50 font-bold text-zinc-900">
                    <td className="px-3 py-4">TỔNG CỘNG</td>
                    <td className="px-3 py-4 text-right font-mono">{qtyFmt(data.totalQty)}</td>
                    <td className="px-3 py-4 text-right font-mono text-brand-navy">
                      {money(data.totalRev)}
                    </td>
                    <td className="px-3 py-4 text-right font-mono">
                      {qtyFmt(data.totalRefundQty)}
                    </td>
                    <td className="px-3 py-4 text-right font-mono text-red-600">
                      {money(data.totalRefundAmt)}
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Bảng phải: chi tiết TẤT CẢ SUP (như ảnh Excel) */}
        <div className="lg:col-span-7">
          <div className="overflow-hidden rounded-xl border border-zinc-200 bg-white shadow-sm">
            <div className="border-b border-zinc-100 bg-zinc-50/50 px-4 py-3.5 flex items-center justify-between">
              <h3 className="font-semibold text-brand-navy">Chi tiết theo SUP</h3>
              <span className="text-xs text-zinc-500">{data.allFactories.length} xưởng</span>
            </div>
            <div className="max-h-[60vh] overflow-auto">
              <table className="w-full border-separate border-spacing-0 text-left text-xs">
                <thead>
                  <tr>
                    {[
                      "SUP",
                      "Quantity",
                      "Refund quantity",
                      "Total quantity",
                      "Total revenue",
                      "Amount refund",
                      "Net revenue",
                      "Note",
                    ].map((h, i) => (
                      <th
                        key={h}
                        style={{ position: "sticky", top: 0, zIndex: 10 }}
                        className={`border-b border-zinc-200 bg-zinc-50 px-3 py-2.5 font-semibold text-zinc-500 ${
                          i === 0 ? "text-left" : "text-right"
                        }`}
                      >
                        {h}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {data.allFactories.map((f, idx) => {
                    const qty = f.totalQuantity ?? 0;
                    const refundQty = f.refundQuantity ?? 0;
                    const rev = f.totalRevenue ?? 0;
                    const refundAmt = f.amountRefund ?? 0;
                    // Tô sáng dòng nếu SUP thuộc nhóm đang chọn (cùng logic phân nhóm với bảng trái).
                    const group = getFactoryGroup(f.partnerName);
                    const highlight = selectedGroup !== null && group === selectedGroup;
                    return (
                      <tr
                        key={f.partnerName ?? `null-${idx}`}
                        className={highlight ? GROUP_STYLES[group].rowCls : "hover:bg-zinc-50/60"}
                      >
                        <td className="border-b border-zinc-100 px-3 py-2 font-medium text-zinc-800">
                          {f.partnerName ?? (
                            <span className="italic text-zinc-400">Chưa phân loại</span>
                          )}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono text-zinc-600">
                          {qtyFmt(qty)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono text-zinc-600">
                          {refundQty === 0 ? 0 : qtyFmt(refundQty)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono text-zinc-700">
                          {qtyFmt(qty - refundQty)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono text-zinc-700">
                          {money(rev)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono text-red-600">
                          {money(refundAmt)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2 text-right font-mono font-medium text-brand-navy">
                          {money(rev - refundAmt)}
                        </td>
                        <td className="border-b border-zinc-100 px-3 py-2" />
                      </tr>
                    );
                  })}
                </tbody>
                <tfoot>
                  <tr className="font-bold text-zinc-900">
                    {(() => {
                      const cells = [
                        "Total",
                        qtyFmt(data.totalQty),
                        qtyFmt(data.totalRefundQty),
                        qtyFmt(data.totalQty - data.totalRefundQty),
                        money(data.totalRev),
                        money(data.totalRefundAmt),
                        money(data.totalRev - data.totalRefundAmt),
                        "",
                      ];
                      return cells.map((c, i) => (
                        <td
                          key={i}
                          style={{ position: "sticky", bottom: 0, zIndex: 10 }}
                          className={`border-t border-zinc-200 bg-yellow-50 px-3 py-3 font-mono ${
                            i === 0 ? "text-left" : "text-right"
                          } ${i === 5 ? "text-red-600" : ""}`}
                        >
                          {c}
                        </td>
                      ));
                    })()}
                  </tr>
                </tfoot>
              </table>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function KpiCard({ label, value, suffix }: { label: string; value: string; suffix?: string }) {
  return (
    <div className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm">
      <span className="text-xs font-semibold uppercase tracking-wider text-zinc-500">{label}</span>
      <div className="mt-2 flex items-baseline gap-2">
        <span className="text-2xl font-bold text-brand-navy">{value}</span>
        {suffix ? <span className="text-sm text-zinc-500">{suffix}</span> : null}
      </div>
    </div>
  );
}
