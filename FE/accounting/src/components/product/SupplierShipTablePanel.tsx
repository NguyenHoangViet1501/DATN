"use client";

import { useState } from "react";
import { Button } from "@/components/ui/Button";
import { SearchBar } from "@/components/ui/SearchBar";
import {
  useShipWeightTable,
  useShipWeightWorkshops,
} from "@/features/supplier-ship/hooks/use-supplier-ship";

/** "2026-08-17T00:00" → "17/08/2026" (chỉ hiển thị, không tính toán). */
function fmtDate(value: string | null | undefined): string {
  if (!value) {
    return "—";
  }
  const d = new Date(value);
  return Number.isNaN(d.getTime()) ? value : d.toLocaleDateString("vi-VN");
}

/**
 * Bảng giá ship trả sup TÍNH THEO CÂN — hiển thị đúng hình file gốc: mỗi dòng một nước × nhóm sản
 * phẩm, mỗi cột một bậc trần cân.
 *
 * <p>Xưởng nào có dữ liệu thì mới xuất hiện trong dropdown (BE trả danh sách). Bậc xưởng không
 * nhận thì ô để TRỐNG chứ không hiện 0 — 0 nghĩa là miễn phí, trống nghĩa là không nhận.
 */
export function SupplierShipTablePanel() {
  const workshops = useShipWeightWorkshops();
  const [picked, setPicked] = useState("");
  const [date, setDate] = useState("");
  const [search, setSearch] = useState("");

  // Chưa chọn thì lấy xưởng đầu danh sách (SUY ra, không set state trong effect) → vào tab là
  // thấy dữ liệu ngay mà vẫn đổi được xưởng.
  const list = workshops.data ?? [];
  const workshopKey = picked !== "" ? picked : (list[0]?.workshopKey ?? "");

  const table = useShipWeightTable(workshopKey, date);
  const data = table.data;

  // Lọc nước NGAY TRÊN FE, không gọi lại API: bảng của một xưởng chỉ vài chục dòng và đã tải đủ.
  // Khớp cả tên nước lẫn mã ISO2 để gõ "germany" hay "DE" đều ra.
  const keyword = search.trim().toLowerCase();
  const rows = (data?.rows ?? []).filter(
    (r) =>
      keyword === "" ||
      (r.countryLabel ?? "").toLowerCase().includes(keyword) ||
      r.destCountry.toLowerCase().includes(keyword),
  );

  if (workshops.isLoading) {
    return (
      <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
        Đang tải danh sách xưởng...
      </div>
    );
  }

  if (list.length === 0) {
    return (
      <div className="flex h-24 flex-col items-center justify-center gap-1 rounded-xl border border-dashed border-zinc-200 text-center text-sm text-zinc-500">
        <p>Chưa có xưởng nào có giá ship theo cân.</p>
        <p className="text-xs">Hãy import file giá ship của xưởng để bắt đầu.</p>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center gap-3 rounded-xl border border-zinc-200 bg-white p-3">
        <label className="flex items-center gap-2 text-xs font-semibold text-zinc-600">
          <span className="shrink-0">Xưởng</span>
          <select
            value={workshopKey}
            onChange={(e) => setPicked(e.target.value)}
            className="min-w-48 rounded-lg border border-zinc-300 px-3 py-2 text-sm font-normal text-zinc-900"
          >
            {list.map((w) => (
              <option key={w.workshopKey} value={w.workshopKey}>
                {w.workshopKey} ({w.windows} đợt)
              </option>
            ))}
          </select>
        </label>

        <label className="flex items-center gap-2 text-xs font-semibold text-zinc-600">
          <span className="shrink-0">Giá ngày</span>
          <input
            type="date"
            value={date}
            onChange={(e) => setDate(e.target.value)}
            className="rounded-lg border border-zinc-300 px-3 py-2 text-sm font-normal text-zinc-900"
          />
        </label>

        {data?.applyFrom ? (
          <span className="text-xs text-zinc-500">
            Đợt đang xem: <b>{fmtDate(data.applyFrom)}</b>
            {data.applyTo ? <> → {fmtDate(data.applyTo)}</> : <> → không hạn</>}
          </span>
        ) : null}

        <SearchBar
          value={search}
          onChange={setSearch}
          placeholder="Tìm nước hoặc mã (Germany, DE...)"
          ariaLabel="Tìm nước hoặc mã nước"
          className="w-full sm:ml-auto sm:w-64"
        />
      </div>

      {table.isLoading ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Đang tải bảng giá ship...
        </div>
      ) : table.isError ? (
        <div className="flex flex-col items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          <span>Không tải được bảng giá ship theo cân.</span>
          <Button variant="outline" size="sm" onClick={() => void table.refetch()}>
            Thử lại
          </Button>
        </div>
      ) : !data || data.rows.length === 0 ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Xưởng này chưa có giá ship ở đợt đang xem.
        </div>
      ) : rows.length === 0 ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Không có nước nào khớp “{search.trim()}”.
        </div>
      ) : (
        <div className="flex flex-col gap-1">
          <p className="text-xs text-zinc-500">
            Cột số = <b>trần cân của bậc</b> (gram) · giá USD / kiện · <b>{rows.length}</b>
            {keyword === "" ? "" : `/${data.rows.length}`} dòng
          </p>
          <div className="max-h-[70vh] overflow-auto rounded-xl border border-zinc-200 bg-white">
            <table className="min-w-full text-sm">
              <thead className="sticky top-0 z-10 bg-zinc-50 text-xs uppercase text-zinc-500 shadow-[inset_0_-1px_0_0_rgb(228_228_231)]">
                <tr>
                  <th className="px-3 py-2 text-left font-semibold">Country</th>
                  <th className="px-3 py-2 text-left font-semibold">Code</th>
                  <th className="px-3 py-2 text-left font-semibold">Product</th>
                  {data.weightCaps.map((cap) => (
                    <th key={cap} className="px-3 py-2 text-right font-semibold">
                      {cap}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100">
                {rows.map((row) => (
                  <tr key={`${row.destCountry}|${row.productGroup}`} className="hover:bg-zinc-50">
                    <td className="px-3 py-2 whitespace-nowrap">{row.countryLabel ?? "—"}</td>
                    <td className="px-3 py-2 font-mono text-xs">{row.destCountry}</td>
                    <td className="px-3 py-2 whitespace-nowrap text-zinc-600">
                      {row.productLabel ?? "All"}
                    </td>
                    {data.weightCaps.map((cap) => {
                      const price = row.prices[String(cap)];
                      return (
                        <td key={cap} className="px-3 py-2 text-right font-mono">
                          {price === undefined ? (
                            <span className="text-zinc-300">—</span>
                          ) : (
                            price.toFixed(2)
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
