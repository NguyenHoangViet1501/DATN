"use client";

import { useMemo, useState } from "react";
import { Globe, Scale } from "lucide-react";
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

/** Định dạng trần cân: 250 → "≤ 250g", 10000 → "≤ 10,000g" (dùng dấu cách không ngắt dòng) */
function fmtCap(cap: number): string {
  return `≤\u00A0${cap.toLocaleString("en-US")}g`;
}

const COL_WIDTH_COUNTRY = 180;
const COL_WIDTH_CODE = 75;
const COL_WIDTH_PRODUCT = 150;
const COL_WIDTH_CAP = 104;
const HEADER_ROW1_H = 38;
const HEADER_ROW2_H = 36;

/**
 * Bảng giá ship trả sup TÍNH THEO CÂN — hiển thị ma trận Nước × Nhóm sản phẩm × Bậc trần cân.
 * Cải tiến bảng hiển thị:
 * - Cột Nước, Mã, Nhóm SP được khoá cố định bên trái (sticky left) kèm đổ bóng tách biệt.
 * - Header 2 tầng hiển thị rõ nhóm cột Thông tin đích đến vs Bậc cân.
 * - Tiêu đề bậc cân ≤ số có 5 chữ số hiển thị gọn gàng trên cùng 1 dòng, không bị xuống dòng.
 */
export function SupplierShipTablePanel() {
  const workshops = useShipWeightWorkshops();
  const [picked, setPicked] = useState("");
  const [date, setDate] = useState("");
  const [search, setSearch] = useState("");

  const list = workshops.data ?? [];
  const workshopKey = picked !== "" ? picked : (list[0]?.workshopKey ?? "");

  const table = useShipWeightTable(workshopKey, date);
  const data = table.data;

  // Lọc dữ liệu theo từ khoá tìm kiếm
  const keyword = search.trim().toLowerCase();
  const filteredRows = useMemo(() => {
    if (!data) return [];
    return data.rows.filter((r) => {
      if (keyword === "") return true;
      const countryMatch = (r.countryLabel ?? "").toLowerCase().includes(keyword);
      const codeMatch = r.destCountry.toLowerCase().includes(keyword);
      const prodLabelMatch = (r.productLabel ?? "").toLowerCase().includes(keyword);
      const prodGroupMatch = r.productGroup.toLowerCase().includes(keyword);
      return countryMatch || codeMatch || prodLabelMatch || prodGroupMatch;
    });
  }, [data, keyword]);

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
      {/* Thanh bộ lọc nguyên bản ban đầu */}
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
      ) : filteredRows.length === 0 ? (
        <div className="flex h-24 items-center justify-center rounded-xl border border-dashed border-zinc-200 text-sm text-zinc-500">
          Không có nước nào khớp “{search.trim()}”.
        </div>
      ) : (
        <div className="flex flex-col gap-2">
          {/* Chú thích thông tin bảng */}
          <div className="flex flex-wrap items-center justify-between gap-2 px-1 text-xs text-zinc-500">
            <div>
              Cột số = <b>trần cân của bậc</b> (gram) · Giá <b>USD / kiện</b> ·{" "}
              <b>{filteredRows.length}</b>
              {keyword === "" ? "" : `/${data.rows.length}`} dòng
            </div>
            <div className="flex items-center gap-3">
              <span className="flex items-center gap-1 text-zinc-600">
                <span className="h-2 w-2 rounded-full bg-brand" />
                <span>Số liệu thực tế</span>
              </span>
              <span className="flex items-center gap-1 text-zinc-400">
                <span className="font-mono text-zinc-300">—</span>
                <span>Không nhận</span>
              </span>
            </div>
          </div>

          {/* Bảng ma trận cuộn 2 chiều với sticky header & cột cố định */}
          <div className="max-h-[72vh] overflow-auto rounded-2xl border border-zinc-200/90 bg-white shadow-xs">
            <table className="w-max table-fixed border-separate border-spacing-0 text-xs">
              <colgroup>
                <col style={{ width: COL_WIDTH_COUNTRY, minWidth: COL_WIDTH_COUNTRY, maxWidth: COL_WIDTH_COUNTRY }} />
                <col style={{ width: COL_WIDTH_CODE, minWidth: COL_WIDTH_CODE, maxWidth: COL_WIDTH_CODE }} />
                <col style={{ width: COL_WIDTH_PRODUCT, minWidth: COL_WIDTH_PRODUCT, maxWidth: COL_WIDTH_PRODUCT }} />
                {data.weightCaps.map((cap) => (
                  <col key={cap} style={{ width: COL_WIDTH_CAP, minWidth: COL_WIDTH_CAP }} />
                ))}
              </colgroup>

              <thead>
                {/* HÀNG HEADER 1: NHÓM CỘT ĐÍCH ĐẾN & NHÓM BẬC CÂN */}
                <tr>
                  {/* Nhóm 3 cột cố định */}
                  <th
                    colSpan={3}
                    style={{
                      position: "sticky",
                      top: 0,
                      left: 0,
                      height: HEADER_ROW1_H,
                      zIndex: 50,
                    }}
                    className="border-b border-zinc-200 border-r-2 border-r-zinc-300 bg-slate-100 px-3.5 text-left text-[11px] font-bold uppercase tracking-wider text-brand-navy shadow-[2px_0_5px_rgba(0,0,0,0.03)] whitespace-nowrap"
                  >
                    <div className="flex items-center gap-1.5">
                      <Globe className="h-3.5 w-3.5 text-brand" />
                      <span>Thông tin đích đến & Sản phẩm</span>
                    </div>
                  </th>

                  {/* Nhóm các cột bậc trần cân */}
                  <th
                    colSpan={data.weightCaps.length}
                    style={{
                      position: "sticky",
                      top: 0,
                      height: HEADER_ROW1_H,
                      zIndex: 20,
                    }}
                    className="border-b border-zinc-200 bg-slate-100 px-3 text-center text-[11px] font-bold uppercase tracking-wider text-brand-navy whitespace-nowrap"
                  >
                    <div className="flex items-center justify-center gap-1.5">
                      <Scale className="h-3.5 w-3.5 text-brand" />
                      <span>Bậc trần cân tối đa (gram) · Giá USD / kiện</span>
                    </div>
                  </th>
                </tr>

                {/* HÀNG HEADER 2: TÊN CÁC CỘT CHI TIẾT (KHÔNG CÓ NÚT SẮP XẾP) */}
                <tr>
                  {/* Cột 0: Quốc gia (sticky left: 0) */}
                  <th
                    style={{
                      position: "sticky",
                      top: HEADER_ROW1_H,
                      left: 0,
                      height: HEADER_ROW2_H,
                      zIndex: 50,
                      width: COL_WIDTH_COUNTRY,
                      minWidth: COL_WIDTH_COUNTRY,
                      maxWidth: COL_WIDTH_COUNTRY,
                    }}
                    className="border-b border-zinc-200 border-r border-zinc-200 bg-slate-100 px-3.5 text-left font-semibold text-zinc-700 shadow-2xs whitespace-nowrap"
                  >
                    Quốc gia
                  </th>

                  {/* Cột 1: Mã ISO (sticky left: 180px) */}
                  <th
                    style={{
                      position: "sticky",
                      top: HEADER_ROW1_H,
                      left: COL_WIDTH_COUNTRY,
                      height: HEADER_ROW2_H,
                      zIndex: 50,
                      width: COL_WIDTH_CODE,
                      minWidth: COL_WIDTH_CODE,
                      maxWidth: COL_WIDTH_CODE,
                    }}
                    className="border-b border-zinc-200 border-r border-zinc-200 bg-slate-100 px-3 text-left font-semibold text-zinc-700 shadow-2xs whitespace-nowrap"
                  >
                    Mã
                  </th>

                  {/* Cột 2: Nhóm sản phẩm (sticky left: 255px) */}
                  <th
                    style={{
                      position: "sticky",
                      top: HEADER_ROW1_H,
                      left: COL_WIDTH_COUNTRY + COL_WIDTH_CODE,
                      height: HEADER_ROW2_H,
                      zIndex: 50,
                      width: COL_WIDTH_PRODUCT,
                      minWidth: COL_WIDTH_PRODUCT,
                      maxWidth: COL_WIDTH_PRODUCT,
                    }}
                    className="border-b border-zinc-200 border-r-2 border-r-zinc-300 bg-slate-100 px-3 text-left font-semibold text-zinc-700 shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)] whitespace-nowrap"
                  >
                    Nhóm sản phẩm
                  </th>

                  {/* Các cột bậc cân: luôn hiển thị trên 1 dòng duy nhất, không rớt dòng */}
                  {data.weightCaps.map((cap) => (
                    <th
                      key={cap}
                      style={{
                        position: "sticky",
                        top: HEADER_ROW1_H,
                        height: HEADER_ROW2_H,
                        zIndex: 20,
                        width: COL_WIDTH_CAP,
                        minWidth: COL_WIDTH_CAP,
                      }}
                      className="border-b border-zinc-200 border-r border-zinc-100 last:border-r-0 bg-slate-100 px-2 py-1 text-center font-semibold text-zinc-700 shadow-2xs whitespace-nowrap"
                    >
                      <span className="font-mono text-[11px] font-bold text-zinc-700 whitespace-nowrap inline-block">
                        {fmtCap(cap)}
                      </span>
                    </th>
                  ))}
                </tr>
              </thead>

              <tbody className="divide-y divide-zinc-100">
                {filteredRows.map((row, idx) => {
                  const rowKey = `${row.destCountry}|${row.productGroup}`;
                  const rowBg = idx % 2 === 0 ? "bg-white" : "bg-slate-50";

                  return (
                    <tr key={rowKey} className="group hover:bg-amber-50 transition-colors">
                      {/* Cột 0: Quốc gia (sticky) */}
                      <td
                        style={{
                          position: "sticky",
                          left: 0,
                          zIndex: 10,
                          width: COL_WIDTH_COUNTRY,
                          minWidth: COL_WIDTH_COUNTRY,
                          maxWidth: COL_WIDTH_COUNTRY,
                        }}
                        className={`px-3.5 py-2.5 whitespace-nowrap border-r border-zinc-200 ${rowBg} group-hover:bg-amber-50 transition-colors`}
                      >
                        <span className="font-semibold text-zinc-900 truncate block">
                          {row.countryLabel ?? row.destCountry}
                        </span>
                      </td>

                      {/* Cột 1: Mã ISO (sticky) */}
                      <td
                        style={{
                          position: "sticky",
                          left: COL_WIDTH_COUNTRY,
                          zIndex: 10,
                          width: COL_WIDTH_CODE,
                          minWidth: COL_WIDTH_CODE,
                          maxWidth: COL_WIDTH_CODE,
                        }}
                        className={`px-3 py-2.5 whitespace-nowrap border-r border-zinc-200 ${rowBg} group-hover:bg-amber-50 transition-colors`}
                      >
                        <span className="inline-flex items-center rounded-md border border-zinc-200 bg-zinc-100 px-1.5 py-0.5 font-mono text-[11px] font-bold text-zinc-700">
                          {row.destCountry}
                        </span>
                      </td>

                      {/* Cột 2: Nhóm sản phẩm (sticky) */}
                      <td
                        style={{
                          position: "sticky",
                          left: COL_WIDTH_COUNTRY + COL_WIDTH_CODE,
                          zIndex: 10,
                          width: COL_WIDTH_PRODUCT,
                          minWidth: COL_WIDTH_PRODUCT,
                          maxWidth: COL_WIDTH_PRODUCT,
                        }}
                        className={`px-3 py-2.5 whitespace-nowrap border-r-2 border-r-zinc-300 shadow-[4px_0_8px_-2px_rgba(0,0,0,0.06)] ${rowBg} group-hover:bg-amber-50 transition-colors`}
                      >
                        {row.productLabel || row.productGroup ? (
                          <span className="inline-flex items-center rounded-md border border-slate-200/80 bg-slate-100 px-2 py-0.5 font-mono text-xs font-semibold text-brand-navy">
                            {row.productLabel ?? row.productGroup}
                          </span>
                        ) : (
                          <span className="text-xs italic text-zinc-400">Tất cả sản phẩm</span>
                        )}
                      </td>

                      {/* Các cột mức giá theo bậc cân: căn giữa, không có ký tự đô la */}
                      {data.weightCaps.map((cap) => {
                        const price = row.prices[String(cap)];
                        const isAvailable = price !== undefined;

                        return (
                          <td
                            key={cap}
                            className={`px-2.5 py-2 text-center border-r border-zinc-100 last:border-r-0 ${rowBg} group-hover:bg-amber-50 transition-colors whitespace-nowrap`}
                          >
                            {isAvailable ? (
                              <span className="font-mono font-semibold text-zinc-800 tabular-nums">
                                {price.toFixed(2)}
                              </span>
                            ) : (
                              <span
                                className="inline-block text-center text-zinc-300 select-none font-light"
                                title="Xưởng không nhận mức cân này"
                              >
                                —
                              </span>
                            )}
                          </td>
                        );
                      })}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}
